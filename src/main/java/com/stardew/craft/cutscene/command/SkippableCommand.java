package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;

/**
 * Changes the live skip gate at this point in the script.
 */
public class SkippableCommand implements EventCommand {

    private final boolean enabled;

    public SkippableCommand() {
        this(true);
    }

    public SkippableCommand(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public void start(EventPlayer player) {
        player.setSkippable(enabled);
    }

    @Override
    public void tick(EventPlayer player) {}

    @Override
    public boolean isComplete() {
        return true;
    }
}
