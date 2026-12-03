package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Preserves Event.end dialogue for the next ordinary NPC conversation. */
public record QueueNpcDialogueCommand(String npc, String text, boolean applyOnSkip) implements EventCommand {
    @Override public void start(EventPlayer player) { player.sendServerAction("queue_npc_dialogue", npc + ":" + text); }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return true; }
    @Override public void onSkip(EventPlayer player) { if (applyOnSkip) start(player); }
}
