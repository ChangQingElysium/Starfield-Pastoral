package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;

public final class TravelingMerchantBoatBlock extends NightMarketShopBoatBlock {
    private static final String DATA = "/data/stardewcraft/night_market/traveling_merchant_boat/";
    private static final Palette PALETTE = new Palette(DATA + "parts.json");

    public TravelingMerchantBoatBlock() {
        super(PALETTE, SoundType.WOOD, DATA);
    }

    @Override protected Palette palette() { return PALETTE; }
}
