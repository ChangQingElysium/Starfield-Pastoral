package com.stardew.craft.cutscene.data;

import com.google.gson.JsonObject;
import com.stardew.craft.api.v1.world.StardewRegion;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Describes how an event is triggered: enter_area, interact_npc, or time_check.
 */
public record EventTrigger(String type, String location, String npc,
                            double[] areaMin, double[] areaMax, List<StardewRegion.Box> areas, JsonObject raw) {

    public static EventTrigger fromJson(JsonObject obj) {
        String type = obj.get("type").getAsString();
        String location = obj.has("location") ? obj.get("location").getAsString() : null;
        String npc = obj.has("npc") ? obj.get("npc").getAsString() : null;

        double[] areaMin = null;
        double[] areaMax = null;
        // Format A (flat): "area_min": [...], "area_max": [...]
        if (obj.has("area_min") && obj.has("area_max")) {
            areaMin = jsonArrayToDoubles(obj, "area_min");
            areaMax = jsonArrayToDoubles(obj, "area_max");
        }
        // Format B (nested): "area": { "min": [...], "max": [...] }
        else if (obj.has("area")) {
            JsonObject area = obj.getAsJsonObject("area");
            areaMin = jsonArrayToDoubles(area, "min");
            areaMax = jsonArrayToDoubles(area, "max");
        }

        JsonObject raw = obj.deepCopy();
        raw.remove("type");
        List<StardewRegion.Box> areas = new ArrayList<>();
        if (obj.has("areas")) {
            if (obj.has("area") || obj.has("area_min") || obj.has("area_max") || obj.getAsJsonArray("areas").isEmpty()) {
                throw new IllegalArgumentException("areas must be nonempty and used without a single area");
            }
            for (var element : obj.getAsJsonArray("areas")) {
                JsonObject box = element.getAsJsonObject();
                areas.add(new StardewRegion.Box(corner(box, "min"), corner(box, "max")));
            }
        }
        return new EventTrigger(type, location, npc, areaMin, areaMax, List.copyOf(areas), raw);
    }

    private static BlockPos corner(JsonObject box, String key) {
        var coords = box.getAsJsonArray(key);
        if (coords.size() != 3) {
            throw new IllegalArgumentException("area corner requires three block coordinates");
        }
        return new BlockPos(coords.get(0).getAsBigDecimal().intValueExact(),
                coords.get(1).getAsBigDecimal().intValueExact(), coords.get(2).getAsBigDecimal().intValueExact());
    }

    private static double[] jsonArrayToDoubles(JsonObject parent, String key) {
        var arr = parent.getAsJsonArray(key);
        double[] result = new double[arr.size()];
        for (int i = 0; i < arr.size(); i++) {
            result[i] = arr.get(i).getAsDouble();
        }
        return result;
    }
}
