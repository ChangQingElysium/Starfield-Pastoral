package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** The landscape easel stays on the pier after the night's single print is purchased. */
public final class NightMarketEaselBlock extends MapDecorStaticBlock {
    public static final IntegerProperty PAINTING = IntegerProperty.create("painting", 0, 9);

    public NightMarketEaselBlock(Properties properties) {
        super(properties, "stardewcraft:festival/night_market/lupini_easel", -15, 0, 1, 15, 28, 13);
        registerDefaultState(defaultBlockState().setValue(PAINTING, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PAINTING);
    }

}
