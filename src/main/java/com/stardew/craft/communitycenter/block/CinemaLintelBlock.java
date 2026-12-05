package com.stardew.craft.communitycenter.block;

import com.stardew.craft.festival.FestivalSceneryBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Carved timber and the ceiling recess above the screen. */
public final class CinemaLintelBlock extends FestivalSceneryBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/communitycenter/cinema_lintel_shapes.json");
    private final IntegerProperty section;

    public CinemaLintelBlock() {
        super(PARTS, SoundType.WOOD);
        section = (IntegerProperty) getStateDefinition().getProperty("part");
    }

    public BlockState section(int part) {
        return defaultBlockState().setValue(section, part);
    }

    @Override
    protected Palette palette() {
        return PARTS;
    }
}
