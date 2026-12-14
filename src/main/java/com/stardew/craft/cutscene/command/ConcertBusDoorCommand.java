package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.core.BlockPos;

/** Private to the viewer of Sam's concert. The parked bus and its shared collision stay in place. */
public final class ConcertBusDoorCommand implements EventCommand {
    public static final BlockPos BUS = com.stardew.craft.desert.BusLayout.TOWN;
    private final boolean open;
    private int ticks;

    public ConcertBusDoorCommand(boolean open) { this.open = open; }

    @Override public void start(EventPlayer player) { ticks = 0; }
    @Override public void tick(EventPlayer player) {
        float fraction = ++ticks / 12f;
        player.setConcertDoorFraction(open ? fraction : 1 - fraction);
    }
    @Override public boolean isComplete() { return ticks >= 12; }
}
