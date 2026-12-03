package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Starts an NPC conversation topic for the given number of in-game days. */
public record AddConversationTopicCommand(String id, int days) implements EventCommand {
    @Override public void start(EventPlayer player) {
        player.sendServerAction("add_conversation_topic", days + ":" + id);
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return true; }
    @Override public void onSkip(EventPlayer player) { start(player); }
}
