package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Records the original $r response ID for subsequent $p dialogue. */
public record RecordDialogueAnswerCommand(String id) implements EventCommand {
    @Override public void start(EventPlayer player) { player.recordDialogueAnswer(id); }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    @Override public boolean isStateCommand() { return true; }
    @Override public void onSkip(EventPlayer player) { start(player); }
}
