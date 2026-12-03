package com.stardew.craft.gingerisland;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One lamp item owns its automatically fitted suspension, including all selectable cord cells. */
public final class GourmandHangingLightBlock extends GingerIslandStateDecorBlock {
    public static final int MAX_CORDS = 3;
    // MAIN stores the number of cords; an EXTENSION stores its distance above MAIN.
    public static final IntegerProperty HANG = IntegerProperty.create("hang", 0, MAX_CORDS);
    /** Map-authored rhythm, independent of the two inventory size choices. */
    public static final IntegerProperty PULSE = IntegerProperty.create("pulse", 0, 1);
    private static final VoxelShape CORD = Block.box(7.5, 0, 7.5, 8.5, 16, 8.5);

    public GourmandHangingLightBlock(Properties properties, GingerIslandAssets.BlockAsset asset) {
        super(properties, asset);
        registerDefaultState(defaultBlockState().setValue(VARIANT, 0).setValue(HANG, 0).setValue(PULSE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VARIANT, HANG, PULSE);
    }

    /** Only empty, dry cells may become a suspension; never erase vegetation, fluids or block entities. */
    int suspensionLength(LevelReader level, BlockPos pos) {
        for (int distance = 1; distance <= MAX_CORDS + 1; distance++) {
            BlockPos above = pos.above(distance);
            if (level.isOutsideBuildHeight(above) || !level.hasChunkAt(above)) return -1;
            BlockState support = level.getBlockState(above);
            if (support.isFaceSturdy(level, above, Direction.DOWN)) return distance - 1;
            if (!support.isAir() || !level.getFluidState(above).isEmpty()) return -1;
        }
        return -1;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null || !context.getLevel().getFluidState(context.getClickedPos()).isEmpty()) return null;
        int length = suspensionLength(context.getLevel(), context.getClickedPos());
        return length < 0 ? null : state.setValue(HANG, length);
    }

    private boolean matchingCord(BlockState cord, BlockState main, int distance) {
        return cord.is(this) && cord.getValue(PART) == Part.EXTENSION
                && cord.getValue(HANG) == distance && cord.getValue(FACING) == main.getValue(FACING)
                && cord.getValue(PULSE).equals(main.getValue(PULSE))
                && cord.getValue(VARIANT).equals(main.getValue(VARIANT));
    }

    @Override public BlockPos findMainPos(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(PART) == Part.MAIN) return pos;
        int distance = state.getValue(HANG);
        if (distance == 0) return null;
        BlockPos mainPos = pos.below(distance);
        BlockState main = level.getBlockState(mainPos);
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(HANG) >= distance
                && matchingCord(state, main, distance) ? mainPos : null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PART) == Part.EXTENSION ? CORD : super.getShape(state, level, pos, context);
    }

    @Override protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        // The base class treats extensions of single-cell geometry as retired foliage; these are live cords.
        return false;
    }

    public Set<BlockPos> suspensionPositions(BlockPos pos, BlockState state) {
        Set<BlockPos> cells = new LinkedHashSet<>();
        for (int i = 0; i <= state.getValue(HANG); i++) cells.add(pos.above(i));
        return Set.copyOf(cells);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.EXTENSION) return findMainPos(level, pos, state) != null;
        int length = state.getValue(HANG);
        BlockPos ceiling = pos.above(length + 1);
        if (level.isOutsideBuildHeight(ceiling) || !level.hasChunkAt(ceiling)
                || !level.getBlockState(ceiling).isFaceSturdy(level, ceiling, Direction.DOWN)) return false;
        for (int i = 1; i <= length; i++) {
            BlockPos target = pos.above(i);
            BlockState cord = level.getBlockState(target);
            // Placement validates before the item installs its parts. Afterwards onRemove handles severed cords.
            if (!matchingCord(cord, state, i) && (!cord.isAir() || !level.getFluidState(target).isEmpty())) return false;
        }
        return true;
    }

    @Override public boolean placeExtensions(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(PART) != Part.MAIN || !canSurvive(state, level, pos)) return false;
        var previous = new LinkedHashMap<BlockPos, BlockState>();
        for (int i = 1; i <= state.getValue(HANG); i++) {
            BlockPos target = pos.above(i);
            BlockState before = level.getBlockState(target);
            if (!level.getWorldBorder().isWithinBounds(target) || level.getBlockEntity(target) != null
                    || (!before.isAir() && !matchingCord(before, state, i))
                    || !level.getFluidState(target).isEmpty()) return false;
            previous.put(target, before);
        }
        for (var entry : previous.entrySet()) {
            BlockState cord = state.setValue(PART, Part.EXTENSION).setValue(HANG, entry.getKey().getY() - pos.getY());
            if (!level.getBlockState(entry.getKey()).equals(cord) && !level.setBlock(entry.getKey(), cord, 2 | 16)) {
                runWithDropsSuppressed(() -> previous.forEach((cell, before) -> level.setBlock(cell, before, 2 | 16)));
                return false;
            }
        }
        previous.keySet().forEach(cell -> level.updateNeighborsAt(cell, this));
        return true;
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbour,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(PART) == Part.EXTENSION) {
            BlockPos main = findMainPos(level, pos, state);
            if (main == null) return Blocks.AIR.defaultBlockState();
            BlockState root = level.getBlockState(main);
            boolean top = state.getValue(HANG).equals(root.getValue(HANG));
            if (side == Direction.UP && top && !neighbour.isFaceSturdy(level, neighbourPos, Direction.DOWN))
                return Blocks.AIR.defaultBlockState();
            return state;
        }
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!replacement.is(this)) {
            if (state.getValue(PART) == Part.MAIN) {
                for (int i = 1; i <= state.getValue(HANG); i++) {
                    BlockPos target = pos.above(i);
                    if (matchingCord(level.getBlockState(target), state, i)) level.removeBlock(target, false);
                }
            } else if (!dropsSuppressed()) {
                BlockPos main = findMainPos(level, pos, state);
                if (main != null) level.destroyBlock(main, !level.isClientSide);
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.EXTENSION) {
            BlockPos main = findMainPos(level, pos, state);
            if (main != null) level.removeBlock(main, false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
