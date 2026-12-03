package com.stardew.craft.block.utility;

import net.minecraft.world.level.block.SoundType;

/** The cushion ends at ten model units. Both cells belong to the same seat. */
public final class CrystalChairBlock extends UpholsteredChairBlock {
    public CrystalChairBlock() {
        super(Properties.of().noOcclusion().strength(1.5F).sound(SoundType.AMETHYST),
                "stardewcraft:decor/night_market/crystal_chair",
                10.0 / 16.0);
    }
}
