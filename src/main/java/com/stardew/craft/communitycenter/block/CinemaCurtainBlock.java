package com.stardew.craft.communitycenter.block;

import com.stardew.craft.festival.FestivalSceneryBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Grid sections of the two permanently hung auditorium side curtains. */
public final class CinemaCurtainBlock extends FestivalSceneryBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/communitycenter/cinema_curtain_shapes.json");
    private final IntegerProperty section;

    public CinemaCurtainBlock() {
        super(PARTS, SoundType.WOOL);
        section = (IntegerProperty) getStateDefinition().getProperty("part");
    }

    public BlockState section(boolean rightWing, int row, int column) {
        return defaultBlockState().setValue(section, (rightWing ? 10 : 0) + row * 2 + column);
    }

    @Override
    protected Palette palette() {
        return PARTS;
    }
}
