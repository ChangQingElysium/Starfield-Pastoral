package com.stardew.craft.festival;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class DecorationBoatHullBlock extends FestivalSceneryBlock {
    private static final Palette PALETTE = new Palette("/data/stardewcraft/night_market/decoration_boat/parts.json");
    public static final IntegerProperty PART = PALETTE.property;

    public DecorationBoatHullBlock() { super(PALETTE, SoundType.WOOD); }

    @Override protected Palette palette() { return PALETTE; }
}
