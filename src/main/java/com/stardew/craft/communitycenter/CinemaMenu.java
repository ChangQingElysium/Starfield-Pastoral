package com.stardew.craft.communitycenter;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.shop.ShopItemEntry;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CinemaMenu {
    // A missing item-model predicate evaluates to zero. Keep the unmarked popcorn carton distinct.
    public static final int COTTON_CANDY_MODEL = 24;

    private static final String PREFIX = "stardewcraft:cinema_concession/";
    private static final ResourceLocation FILE = new ResourceLocation("stardewcraft", "cinema/concessions.json");
    record Food(int slot, String name, int price, boolean drink, List<String> loves, List<String> dislikes) {
        static final Codec<Food> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 23).fieldOf("slot").forGetter(Food::slot),
                Codec.STRING.fieldOf("name").forGetter(Food::name),
                Codec.intRange(0, Integer.MAX_VALUE - 1).fieldOf("price").forGetter(Food::price),
                Codec.BOOL.fieldOf("drink").forGetter(Food::drink),
                Codec.STRING.listOf().fieldOf("loves").forGetter(Food::loves),
                Codec.STRING.listOf().fieldOf("dislikes").forGetter(Food::dislikes)).apply(i, Food::new));

        int taste(String guest) { return loves.contains(guest) ? 2 : dislikes.contains(guest) ? 0 : 1; }

        ShopItemEntry offer() {
            return ShopItemEntry.fromNetwork(itemId(slot), name, translationKey(slot, "description"),
                    price, 1, "", 0, 1);
        }
    }

    private final Map<String, Food> foods = new LinkedHashMap<>();

    private CinemaMenu(List<Food> rows) {
        for (var food : rows) {
            if (foods.put(itemId(food.slot), food) != null) throw new IllegalArgumentException("Duplicate cinema food " + food.slot);
        }
    }

    static CinemaMenu load(MinecraftServer server) {
        try (var reader = server.getResourceManager().getResourceOrThrow(FILE).openAsReader()) {
            return new CinemaMenu(com.stardew.craft.port.PortDataResults.getOrThrow(Food.CODEC.listOf().parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))));
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Could not load cinema counter {}", FILE, e);
            return new CinemaMenu(List.of());
        }
    }

    static String itemId(int slot) {
        return switch (slot) {
            case 4 -> "stardewcraft:cinema_pizza";
            case 8 -> "stardewcraft:cinema_popcorn";
            default -> PREFIX + slot;
        };
    }

    public static int slot(String id) {
        if (id.equals("stardewcraft:cinema_pizza")) return 4;
        if (id.equals("stardewcraft:cinema_popcorn")) return 8;
        if (id.startsWith(PREFIX)) {
            try {
                int slot = Integer.parseInt(id.substring(PREFIX.length()));
                if (slot >= 0 && slot < 24 && itemId(slot).equals(id)) return slot;
            } catch (NumberFormatException ignored) {}
        }
        return -1;
    }

    private static String translationKey(int slot, String field) {
        return "stardewcraft.cinema.food." + slot + "." + field;
    }

    public static Component name(String id, String fallback) {
        int slot = slot(id);
        if (slot == 4 || slot == 8) {
            // These two item names also exist in installations using the bundled counter.
            return Component.translatable("item." + id.replace(':', '.'));
        }
        return Component.translatableWithFallback(translationKey(slot, "name"), fallback);
    }

    Food food(String id) { return foods.get(id); }

    List<ShopItemEntry> offers(long seed, int day, String guest, boolean joja) {
        var roll = StardewDeterministicRandom.createFromDoubles(day, seed / 2L, 0, 0, 0);
        var pool = new ArrayList<>(foods.values());
        shuffle(pool, roll);
        var selected = new ArrayList<Food>();
        for (int taste : new int[]{2, 1, 1, 0}) {
            for (var iterator = pool.iterator(); iterator.hasNext();) {
                Food food = iterator.next();
                if (food.taste(guest) == taste && (taste != 2 || food.slot != 22 || roll.nextDouble() < .33)) {
                    selected.add(food);
                    iterator.remove();
                    break;
                }
            }
        }
        while (selected.size() < 5 && !pool.isEmpty()) selected.add(com.stardew.craft.port.PortJava.removeFirst(pool));
        if (joja) pool.stream().filter(f -> f.slot == 21).findFirst().ifPresent(selected::add);
        shuffle(selected, roll);
        return selected.stream().map(Food::offer).toList();
    }

    private static void shuffle(List<Food> rows, StardewDeterministicRandom roll) {
        for (int count = rows.size(); count > 1; count--) Collections.swap(rows, count - 1, roll.nextInt(count));
    }
}
