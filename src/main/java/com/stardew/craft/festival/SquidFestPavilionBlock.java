package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;

public final class SquidFestPavilionBlock extends FestivalSceneryBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/squid_fest/parts.json");

    public SquidFestPavilionBlock() { super(PARTS, SoundType.WOOD); }

    @Override protected Palette palette() { return PARTS; }
    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.squidfest"; }
}
