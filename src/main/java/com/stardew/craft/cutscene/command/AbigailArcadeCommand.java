package com.stardew.craft.cutscene.command;

import com.google.gson.JsonObject;
import com.stardew.craft.client.gui.arcade.PrairieKingScreen;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;

/** The source event forks after the playable co-op wave returns its result. */
public final class AbigailArcadeCommand implements EventCommand {
    private final SceneSequenceCommand win, loss;
    private SceneSequenceCommand ending;
    private final MusicCommand victoryMusic = new MusicCommand("MUSIC_JAUNTY");

    public AbigailArcadeCommand(JsonObject data) {
        win = new SceneSequenceCommand(data.getAsJsonArray("win"));
        loss = new SceneSequenceCommand(data.getAsJsonArray("loss"));
    }

    @Override public void start(EventPlayer player) {
        new StopMusicCommand().start(player);
        com.stardew.craft.cutscene.runtime.EventScreenFade.clear();
        Minecraft.getInstance().setScreen(new PrairieKingScreen(won -> {
            com.stardew.craft.cutscene.runtime.EventScreenFade.startFadeFromBlack(8);
            ending = won ? win : loss;
            if (won) victoryMusic.start(player);
            ending.start(player);
        }));
    }

    @Override public void tick(EventPlayer player) {
        if (ending != null) ending.tick(player);
    }

    @Override public boolean isComplete() { return ending != null && ending.isComplete(); }
}
