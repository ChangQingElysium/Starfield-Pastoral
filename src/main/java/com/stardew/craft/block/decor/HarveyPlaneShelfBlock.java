package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Each section of the bedroom shelf carries one painted miniature. */
public final class HarveyPlaneShelfBlock extends MapDecorWallStaticBlock {
    public static final IntegerProperty LIVERY = IntegerProperty.create("livery", 0, 2);

    public HarveyPlaneShelfBlock(Properties properties) {
        super(properties, "stardewcraft:block/harvey/plane_shelf", 0, 3.5, 5, 16, 8, 16);
        registerDefaultState(defaultBlockState().setValue(LIVERY, 0));
    }

    public static int paint(BlockState state) {
        return switch (state.getValue(LIVERY)) {
            case 0 -> 0xFFFFA18C;
            case 1 -> 0xFF85F08C;
            default -> 0xFF85A1FF;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIVERY);
    }
}
