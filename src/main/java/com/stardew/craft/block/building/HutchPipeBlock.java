package com.stardew.craft.block.building;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HutchPipeBlock extends BuildingDetailBlock {
    private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 5);
    private static final EnumProperty<DoorHingeSide> HAND = EnumProperty.create("hand", DoorHingeSide.class);

    public HutchPipeBlock(Properties properties) {
        super(properties, state -> cellShape(state.getValue(HAND), state.getValue(CELL)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HAND, CELL);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        int cell = state.getValue(CELL);
        DoorHingeSide hand = state.getValue(HAND) == DoorHingeSide.LEFT ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
        return super.mirror(state, mirror).setValue(HAND, hand).setValue(CELL, cell < 4 ? cell ^ 1 : cell);
    }

    // Only one model draws the diagonal. Clip its collision into every cell it crosses.
    private static VoxelShape cellShape(DoorHingeSide hand, int cell) {
        boolean left = hand == DoorHingeSide.LEFT;
        int elbow = left ? 26 : 6;
        VoxelShape pipe = Shapes.or(box(12, 0, 12, 20, 7, 20),
                box(11, 7, 11, 21, 15, 21),
                box(elbow - 5, 17, 11, elbow + 5, 25, 21),
                box(elbow - 4, 18, 2, elbow + 4, 24, 11),
                box(elbow - 6, 16, 0, elbow + 6, 26, 2));
        // The two collars enclose both ends of the 45-degree segment.
        double width = 3 * Math.sqrt(2);
        for (int y = 11; y < 21; y++) {
            int center = 16 + (left ? y - 11 : 10 - y);
            pipe = Shapes.or(pipe, box(center - width, y, 13, center + 1 + width, y + 1, 19));
        }
        int x = cell < 4 ? cell % 2 : elbow / 16;
        int y = cell < 4 ? 0 : 1;
        int z = cell < 4 ? cell / 2 : cell - 4;
        return Shapes.join(pipe.move(-x, -y, -z), Shapes.block(), BooleanOp.AND);
    }
}
