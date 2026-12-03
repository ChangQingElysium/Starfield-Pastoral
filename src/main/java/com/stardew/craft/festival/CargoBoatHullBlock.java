package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;

/** The unstaffed freighter moored across the Night Market pier. */
public final class CargoBoatHullBlock extends NightMarketBoatBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/night_market/cargo_boat/parts.json");

    public CargoBoatHullBlock() {
        super(PARTS, SoundType.WOOD);
    }

    @Override
    protected Palette palette() {
        return PARTS;
    }
}
