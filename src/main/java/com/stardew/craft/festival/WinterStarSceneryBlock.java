package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class WinterStarSceneryBlock extends FestivalSceneryBlock {
    private static final Palette PALETTE = new Palette("/data/stardewcraft/winter_star/parts.json");
    public static final IntegerProperty PART = PALETTE.property;

    public WinterStarSceneryBlock() { super(PALETTE, SoundType.WOOD); }

    static boolean isRetiredCarpet(net.minecraft.world.level.block.state.BlockState state) {
        return state.getBlock() instanceof WinterStarSceneryBlock && state.getValue(PART) >= 87 && state.getValue(PART) <= 102;
    }

    @Override protected Palette palette() { return PALETTE; }
    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.winter25"; }
}
