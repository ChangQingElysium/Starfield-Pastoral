package com.stardew.craft.block.decor;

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

public final class DustySkullBlock extends MapDecorWallStaticBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 3);
    private static final VoxelShape SHAPE = Shapes.or(
            box(4, 19, 9, 28, 25, 14), box(10, 14, 8, 22, 22, 16),
            box(13, 7, 3.5, 19, 19, 11));

    public DustySkullBlock(Properties properties) {
        super(properties, "stardewcraft:block/festival/dusty_skull_0_0");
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
        Direction facing = state.getValue(FACING);
        var offset = new CellOffset(cell % 2, cell / 2, 0).rotateY(facing);
        var main = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(FACING) == facing ? offset : null;
    }

    private boolean supported(LevelReader level, BlockPos pos, Direction facing) {
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!context.getClickedFace().getAxis().isHorizontal()) return false;
        for (BlockPos cell : placementPositions(pos, facing)) {
            if (level.isOutsideBuildHeight(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || !level.hasChunkAt(cell) || !level.getFluidState(cell).isEmpty()
                    || !supported(level, cell, facing)) return false;
        }
        return super.canPlaceAtFacing(level, pos, facing, context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return supported(level, pos, state.getValue(FACING)) && super.canSurvive(state, level, pos);
    }
}
