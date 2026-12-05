package com.stardew.craft.communitycenter.data;

import com.google.gson.Gson;
import com.stardew.craft.util.StardewDeterministicRandom;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Stardew 1.6.15 BundleGenerator, using resolved object IDs instead of fuzzy English item names. */
public final class RemixedBundles {
    private static final Gson JSON = new Gson();
    private static final List<Area> AREAS = load();

    private static final Map<String, Sprite> SPRITES = sprites();

    private RemixedBundles() {}

    // The slot is a progress key. Shuffled bulletin board bundles keep their original artwork.
    public record Sprite(boolean extra, int index) {}

    private static Map<String, Sprite> sprites() {
        var sprites = new LinkedHashMap<String, Sprite>();
        for (var area : AREAS) {
            var recipes = new ArrayList<>(area.pool);
            area.sets.forEach(recipes::addAll);
            for (var recipe : recipes) {
                boolean extra = recipe.sprite.startsWith("extra:");
                sprites.put(recipe.key, new Sprite(extra, Integer.parseInt(recipe.sprite.substring(
                        extra ? "extra:".length() : 0))));
            }
        }
        return Map.copyOf(sprites);
    }

    public static Sprite sprite(BundleDefinition definition) {
        Sprite sprite = SPRITES.get(definition.displayNameKey());
        return sprite != null ? sprite : new Sprite(false, definition.bundleId());
    }

    private record Area(int area, List<Integer> slots, List<List<Recipe>> sets, List<Recipe> pool) {}
    private record Recipe(int index, String name, String key, String sprite, int color,
                          String reward, int pick, int required, String items) {}

    private static List<Area> load() {
        String path = "/data/stardewcraft/communitycenter/remixed.json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                RemixedBundles.class.getResourceAsStream(path), path), StandardCharsets.UTF_8)) {
            return List.of(JSON.fromJson(reader, Area[].class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String save(List<BundleDefinition> bundles) {
        return JSON.toJson(bundles);
    }

    public static List<BundleDefinition> load(String saved) {
        return List.of(JSON.fromJson(saved, BundleDefinition[].class));
    }

    public static List<BundleDefinition> generate(long gameId, Collection<BundleDefinition> defaults) {
        var rng = StardewDeterministicRandom.createFromDoubles((double) gameId * 9, 0, 0, 0, 0);
        var result = new LinkedHashMap<Integer, BundleDefinition>();
        for (var bundle : defaults) result.put(bundle.bundleId(), bundle);
        for (var area : AREAS) {
            // Select the entire room before drawing any ingredients. Even a single
            // available set consumes a random draw in RandomExtensions.ChooseFrom.
            var selected = new LinkedHashMap<Integer, Recipe>();
            if (!area.sets.isEmpty()) {
                for (var recipe : choose(area.sets, rng)) selected.put(recipe.index, recipe);
            }
            var pool = new ArrayList<>(area.pool);
            for (int i = 0; i < area.slots.size(); i++) {
                if (selected.containsKey(i)) continue;
                int slot = i;
                var choices = pool.stream().filter(r -> r.index == slot).toList();
                if (choices.isEmpty()) choices = pool.stream().filter(r -> r.index == -1).toList();
                if (choices.isEmpty()) continue;
                var recipe = choose(choices, rng);
                pool.remove(recipe);
                selected.put(i, recipe);
            }
            selected.forEach((index, recipe) -> {
                int id = area.slots.get(index);
                var items = ingredients(recipe.items, rng);
                while (recipe.pick >= 0 && items.size() > recipe.pick) {
                    items.remove(rng.nextInt(items.size()));
                }
                int required = recipe.required < 0 ? items.size() : recipe.required;
                result.put(id, new BundleDefinition(id, area.area, recipe.name, recipe.key,
                        recipe.reward, List.copyOf(items), recipe.color, required));
            });
        }
        return List.copyOf(result.values());
    }

    private static <T> T choose(List<T> choices, StardewDeterministicRandom rng) {
        return choices.get(rng.nextInt(choices.size()));
    }

    private static List<BundleIngredient> ingredients(String text, StardewDeterministicRandom rng) {
        // ParseRandomTags resolves the rightmost group first, including [one item].
        for (int start; (start = text.lastIndexOf('[')) >= 0;) {
            int end = text.indexOf(']', start);
            var choices = List.of(text.substring(start + 1, end).split("\\|"));
            text = text.substring(0, start) + choose(choices, rng) + text.substring(end + 1);
        }
        return new ArrayList<>(BundleDataManager.parseIngredients(text.replace(',', ' ')));
    }
}
