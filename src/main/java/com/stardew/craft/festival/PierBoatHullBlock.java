package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;

/** Fixed scenery for the bottle boat and the skiff linking the two Night Market piers. */
public final class PierBoatHullBlock extends NightMarketBoatBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/night_market/pier_boats/parts.json");

    public PierBoatHullBlock() {
        super(PARTS, SoundType.WOOD);
    }

    @Override protected Palette palette() {
        return PARTS;
    }
}
