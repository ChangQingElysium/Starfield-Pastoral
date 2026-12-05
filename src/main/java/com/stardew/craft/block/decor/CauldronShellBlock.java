package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

abstract class CauldronShellBlock extends MapDecorStaticBlock {
    protected static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 7);

    private static final VoxelShape SHELL = Shapes.join(
            Shapes.or(Block.box(3, 0, 9, 29, 16, 23), Block.box(5, 0, 5, 27, 16, 27),
                    Block.box(9, 0, 3, 23, 16, 29), Block.box(4, 16, 11, 28, 19, 21),
                    Block.box(6, 16, 6, 26, 19, 26), Block.box(11, 16, 4, 21, 19, 28)),
            Shapes.or(Block.box(6, 7, 12, 26, 20, 20), Block.box(8, 7, 8, 24, 20, 24),
                    Block.box(12, 7, 6, 20, 20, 26)), BooleanOp.ONLY_FIRST).optimize();

    CauldronShellBlock(Properties properties, String model) {
        super(properties, model);
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return SHELL;
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(CELL, local.dx() + 2 * local.dz() + 4 * local.dy());
    }
}
