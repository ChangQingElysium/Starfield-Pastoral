package com.stardew.craft.aquarium;

import com.google.gson.JsonParser;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.item.cosmetic.StardewHatItem;
import com.stardew.craft.item.trinket.StardewTrinketItem;
import com.stardew.craft.item.trinket.TrinketType;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Original AquariumFish movement types, independent of fish-pond breeding rules. */
public final class AquariumRules {
    public static final int SMALL_SIZE = 4; // swimmer, bottom dweller, hat, decoration
    public static final int JUNGLE_SIZE = 25; // 3 swimmers, 4 bottom dwellers, 4 hats, 14 decorations
    public static int groundCapacity(Container contents) {
        return contents.getContainerSize() == JUNGLE_SIZE ? 4 : capacity(contents);
    }
    public static final int SIZE = 23;
    public static final int DELUXE_SIZE = 26;
    public static final int COMMUNITY_SIZE = 29;
    public static final int SANCTUARY_SIZE = 32;
    public static int capacity(Container contents) {
        return switch (contents.getContainerSize()) {
            case SMALL_SIZE -> 1;
            case SANCTUARY_SIZE -> 6;
            case COMMUNITY_SIZE -> 5;
            case DELUXE_SIZE -> 4;
            default -> 3;
        };
    }
    public enum Kind { SWIM, GROUND, HAT, DECORATION, INVALID }
    private static final Map<String, String> MOVEMENT = load();
    private static final Map<net.minecraft.world.item.Item, String> MOVEMENT_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<net.minecraft.world.item.Item, String> DECORATION_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final String[] DECORATIONS = {"152", "393", "390", "117", "166", "832", "109",
            "709", "392", "394", "167", "789", "330", "797"};
    private AquariumRules() {}

    private static Map<String, String> load() {
        try (var stream = AquariumRules.class.getResourceAsStream("/data/stardewcraft/aquarium/fish.json")) {
            if (stream == null) throw new IllegalStateException("Missing aquarium species");
            var result = new LinkedHashMap<String, String>();
            JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject()
                    .entrySet().forEach(e -> result.put(e.getKey(), e.getValue().getAsString().split("/", -1)[1]));
            return Map.copyOf(result);
        } catch (Exception e) { throw new IllegalStateException("Cannot load aquarium species", e); }
    }

    public static boolean frog(ItemStack stack) {
        return stack.getItem() instanceof StardewTrinketItem trinket && trinket.getTrinketType() == TrinketType.FROG_EGG;
    }
    public static String movement(ItemStack stack) {
        if (frog(stack)) return "frog";
        return MOVEMENT_CACHE.computeIfAbsent(stack.getItem(), item -> {
            for (var entry : MOVEMENT.entrySet()) if (FishPondQualifiedItemService.matches("(O)" + entry.getKey(), stack)) return entry.getValue();
            return "";
        });
    }
    public static String decoration(ItemStack stack) {
        return DECORATION_CACHE.computeIfAbsent(stack.getItem(), item -> {
            for (String id : DECORATIONS) if (FishPondQualifiedItemService.matches("(O)" + id, stack)) return id;
            return "";
        });
    }
    public static boolean hatWearer(ItemStack stack) { return FishPondQualifiedItemService.matches("(O)397", stack); }
    public static Kind kind(ItemStack stack) {
        if (stack.isEmpty()) return Kind.INVALID;
        if (stack.getItem() instanceof StardewHatItem) return Kind.HAT;
        if (!decoration(stack).isEmpty()) return Kind.DECORATION;
        return switch (movement(stack)) {
            case "" -> Kind.INVALID;
            case "crawl", "ground", "front_crawl", "static", "frog" -> Kind.GROUND;
            default -> Kind.SWIM;
        };
    }
    public static Kind slotKind(int slot) {
        return slot < 0 || slot >= SIZE ? Kind.INVALID : slot < 3 ? Kind.SWIM : slot < 6 ? Kind.GROUND
                : slot < 9 ? Kind.HAT : Kind.DECORATION;
    }
    public static boolean canPlace(Container contents, int slot, ItemStack stack) {
        Kind kind = kind(stack);
        int cap = capacity(contents);
        int ground = groundCapacity(contents);
        Kind expected = slot < 0 || slot >= contents.getContainerSize() ? Kind.INVALID
                : slot < cap ? Kind.SWIM : slot < cap + ground ? Kind.GROUND
                : slot < cap + 2 * ground ? Kind.HAT : Kind.DECORATION;
        if (kind == Kind.INVALID || kind != expected) return false;
        int hats = 0, wearers = 0;
        for (int i = 0; i < contents.getContainerSize(); i++) {
            ItemStack other = contents.getItem(i);
            if (hatWearer(other)) wearers++;
            if (i == slot) continue;
            if (other.getItem() instanceof StardewHatItem && !other.isEmpty()) hats++;
            if (kind == Kind.DECORATION && ItemStack.isSameItem(other, stack)) return false;
        }
        return kind != Kind.HAT || hats < wearers;
    }
}
