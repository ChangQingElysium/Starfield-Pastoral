package com.stardew.craft.communitycenter.block;

import com.stardew.craft.festival.FestivalSceneryBlock;
import net.minecraft.world.level.block.SoundType;

/** Fixed illuminated camera marquee shared by the two cinema facades. */
public final class CinemaMarqueeBlock extends FestivalSceneryBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/communitycenter/cinema_marquee_shapes.json");

    public CinemaMarqueeBlock() {
        super(PARTS, SoundType.METAL);
    }

    @Override
    protected Palette palette() {
        return PARTS;
    }
}
