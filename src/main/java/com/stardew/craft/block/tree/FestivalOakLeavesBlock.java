package com.stardew.craft.block.tree;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Cut green boughs in the harvest festival maze retain their colour after placement. */
public final class FestivalOakLeavesBlock extends StardewLeavesBlock {
    public static final BooleanProperty HEDGE = BooleanProperty.create("festival_hedge");

    public FestivalOakLeavesBlock(Properties properties, boolean persistent) {
        super(properties, persistent);
        registerDefaultState(defaultBlockState().setValue(HEDGE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEDGE);
    }
}
