package com.stardew.craft.cutscene.data;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/** The end of the east-beach pier, corresponding to Beach (84,40). */
public final class KrobusCove {
    public static final String EVENT = "krobus_moonlit_cove";
    public static final BlockPos PIER = new BlockPos(123,59,160);
    public static final BlockPos WATER = new BlockPos(123,59,164);
    public static final ChunkPos VIEW = new ChunkPos(WATER);

    private KrobusCove() {}
}
