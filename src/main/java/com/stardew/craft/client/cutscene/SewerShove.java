package com.stardew.craft.client.cutscene;

import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.world.entity.Mob;

/** The two synchronized positionOffset runs in Sewer/691039, leaving room for the player. */
public final class SewerShove implements EventCommand {
    private final boolean apart;
    private Mob dwarf, krobus;
    private double initialDwarfX, initialKrobusX;
    private int ticks;

    public SewerShove(boolean apart) { this.apart = apart; }

    @Override public void start(EventPlayer scene) {
        dwarf = scene.getActor("dwarf");
        krobus = scene.getActor("krobus");
        if (dwarf != null && krobus != null) {
            initialDwarfX = dwarf.getX();
            initialKrobusX = krobus.getX();
        }
        ticks = 0;
    }

    @Override public void tick(EventPlayer scene) {
        if (dwarf == null || krobus == null) return;
        double t = Math.min(1.0, ++ticks / (apart ? 4.0 : 10.0));
        double offset = (apart ? -1.0 : .66) * t;
        dwarf.setPos(initialDwarfX + offset, dwarf.getY(), dwarf.getZ());
        krobus.setPos(initialKrobusX - offset, krobus.getY(), krobus.getZ());
    }

    @Override public boolean isComplete() {
        return dwarf == null || krobus == null || ticks >= (apart ? 4 : 10);
    }
}
