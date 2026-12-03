package com.stardew.craft.cutscene.command;

import com.google.gson.JsonObject;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Cues share the track's start tick; chords, drum hits and dancers can enter on the same beat. */
public final class ConcertPerformanceCommand implements EventCommand {
    private record Cue(int millis, EventCommand command) {}
    private final List<Cue> cues = new ArrayList<>();
    private final List<EventCommand> playing = new ArrayList<>();
    private final int duration;
    private int next;
    private int elapsed;
    private int started;

    public ConcertPerformanceCommand(JsonObject score) {
        duration = score.get("duration_ms").getAsInt();
        int previous = 0;
        for (var entry : score.getAsJsonArray("cues")) {
            var cue = entry.getAsJsonObject();
            int time = cue.get("at_ms").getAsInt();
            if (time < previous || time > duration
                    || !Set.of("animate", "jump", "face_actor", "camera", "music").contains(cue.get("cmd").getAsString()))
                throw new IllegalArgumentException("Invalid concert cue " + cue);
            cues.add(new Cue(time, EventCommandFactory.create(cue)));
            previous = time;
        }
    }

    @Override public void start(EventPlayer player) {
        started = player.presentationTick();
        advance(player);
    }

    @Override public void tick(EventPlayer player) {
        for (var action : playing) action.tick(player);
        playing.removeIf(EventCommand::isComplete);
        advance(player);
    }

    private void advance(EventPlayer player) {
        elapsed = (player.presentationTick() - started) * 50;
        while (next < cues.size() && cues.get(next).millis <= elapsed) {
            var action = cues.get(next++).command;
            action.start(player);
            if (!action.isComplete()) playing.add(action);
        }
    }

    @Override public boolean isComplete() { return elapsed >= duration && playing.isEmpty(); }
}
