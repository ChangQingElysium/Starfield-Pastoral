package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** The affirmative answer to Alex's offer spends the household's current balance. */
public final class FundAlexProjectCommand implements EventCommand {
    @Override public void start(EventPlayer player) { player.sendServerAction("fund_alex_project", ""); }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
