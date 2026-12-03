package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;

public record ClosePlayerEyesCommand(String actor, int ticks) implements EventCommand {
    @Override public void start(EventPlayer player) {
        if (player.getActor(actor) instanceof EventPlayerActorEntity farmer) farmer.closeEyes(ticks);
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
