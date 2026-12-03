package com.stardew.craft.block.tv;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Two floor tiles share a single receiver and a single channel selection. */
public final class RetroTVBlock extends TVBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 5);
    private static final VoxelShape SHAPE = Shapes.or(
            box(0, 10, 2, 32, 35, 15), box(7, 15, 15, 25, 29, 16),
            box(4, 0, 7, 8, 11, 11), box(24, 0, 7, 28, 11, 11),
            box(15, 0, 4, 17, 11, 6));

    public RetroTVBlock(Properties properties) {
        super(properties, "stardewcraft:block/festival/retro_tv_0_0");
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return SHAPE;
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(CELL, local.dx() + 2 * local.dy());
    }

    @Override
    protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int cell = state.getValue(CELL);
        if (cell == 0) return null;
        var offset = new CellOffset(cell % 2, cell / 2, 0).rotateY(state.getValue(FACING));
        var main = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(FACING) == state.getValue(FACING)
                ? offset : null;
    }

    private static boolean floorSupports(LevelReader level, BlockPos pos) {
        var floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!floorSupports(level, pos) || !floorSupports(level, pos.relative(facing.getClockWise()))) return false;
        for (var cell : placementPositions(pos, facing)) {
            if (!level.hasChunkAt(cell) || !level.getFluidState(cell).isEmpty()) return false;
        }
        return super.canPlaceAtFacing(level, pos, facing, context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return (state.getValue(CELL) >= 2 || floorSupports(level, pos)) && super.canSurvive(state, level, pos);
    }
}
