package com.stardew.craft.shop;

import com.google.gson.Gson;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** ItemQueryResolver.RANDOM_ITEMS orders the entire original data sheet before it filters rows. */
record TravelingCartStockPool(Sheet objects, Sheet furniture) {
    static final TravelingCartStockPool INSTANCE = load();
    record Row(String source, int ordinal, int price, String item, Integer purchaseStack) {}
    record Sheet(int total, List<Row> rows) {
        List<Row> draw(StardewDeterministicRandom random) {
            int[] order = new int[total];
            for (int i = 0; i < total; i++) order[i] = random.nextInt();
            return rows.stream().filter(row -> row.item() != null
                            && BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(row.item())))
                    .sorted(Comparator.comparingInt(row -> order[row.ordinal()])).toList();
        }
    }

    private static TravelingCartStockPool load() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(TravelingCartStockPool.class.getResourceAsStream(
                "/data/stardewcraft/night_market/traveling_merchant_boat/stock_pool.json")), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, TravelingCartStockPool.class);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Loading the traveling merchant's stock pool", e);
        }
    }
}
