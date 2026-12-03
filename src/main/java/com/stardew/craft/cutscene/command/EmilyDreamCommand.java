package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.cutscene.EmilyDreamscape;
import com.stardew.craft.cutscene.runtime.EventPlayer;

public record EmilyDreamCommand(Phase phase) implements EventCommand {
    public enum Phase { ENTER, SIGN, LEAVE }
    @Override public void start(EventPlayer player) {
        switch (phase) {
            case ENTER -> EmilyDreamscape.enter(player);
            case SIGN -> EmilyDreamscape.sign(player);
            case LEAVE -> EmilyDreamscape.clear();
        }
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() {return true;}
}
