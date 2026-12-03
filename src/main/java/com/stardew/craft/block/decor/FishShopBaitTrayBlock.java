package com.stardew.craft.block.decor;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Fixed displays on Willy's sales counters. Contents correspond to the FishShop map actions. */
public final class FishShopBaitTrayBlock extends MapDecorStaticBlock {
    public enum Stock implements StringRepresentable {
        WEED, SHRIMP, CHUM, GRIT, WORMS, ROE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Stock> STOCK = EnumProperty.create("stock", Stock.class);

    public FishShopBaitTrayBlock(Properties properties) {
        super(properties, "stardewcraft:block/fish_shop/shrimp", 0, 0, 1, 16, 4, 15);
        registerDefaultState(defaultBlockState().setValue(STOCK, Stock.SHRIMP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STOCK);
    }
}
