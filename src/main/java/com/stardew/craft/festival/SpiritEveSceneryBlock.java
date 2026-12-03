package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class SpiritEveSceneryBlock extends FestivalSceneryBlock {
    private static final Palette PALETTE = new Palette("/data/stardewcraft/spirit_eve/parts.json");
    public static final IntegerProperty PART = PALETTE.property;

    public SpiritEveSceneryBlock() { super(PALETTE, SoundType.WOOD); }

    @Override protected Palette palette() { return PALETTE; }
    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.fall27"; }
}
