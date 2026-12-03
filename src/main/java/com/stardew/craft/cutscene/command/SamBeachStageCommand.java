package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.world.phys.Vec3;

/** The original Beach/733330 temporary beachStuff assembly. */
public record SamBeachStageCommand(boolean visible, Vec3 origin) implements EventCommand {
    @Override public void start(EventPlayer player) {
        com.stardew.craft.client.cutscene.SamBeachStage.place(visible, origin);
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
