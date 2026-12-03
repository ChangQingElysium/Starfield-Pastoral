package com.stardew.craft.festival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A pot belongs to one festival visit. Shorts stop evaluation at their position in the pot. */
final class LuauRound {
    record Ingredient(String item, int quality, int price, int edibility, boolean shorts) {}
    record Tasting(int reaction, List<Integer> changes) {}

    final Map<UUID, Ingredient> ingredients = new LinkedHashMap<>();
    final Set<UUID> greeted = new LinkedHashSet<>();
    final Set<UUID> cast = new LinkedHashSet<>();
    final Set<UUID> completed = new LinkedHashSet<>();
    private final Map<UUID, Integer> governorLinesRead = new LinkedHashMap<>();
    int leoLayout;

    String nextGovernorLine(UUID player, String key, boolean evenYear) {
        int index = governorLinesRead.getOrDefault(player, 0);
        int count = evenYear ? 1 : 2;
        if (index >= count) return null;
        return count == 1 ? key : new com.stardew.craft.npc.data.NpcDialoguePart(key, index, count).reference();
    }

    void advanceGovernorLine(UUID player) {
        governorLinesRead.merge(player, 1, Integer::sum);
    }

    Tasting taste(int guests) {
        int reaction = 5;
        var changes = new ArrayList<Integer>();
        for (Ingredient ingredient : ingredients.values()) {
            if (ingredient.shorts) return new Tasting(6, List.copyOf(changes));
            int quality = ingredient.quality, price = ingredient.price, edibility = ingredient.edibility;
            int rating = 5;
            if ((quality >= 2 && price >= 160) || (quality == 1 && price >= 300 && edibility > 10)) {
                rating = 4;
                changes.add(120);
            } else if (edibility >= 20 || price >= 100 || (price >= 70 && quality >= 1)) {
                rating = 3;
                changes.add(60);
            } else if ((price > 20 && edibility >= 10) || (price >= 40 && edibility >= 5)) {
                rating = 2;
            } else if (edibility >= 0) {
                rating = 1;
                changes.add(-50);
            }
            if (edibility > -300 && edibility < 0) {
                rating = 0;
                changes.add(-100);
            }
            reaction = Math.min(reaction, rating);
        }
        return new Tasting(ingredients.size() < guests ? 5 : reaction, List.copyOf(changes));
    }

    CompoundTag save() {
        var data = new CompoundTag();
        var rows = new ListTag();
        var ids = new LinkedHashSet<>(ingredients.keySet());
        ids.addAll(greeted);
        ids.addAll(cast);
        ids.addAll(governorLinesRead.keySet());
        for (UUID id : ids) {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            var food = ingredients.get(id);
            if (food != null) {
                row.putString("Item", food.item);
                row.putInt("Quality", food.quality);
                row.putInt("Price", food.price);
                row.putInt("Edibility", food.edibility);
                row.putBoolean("Shorts", food.shorts);
            }
            if (governorLinesRead.containsKey(id)) row.putInt("GovernorLines", governorLinesRead.get(id));
            row.putBoolean("Greeted", greeted.contains(id));
            row.putBoolean("Cast", cast.contains(id));
            row.putBoolean("Done", completed.contains(id));
            rows.add(row);
        }
        data.put("ContributorsAndGuests", rows);
        data.putInt("LeoLayout", leoLayout);
        return data;
    }

    static LuauRound load(CompoundTag data) {
        if (!(data.get("ContributorsAndGuests") instanceof ListTag rows)
            || !data.contains("LeoLayout", Tag.TAG_INT)) return null;
        var round = new LuauRound();
        round.leoLayout = data.getInt("LeoLayout");
        if (round.leoLayout < 0 || round.leoLayout > 2) return null;
        var ids = new LinkedHashSet<UUID>();
        for (var entry : rows) {
            if (!(entry instanceof CompoundTag row) || !row.hasUUID("Id")) return null;
            var id = row.getUUID("Id");
            if (!ids.add(id)) return null;
            if (row.contains("Item")) {
                if (row.getString("Item").isBlank() || ResourceLocation.tryParse(row.getString("Item")) == null
                    || !row.contains("Quality", Tag.TAG_INT) || !row.contains("Price", Tag.TAG_INT)
                    || !row.contains("Edibility", Tag.TAG_INT) || !row.contains("Shorts", Tag.TAG_BYTE)) return null;
                round.ingredients.put(id, new Ingredient(row.getString("Item"), row.getInt("Quality"),
                    row.getInt("Price"), row.getInt("Edibility"), row.getBoolean("Shorts")));
            }
            if (row.contains("GovernorLines")) {
                int read = row.getInt("GovernorLines");
                if (!row.contains("GovernorLines", Tag.TAG_INT) || read < 0 || read > 2) return null;
                round.governorLinesRead.put(id, read);
            }
            if (row.getBoolean("Greeted")) round.greeted.add(id);
            if (row.getBoolean("Cast")) round.cast.add(id);
            if (row.getBoolean("Done")) {
                if (!round.cast.contains(id)) return null;
                round.completed.add(id);
            }
        }
        return round;
    }
}
