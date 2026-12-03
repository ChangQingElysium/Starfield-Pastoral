package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** New planting is a 2x2 obstacle; old single-cell scenery is never expanded on load. */
public final class ShortleafClumpBlock extends MapDecorStaticBlock {
    public static final BooleanProperty EXPANDED = BooleanProperty.create("expanded");
    private static final VoxelShape LEGACY_ROOT = Block.box(3, 0, 4, 13, 5, 12);

    public ShortleafClumpBlock(Properties properties, String model) {
        super(properties, model);
        // Missing properties in old palettes must decode to the original one-cell plant.
        registerDefaultState(defaultBlockState().setValue(EXPANDED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(EXPANDED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        for (BlockPos cell : placementPositions(context.getClickedPos(), state.getValue(FACING))) {
            if (!context.getLevel().getFluidState(cell).isEmpty()) return null;
        }
        return state.setValue(EXPANDED, true);
    }

    @Override public boolean placeExtensions(Level level, BlockPos pos, BlockState state) {
        return state.getValue(EXPANDED) && super.placeExtensions(level, pos, state);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        if (!state.getValue(EXPANDED)) return null;
        var facing = state.getValue(FACING);
        for (CellOffset offset : occupiedOffsets(facing)) {
            if (offset.dx() == 0 && offset.dy() == 0 && offset.dz() == 0) continue;
            BlockState candidate = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
            if (candidate.is(this) && candidate.getValue(PART) == Part.MAIN
                    && candidate.getValue(EXPANDED) && candidate.getValue(FACING) == facing) return offset;
        }
        return null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(EXPANDED)) return state.getValue(PART) == Part.MAIN
                ? rotateShapeForFacing(LEGACY_ROOT, state.getValue(FACING)) : Shapes.empty();
        return super.getShape(state, level, pos, context);
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(EXPANDED)) return Shapes.empty();
        return Shapes.joinUnoptimized(getShape(state, level, pos, context), Shapes.block(), BooleanOp.AND);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        // This plant has no BE. Own cleanup replaces the base implementation, which
        // cannot distinguish neighbouring legacy MAIN plants from new extensions.
        if (state.is(replacement.getBlock()) || !state.getValue(EXPANDED)) return;
        BlockPos main = findMainPos(level, pos, state);
        if (main == null) return;
        if (state.getValue(PART) == Part.EXTENSION) {
            if (!dropsSuppressed() && !level.isClientSide) popResource(level, main, extensionRemovalDrop(level, main));
            level.removeBlock(main, false);
        }
        for (BlockPos cell : placementPositions(main, state.getValue(FACING))) {
            if (cell.equals(pos) || cell.equals(main)) continue;
            BlockState other = level.getBlockState(cell);
            if (other.is(this) && other.getValue(EXPANDED) && other.getValue(PART) == Part.EXTENSION
                    && other.getValue(FACING) == state.getValue(FACING)) level.removeBlock(cell, false);
        }
    }
}
