package com.stardew.craft.cutscene.server;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Position in the ordered, top-level wait commands of one authorized playback. */
final class FestivalPlaybackGates {
    record Gate(int token, String name) {}
    private final List<Gate> script;
    private int released;
    private boolean waiting;
    private int lastReady = -1;
    private int lastTotal = -1;

    FestivalPlaybackGates(List<JsonObject> commands) {
        var gates = new ArrayList<Gate>();
        for (int index = 0; index < commands.size(); index++) {
            var command = commands.get(index);
            if (command.has("cmd") && "wait_for_other_players".equals(command.get("cmd").getAsString())) {
                gates.add(new Gate(index, command.get("gate").getAsString()));
            }
        }
        script = List.copyOf(gates);
    }

    boolean permits(int token) {
        return finished() || token <= script.get(released).token();
    }

    boolean arrive(int token, String name) {
        if (finished() || waiting) return false;
        Gate next = script.get(released);
        if (next.token() != token || !next.name().equals(name)) return false;
        waiting = true;
        return true;
    }

    boolean readyFor(int index) { return released > index || (released == index && waiting); }
    boolean waiting() { return waiting; }
    int index() { return released; }
    boolean finished() { return released == script.size(); }
    int token() { return script.get(released).token(); }

    boolean update(int ready, int total) {
        if (!waiting || (ready == lastReady && total == lastTotal)) return false;
        lastReady = ready;
        lastTotal = total;
        if (ready == total) {
            released++;
            waiting = false;
            lastReady = -1;
            lastTotal = -1;
        }
        return true;
    }
}
