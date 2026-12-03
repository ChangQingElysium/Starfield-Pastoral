package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class IceFestivalSceneryBlock extends FestivalSceneryBlock {
    private static final Palette PALETTE = new Palette("/data/stardewcraft/ice_festival/parts.json");
    public static final IntegerProperty PART = PALETTE.property;

    public IceFestivalSceneryBlock() { super(PALETTE, SoundType.SNOW); }

    @Override protected Palette palette() { return PALETTE; }
    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.winter8"; }
}
