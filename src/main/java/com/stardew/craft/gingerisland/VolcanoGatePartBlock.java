package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fixed north-facing return gate. The authored panel is backed by a full masonry pier. */
public final class VolcanoGatePartBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 12);
    private static final VoxelShape GRILLE = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape SILL = Block.box(0, 0, 5, 16, 1, 11);

    public VolcanoGatePartBlock(Properties props) {
        super(props.lightLevel(state -> panel(state.getValue(PART)) ? 10 : 0));
        registerDefaultState(defaultBlockState().setValue(PART, 0));
    }

    static boolean panel(int part) { return part == 3 || part == 4 || part >= 6; }

    static void updatePanel(net.minecraft.server.level.ServerLevel level, BlockPos gate, int total, int pressed) {
        var pos = gate.above().west();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof VolcanoGatePartBlock) || !panel(state.getValue(PART))) return;
        int first = switch (total) {
            case 1 -> 3;
            case 2 -> 6;
            case 3 -> 9;
            default -> throw new IllegalArgumentException("Unsupported gate switch count " + total);
        };
        if (state.getValue(PART) != first + pressed) {
            level.setBlock(pos, state.setValue(PART, first + pressed), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) {
        states.add(PART);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case 0, 1 -> GRILLE;
            case 2 -> SILL;
            case 5 -> Block.box(0, 0, 0, 16, 8, 16);
            default -> super.getShape(state, level, pos, context);
        };
    }
}
