package com.stardew.craft.communitycenter.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class AbandonedJojaFixtureBlock extends JojaWarehouseSceneryBlock {
    private static final VoxelShape[] BOUNDS = readShapes("abandoned_shapes");
    private static final IntegerProperty PART = IntegerProperty.create("piece", 0, BOUNDS.length - 1);

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BOUNDS[state.getValue(PART)];
    }
}
