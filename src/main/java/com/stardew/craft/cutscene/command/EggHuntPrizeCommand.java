package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Lewis hands the local winner their prize at the original awardFestivalPrize cue. */
public final class EggHuntPrizeCommand implements EventCommand {
    @Override
    public void start(EventPlayer player) {
        player.sendServerAction("egg_hunt_prize", "");
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return true; }

    @Override
    public void onSkip(EventPlayer player) {
        start(player);
    }
}
