package com.stardew.craft.block.decor;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Fixed floor finishes from spouseRooms. The print must turn with a west-facing farmhouse. */
public final class SpouseRoomFloorBlock extends Block {
    public static final IntegerProperty TILE = IntegerProperty.create("tile",0,9);

    public SpouseRoomFloorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TILE,0)
                .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(TILE,BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override protected BlockState rotate(BlockState state,Rotation rotation) {
        var facing=BlockStateProperties.HORIZONTAL_FACING;
        return state.setValue(facing,rotation.rotate(state.getValue(facing)));
    }

    @Override protected BlockState mirror(BlockState state,Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
}
