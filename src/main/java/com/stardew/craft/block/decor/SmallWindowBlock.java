package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** A short arched sash with a paintable frame and weather-sensitive glass. */
public final class SmallWindowBlock extends PaintedDaylightWindowBlock {
    public SmallWindowBlock() {
        super("stardewcraft:block/decor/small_window/small_window", 2, 0, 0, 13, 16, 22);
    }

    @Override protected boolean admitsDaylight(ServerLevel level, BlockPos pos) {
        return !DaylightWindow.dark(level, pos);
    }
}
