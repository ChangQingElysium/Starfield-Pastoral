package com.stardew.craft.festival;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Reconstruct the visual timeline while keeping raw command indices for the server's action and end gate. */
public final class MoonlightPlayback {
    private MoonlightPlayback() {}

    public static List<JsonObject> resume(List<JsonObject> script, int sailingTicks) {
        if (sailingTicks < 0) return script;
        var result = new ArrayList<>(script);
        int entryCamera = -1;
        JsonObject previousCamera = null;
        for (int i = 0; i < script.size(); i++) {
            var cmd = script.get(i);
            if (cmd.has("before_sailing") && cmd.get("before_sailing").getAsBoolean()) {
                result.set(i, null);
                continue;
            }
            String type = cmd.get("cmd").getAsString();
            if (!cmd.has("sail_at")) {
                if ("camera".equals(type) && entryCamera < 0) {
                    entryCamera = i;
                    previousCamera = cmd;
                }
                continue;
            }
            int start = cmd.get("sail_at").getAsInt();
            int elapsed = sailingTicks - start;
            if (elapsed <= 0 || !cmd.has("ticks")) continue;
            int duration = cmd.get("ticks").getAsInt();
            if (duration <= 0) continue; // Instant stage cues can be safely confirmed again.
            if ("camera".equals(type) && previousCamera != null) {
                double fraction = Math.min(1, elapsed / (double) duration);
                double blend = fraction * fraction * (3 - 2 * fraction);
                var lens = previousCamera.deepCopy();
                for (String field : List.of("x", "y", "z", "pitch", "yaw")) {
                    double from = previousCamera.get(field).getAsDouble();
                    double distance = cmd.get(field).getAsDouble() - from;
                    if ("yaw".equals(field)) distance = net.minecraft.util.Mth.wrapDegrees(distance);
                    lens.addProperty(field, from + blend * distance);
                }
                lens.addProperty("ticks", 0);
                result.set(entryCamera, lens);
                previousCamera = cmd;
            }
            if (elapsed >= duration) result.set(i, null);
            else {
                var remaining = cmd.deepCopy();
                remaining.addProperty("ticks", duration - elapsed);
                result.set(i, remaining);
            }
        }
        return result;
    }
}
