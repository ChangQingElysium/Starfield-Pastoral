package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Grants the handmade outfit when the reward cue plays or is skipped. */
public final class GrantEmilyClothesCommand implements EventCommand {
    @Override
    public void start(EventPlayer player) {
        player.sendServerAction("grant_emily_clothes", "");
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return true; }

    @Override
    public void onSkip(EventPlayer player) {
        start(player);
    }
}
