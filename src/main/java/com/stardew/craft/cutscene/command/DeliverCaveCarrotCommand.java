package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** AnimalShop/92 settles the delivery after the farmer steps in and before skipping unlocks. */
public final class DeliverCaveCarrotCommand implements EventCommand {
    @Override public void start(EventPlayer player) { player.sendServerAction("deliver_cave_carrot", ""); }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
