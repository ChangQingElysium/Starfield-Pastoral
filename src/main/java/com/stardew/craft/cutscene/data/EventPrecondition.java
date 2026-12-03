package com.stardew.craft.cutscene.data;

import com.google.gson.JsonObject;

/**
 * A single precondition for an event trigger.
 * All preconditions in an event must pass for it to fire.
 */
public record EventPrecondition(String type, JsonObject raw) {

    public String getString(String key) {
        return raw.has(key) ? raw.get(key).getAsString() : null;
    }

    public int getInt(String key, int fallback) {
        return raw.has(key) ? raw.get(key).getAsInt() : fallback;
    }

    /** SEASON_DAY uses the season and day together, including when the event negates it. */
    public boolean includesSeasonDay(com.stardew.craft.time.StardewTimeManager clock) {
        if (!clock.getSeasonName().equalsIgnoreCase(getString("season"))) return false;
        for (var day : raw.getAsJsonArray("days")) {
            if (day.getAsInt() == clock.getCurrentDay()) return true;
        }
        return false;
    }

    /** Original event precondition a, mapped to the arriving player’s MC doorway. */
    public boolean isArrivalTile(net.minecraft.world.entity.player.Player player) {
        if (player == null) return false;
        var min = raw.getAsJsonArray("min");
        var max = raw.getAsJsonArray("max");
        var tile = player.blockPosition();
        return tile.getX() >= min.get(0).getAsInt() && tile.getX() <= max.get(0).getAsInt()
                && tile.getY() >= min.get(1).getAsInt() && tile.getY() <= max.get(1).getAsInt()
                && tile.getZ() >= min.get(2).getAsInt() && tile.getZ() <= max.get(2).getAsInt();
    }

    public static EventPrecondition fromJson(JsonObject obj) {
        return new EventPrecondition(obj.get("type").getAsString(), obj);
    }
}
