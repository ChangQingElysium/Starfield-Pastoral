package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.player.SkillType;

public final class LearnFishingBasicsCommand implements EventCommand {
    @Override public void start(EventPlayer player) {
        player.sendServerAction("learn_fishing_basics", "");
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return true; }

    @Override public void onSkip(EventPlayer player) {
        // The original skip handler checks the effective level, including food buffs.
        if (ClientPlayerDataCache.getSkillLevel(SkillType.FISHING) < 1) start(player);
    }
}
