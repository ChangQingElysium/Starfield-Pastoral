package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class LeahCottageBlock extends InteriorCellBlock {
    private static final Part[] PARTS = pieces("leah_pieces");
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, PARTS.length - 1);

    public LeahCottageBlock() {
        super(PARTS, PIECE);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PIECE);
    }
}
