package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;

public final class MagicBoatBlock extends NightMarketShopBoatBlock {
    private static final String DATA = "/data/stardewcraft/night_market/magic_boat/";
    private static final Palette PALETTE = new Palette(DATA + "parts.json");

    public MagicBoatBlock() {
        super(PALETTE, SoundType.COPPER, DATA);
    }

    @Override protected Palette palette() { return PALETTE; }
    @Override public String getDescriptionId() { return "stardewcraft.location.night_market_magic_boat"; }
}
