package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class WinterStarTreeBlock extends LuauGeoFestivalDecorBlock {
    public static final BooleanProperty CENTERPIECE = BooleanProperty.create("centerpiece");

    public WinterStarTreeBlock(Properties properties, String modelId) {
        super(properties, modelId);
        registerDefaultState(defaultBlockState().setValue(CENTERPIECE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CENTERPIECE);
    }
}
