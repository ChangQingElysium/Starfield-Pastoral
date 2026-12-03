package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Decorative coconuts stay visible. A bound fruit cluster disappears between harvests. */
public final class PalmCoconutBlock extends Block {
    public static final BooleanProperty DORMANT = BooleanProperty.create("dormant");

    public PalmCoconutBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(DORMANT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DORMANT);
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(DORMANT) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(DORMANT) ? Shapes.empty() : Shapes.block();
    }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter world, BlockPos pos) {
        return state.getValue(DORMANT) ? Shapes.empty() : Shapes.block();
    }

    @Override protected int getLightBlock(BlockState state, BlockGetter world, BlockPos pos) {
        return state.getValue(DORMANT) ? 0 : super.getLightBlock(state, world, pos);
    }

    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter world, BlockPos pos) {
        return state.getValue(DORMANT) || super.propagatesSkylightDown(state, world, pos);
    }
}
