package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The chance of each result of one of our geode drop tables ({@code data/stardewcraft/geode/drops}). Weights split the
 * whole; a {@code conditional} with a {@code chance} multiplies it in; {@code first_success} tries in order and passes
 * on what is left; {@code one_of_queries} / {@code eligible_choice} split evenly. Results behind progress or flag
 * conditions are marked {@code gated}: their chance is an estimate. Plain ids only, so it is unit-testable.
 */
public final class GeodeOdds {
    public record Result(String itemId, int count, double chance, boolean gated) {}

    public record Table(List<Result> results, boolean crusher) {}

    private GeodeOdds() {
    }

    public static Table read(JsonObject table) {
        Map<String, Result> out = new LinkedHashMap<>();
        JsonArray entries = table.has("entries") ? table.getAsJsonArray("entries") : new JsonArray();
        double total = 0;
        for (JsonElement e : entries) total += weight(e.getAsJsonObject());
        for (JsonElement e : entries) {
            JsonObject entry = e.getAsJsonObject();
            if (total > 0 && entry.has("query")) walk(entry.getAsJsonObject("query"), weight(entry) / total, false, out);
        }
        List<Result> results = new ArrayList<>(out.values());
        results.sort((a, b) -> Double.compare(b.chance(), a.chance()));
        boolean crusher = table.has("crusher_allowed") && table.get("crusher_allowed").getAsBoolean();
        return new Table(List.copyOf(results), crusher);
    }

    private static double weight(JsonObject entry) {
        return entry.has("weight") ? entry.get("weight").getAsDouble() : 1;
    }

    /** Spreads probability {@code p} over the items a query can yield. */
    private static void walk(JsonObject query, double p, boolean gated, Map<String, Result> out) {
        if (p <= 0 || !query.has("type")) return;
        String type = query.get("type").getAsString();
        JsonObject data = data(query);
        switch (type.substring(type.indexOf(':') + 1)) {
            case "item" -> {
                if (!data.has("item")) return;
                String id = data.get("item").getAsString();
                int count = data.has("count") ? Math.max(1, data.get("count").getAsInt()) : 1;
                out.merge(id, new Result(id, count, p, gated),
                        (a, b) -> new Result(a.itemId(), a.count(), a.chance() + b.chance(), a.gated() || b.gated()));
            }
            case "conditional" -> {
                boolean hasChance = data.has("chance");
                double c = hasChance ? data.get("chance").getAsDouble() : 1;
                boolean flags = data.has("minimum") || data.has("maximum") || data.has("condition");
                if (data.has("query")) walk(data.getAsJsonObject("query"), p * c, gated || flags, out);
                if (data.has("otherwise")) walk(data.getAsJsonObject("otherwise"), hasChance ? p * (1 - c) : p, gated || flags, out);
            }
            case "first_success" -> {
                double left = p;
                for (JsonElement child : array(data, "queries")) {
                    JsonObject q = child.getAsJsonObject();
                    walk(q, left, gated, out);
                    left *= 1 - success(q);
                    if (left <= 0) break;
                }
            }
            default -> {
                if (data.has("query")) walk(data.getAsJsonObject("query"), p, gated, out);
                JsonArray children = array(data, "queries");
                for (JsonElement child : children) walk(child.getAsJsonObject(), p / children.size(), gated, out);
            }
        }
    }

    /** How often a query yields anything at all, for first_success chains. Flag-gated tries count as never. */
    private static double success(JsonObject query) {
        String type = query.has("type") ? query.get("type").getAsString() : "";
        JsonObject data = data(query);
        if (type.endsWith(":conditional")) {
            if (data.has("otherwise")) return 1;
            if (data.has("chance")) return data.get("chance").getAsDouble();
            return 0;
        }
        if (type.endsWith(":with_actions") && data.has("query")) return success(data.getAsJsonObject("query"));
        return 1;
    }

    private static JsonObject data(JsonObject query) {
        return query.has("data") && query.get("data").isJsonObject() ? query.getAsJsonObject("data") : new JsonObject();
    }

    private static JsonArray array(JsonObject data, String key) {
        return data.has(key) && data.get(key).isJsonArray() ? data.getAsJsonArray(key) : new JsonArray();
    }
}
