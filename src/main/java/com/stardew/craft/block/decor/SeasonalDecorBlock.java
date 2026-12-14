package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.blockentity.FlowerDanceDecorBlockEntity;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** (BC)48 follows its location's season, including inside a farmhouse. */
public final class SeasonalDecorBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty SEASON = IntegerProperty.create("season", 0, 3);
    private static final CellOffset UPPER = new CellOffset(0, 1, 0);
    private static final Set<CellOffset> FOOTPRINT = Set.of(CellOffset.ZERO, UPPER);
    private final StateShapeCache<BlockState, VoxelShape> partShapes = new StateShapeCache<>();

    public SeasonalDecorBlock(Properties properties) {
        super(properties, "stardewcraft:block/seasonal_decor/spring");
        registerDefaultState(defaultBlockState().setValue(SEASON, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SEASON);
    }

    @Override protected Set<CellOffset> localOccupiedOffsets() { return FOOTPRINT; }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return super.canPlaceAtFacing(level, pos, facing, context)
                && Block.canSupportCenter(level, pos.below(), Direction.UP)
                && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty();
    }

    private static int seasonAt(ServerLevel level, BlockPos pos) {
        if (DesertConstants.isInDesertRegion(level.dimension(), pos)) return IslandClimate.SUMMER;
        return IslandClimate.seasonAt(level, pos, StardewTimeManager.get().getCurrentSeason());
    }

    @Override @Nullable public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        if (state != null && context.getLevel() instanceof ServerLevel level)
            return state.setValue(SEASON, seasonAt(level, context.getClickedPos()));
        return state;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return partShapes.get(state, key -> {
            String variant = "facing=" + key.getValue(FACING).getSerializedName()
                    + ",part=main,season=" + key.getValue(SEASON);
            var shape = ModelVoxelShapeCache.variantShape("stardewcraft:seasonal_decor", variant);
            if (key.getValue(PART) == Part.EXTENSION) shape = shape.move(0, -1, 0);
            return Shapes.join(shape, Shapes.block(), BooleanOp.AND);
        });
    }

    @Override @Nullable public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new FlowerDanceDecorBlockEntity(pos, state) : null;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != Part.MAIN) return;
        var current = state.setValue(SEASON, seasonAt(level, pos));
        if (current != state) level.setBlock(pos, current, Block.UPDATE_CLIENTS);

        // Old versions placed only the lower cell. Existing structures above it keep their block.
        var upper = pos.above();
        var previous = level.getBlockState(upper);
        var expected = current.setValue(PART, Part.EXTENSION);
        if (previous != expected && (matchesSavedExtension(current, UPPER, previous)
                || level.isEmptyBlock(upper) && !level.isOutsideBuildHeight(upper)
                && !BuildingProtection.deniesReplacement(level, upper, expected))) {
            level.setBlock(upper, expected, Block.UPDATE_ALL);
        }
        level.scheduleTick(pos, this, 20);
    }
}
