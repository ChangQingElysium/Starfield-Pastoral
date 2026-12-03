package com.stardew.craft.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Original friendship and recipe lists shared by perfection and personal unlocks. */
public record OriginalCollectionRequirements(java.util.Map<String, Integer> friends, List<String> cooking, List<String> crafting) {
    public static final OriginalCollectionRequirements INSTANCE = load();

    private static OriginalCollectionRequirements load() {
        String file = "/data/stardewcraft/ginger_island/perfection_requirements.json";
        try (var input = OriginalCollectionRequirements.class.getResourceAsStream(file)) {
            if (input == null) throw new IOException("Missing " + file);
            JsonObject contents = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            var friends = new java.util.LinkedHashMap<String, Integer>();
            contents.getAsJsonObject("friends").entrySet().forEach(row -> friends.put(row.getKey(), row.getValue().getAsInt()));
            return new OriginalCollectionRequirements(java.util.Map.copyOf(friends), strings(contents, "cooking"), strings(contents, "crafting"));
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot load perfection requirements", failure);
        }
    }

    private static List<String> strings(JsonObject object, String key) {
        var values = new ArrayList<String>();
        object.getAsJsonArray(key).forEach(row -> values.add(row.getAsString()));
        return List.copyOf(values);
    }
}
