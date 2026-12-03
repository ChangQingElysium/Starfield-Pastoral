package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;

/** The Mermaid Show entrance has its own native door in the hull opening. */
public final class MermaidBoatHullBlock extends NightMarketBoatBlock {
    private static final Palette PALETTE = new Palette("/data/stardewcraft/night_market/mermaid_boat/parts.json");

    public MermaidBoatHullBlock() { super(PALETTE, SoundType.WOOD); }

    @Override protected Palette palette() { return PALETTE; }
}
