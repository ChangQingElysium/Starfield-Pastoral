package com.stardew.craft.communitycenter.block;

import com.stardew.craft.festival.FestivalSceneryBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Tensioned screen, masking and bottom rail, indexed across twelve columns. */
public final class CinemaScreenBlock extends FestivalSceneryBlock {
    private static final Palette PARTS = new Palette("/data/stardewcraft/communitycenter/cinema_screen_shapes.json");
    private final IntegerProperty section;

    public CinemaScreenBlock() {
        super(PARTS, SoundType.WOOL);
        section = (IntegerProperty) getStateDefinition().getProperty("part");
    }

    public BlockState section(int part) {
        return defaultBlockState().setValue(section, part);
    }

    /** Film bounds relative to the auditorium projection anchor, in blocks. */
    public record Aperture(float left, float right, float bottom, float height, float depth) {}

    public static Aperture aperture(boolean fitted, boolean original) {
        float height = fitted ? 61f / 16 : 4f;
        float halfWidth = height * (original ? 90f / 61 : 3f) / 2;
        return new Aperture(6 - halfWidth, 6 + halfWidth, fitted ? 2f / 16 : 0,
                height, (fitted ? -2f / 16 : 0) + .007f);
    }

    @Override
    protected Palette palette() {
        return PARTS;
    }
}
