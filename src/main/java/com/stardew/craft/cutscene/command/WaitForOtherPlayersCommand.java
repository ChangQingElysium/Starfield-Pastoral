package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.gui.common.FestivalReadyScreen;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;

public final class WaitForOtherPlayersCommand implements EventCommand {
    private final String gate;
    private FestivalReadyScreen screen;
    private boolean done;

    public WaitForOtherPlayersCommand(String gate) { this.gate = gate; }
    @Override public void start(EventPlayer player) { player.sendServerAction("festival_ready", gate); }
    @Override public void tick(EventPlayer player) {
        var mc = Minecraft.getInstance();
        if (!done && screen != null && mc.screen == null) mc.setScreen(screen);
    }
    @Override public boolean isComplete() { return done; }

    public void status(int ready, int total) {
        if (done || total < 1 || ready < 1 || ready > total) return;
        var mc = Minecraft.getInstance();
        if (ready == total) {
            done = true;
            if (screen != null && mc.screen == screen) mc.setScreen(null);
        } else {
            if (screen == null) screen = new FestivalReadyScreen(ready, total);
            else screen.counts(ready, total);
            if (mc.screen == null) mc.setScreen(screen);
        }
    }
}
