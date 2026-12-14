package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.item.trinket.StardewTrinketItem;
import com.stardew.craft.gingerisland.BirdieTrades;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.item.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Gift rules with no session or world state: what may be given, how an NPC rates an item, and the friendship delta.
 * Moved verbatim out of {@link NpcInteractionService} (docs/refactor-roadmap-2026-12.md, step 2a).
 */
final class NpcGiftRules {
    private NpcGiftRules() {
    }

    static final String STARDROP_TEA_ID = "stardewcraft:stardrop_tea";
    static final String GOLDEN_PUMPKIN_ID = "stardewcraft:golden_pumpkin";
    static final String MAGIC_ROCK_CANDY_ID = "stardewcraft:magic_rock_candy";
    static final String VANILLA_OBJECTS_RESOURCE = "data/stardewcraft/npc/vanilla/data/objects.json";
    static final Set<String> NON_GIFTABLE_TYPE_KEYS = Set.of(
        "stardewcraft.type.tool",
        "stardewcraft.type.weapon",
        "stardewcraft.type.weapon.sword",
        "stardewcraft.type.weapon.dagger",
        "stardewcraft.type.weapon.club",
        "stardewcraft.type.weapon.slingshot",
        "stardewcraft.type.ring",
        "stardewcraft.type.boots",
        "stardewcraft.type.furniture",
        "stardewcraft.type.special_furniture",
        "stardewcraft.type.furniture_painting",
        "stardewcraft.type.utility",
        "stardewcraft.type.scarecrow",
        "stardewcraft.type.special"
    );
    static volatile Map<String, Boolean> vanillaObjectGiftabilityByName;

    enum GiftTaste {
        LOVED,
        LIKED,
        NEUTRAL,
        DISLIKED,
        HATED
    }

    record GiftTasteResult(
        GiftTaste taste,
        String source
    ) {
    }

    static boolean isStardropTea(ItemStack held) {
        return STARDROP_TEA_ID.equals(normalizeItemId(held));
    }

    static boolean isAlwaysGiftableSpecial(ItemStack held) {
        String id = normalizeItemId(held);
        return STARDROP_TEA_ID.equals(id)
            || GOLDEN_PUMPKIN_ID.equals(id)
            || MAGIC_ROCK_CANDY_ID.equals(id);
    }

    public static boolean canBeGivenAsGift(ItemStack held) {
        if (BirdieTrades.isQuestItem(held)) return false;
        if (held.isEmpty()) {
            return false;
        }
        if (held.is(ModItems.MERMAIDS_PENDANT.get()) || held.is(ModItems.VOID_GHOST_PENDANT.get()) || isAlwaysGiftableSpecial(held)) {
            return true;
        }
        if (held.is(ModTags.Items.TOOLS)) {
            return false;
        }

        String typeKey = StardewItemDataApi.getTypeKey(held);
        if (!typeKey.isBlank()) {
            String normalizedTypeKey = typeKey.trim().toLowerCase(Locale.ROOT);
            if (normalizedTypeKey.startsWith("stardewcraft.tool.")
                    || NON_GIFTABLE_TYPE_KEYS.contains(normalizedTypeKey)) {
                return false;
            }
        } else {
            return false;
        }

        Boolean vanillaGiftability = findVanillaObjectGiftability(held);
        return vanillaGiftability == null || vanillaGiftability;
    }

    static Boolean findVanillaObjectGiftability(ItemStack held) {
        Map<String, Boolean> giftabilityByName = vanillaObjectGiftabilityByName;
        if (giftabilityByName == null) {
            giftabilityByName = loadVanillaObjectGiftabilityByName();
            vanillaObjectGiftabilityByName = giftabilityByName;
        }
        if (giftabilityByName.isEmpty()) {
            return null;
        }

        ResourceLocation itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem());
        String path = itemId.getPath();
        Boolean found = giftabilityByName.get(normalizeVanillaObjectName(path));
        if (found != null) {
            return found;
        }
        if (path.endsWith("_item")) {
            found = giftabilityByName.get(normalizeVanillaObjectName(path.substring(0, path.length() - "_item".length())));
        }
        return found;
    }

    static Map<String, Boolean> loadVanillaObjectGiftabilityByName() {
        try (InputStream stream = NpcGiftRules.class.getClassLoader().getResourceAsStream(VANILLA_OBJECTS_RESOURCE)) {
            if (stream == null) {
                return Collections.emptyMap();
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                Map<String, Boolean> out = new HashMap<>();
                for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                    if (!entry.getValue().isJsonObject()) {
                        continue;
                    }
                    JsonObject objectData = entry.getValue().getAsJsonObject();
                    boolean canBeGift = !objectData.has("CanBeGivenAsGift")
                            || objectData.get("CanBeGivenAsGift").getAsBoolean();
                    String normalizedKey = normalizeVanillaObjectName(entry.getKey());
                    if (!normalizedKey.isBlank()) {
                        out.put(normalizedKey, canBeGift);
                    }
                    if (objectData.has("Name") && objectData.get("Name").isJsonPrimitive()) {
                        String normalizedName = normalizeVanillaObjectName(objectData.get("Name").getAsString());
                        if (!normalizedName.isBlank()) {
                            out.merge(normalizedName, canBeGift, (oldValue, newValue) -> oldValue && newValue);
                        }
                    }
                }
                return Collections.unmodifiableMap(out);
            }
        } catch (Exception exception) {
            return Collections.emptyMap();
        }
    }

    static String normalizeVanillaObjectName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        StringBuilder normalized = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = Character.toLowerCase(raw.charAt(i));
            if (Character.isLetterOrDigit(c)) {
                normalized.append(c);
            }
        }
        return normalized.toString();
    }

    static boolean weeklyGiftLimitBlocks(int giftsThisWeek, boolean birthday) {
        // NPC.tryToReceiveActiveObject: birthdays bypass GiftsThisWeek < 2,
        // while the separate GiftsToday check still applies.
        return giftsThisWeek >= 2 && !birthday;
    }

    /** Read-only gift taste for display layers: 0 loved, 1 liked, 2 neutral, 3 disliked, 4 hated. */
    public static int giftTasteOrdinalForDisplay(ItemStack held, String npcId) {
        return getGiftTasteForThisItem(held, npcId).taste().ordinal();
    }

    static GiftTasteResult getGiftTasteForThisItem(ItemStack held, String npcId) {
        String key = normalizeItemId(held);
        if (STARDROP_TEA_ID.equals(key)) {
            return new GiftTasteResult(GiftTaste.LOVED, "stardrop_tea_special");
        }


        // 1. NPC-specific item match (highest priority)
        JsonObject npcTastes = NpcDataRegistry.tastes().get(npcId);
        GiftTaste npcResult = findTasteInTable(npcTastes, key);
        if (npcResult != null) {
            return new GiftTasteResult(npcResult, "npc");
        }

        // 2. NPC-specific category match
        String itemCategory = resolveItemCategory(held);
        if (itemCategory != null) {
            GiftTaste npcCatResult = findTasteByCategory(npcTastes, itemCategory);
            if (npcCatResult != null) {
                return new GiftTasteResult(npcCatResult, "npc-category");
            }
        }

        if (npcTastes != null && npcTastes.has("use_vanilla_tastes") && npcTastes.get("use_vanilla_tastes").getAsBoolean()) {
            var original = VanillaGiftTasteResolver.resolve(held, npcId);
            if (original != null) return new GiftTasteResult(fromVanillaTaste(original.taste()), original.source());
        }

        // 3. Universal item match
        JsonObject universalTastes = NpcDataRegistry.tastes().get("universal");
        GiftTaste universalResult = findTasteInTable(universalTastes, key);
        if (universalResult != null) {
            return new GiftTasteResult(universalResult, "universal");
        }

        // 4. Universal category match
        if (itemCategory != null) {
            GiftTaste univCatResult = findTasteByCategory(universalTastes, itemCategory);
            if (univCatResult != null) {
                return new GiftTasteResult(univCatResult, "universal-category");
            }
        }

        VanillaGiftTasteResolver.Result vanillaResult = VanillaGiftTasteResolver.resolve(held, npcId);
        if (vanillaResult != null) {
            return new GiftTasteResult(fromVanillaTaste(vanillaResult.taste()), vanillaResult.source());
        }

        return new GiftTasteResult(GiftTaste.NEUTRAL, "fallback-neutral");
    }

    static GiftTaste fromVanillaTaste(VanillaGiftTasteResolver.Taste taste) {
        return switch (taste) {
            case LOVED -> GiftTaste.LOVED;
            case LIKED -> GiftTaste.LIKED;
            case NEUTRAL -> GiftTaste.NEUTRAL;
            case DISLIKED -> GiftTaste.DISLIKED;
            case HATED -> GiftTaste.HATED;
        };
    }

    static GiftTaste findTasteInTable(JsonObject tastes, String key) {
        if (containsTaste(tastes, "loved", key)) {
            return GiftTaste.LOVED;
        }
        if (containsTaste(tastes, "liked", key)) {
            return GiftTaste.LIKED;
        }
        if (containsTaste(tastes, "neutral", key)) {
            return GiftTaste.NEUTRAL;
        }
        if (containsTaste(tastes, "disliked", key)) {
            return GiftTaste.DISLIKED;
        }
        if (containsTaste(tastes, "hated", key)) {
            return GiftTaste.HATED;
        }
        return null;
    }

    static boolean containsTaste(JsonObject tastes, String category, String itemId) {
        if (tastes == null || !tastes.has(category) || !tastes.get(category).isJsonArray()) {
            return false;
        }
        JsonArray arr = tastes.getAsJsonArray(category);
        for (JsonElement el : arr) {
            if (el.isJsonPrimitive() && itemId.equals(el.getAsString().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check taste table for category-based entries.
     * Checks "loved_categories", "liked_categories", etc. arrays against the item's category tag.
     */
    static GiftTaste findTasteByCategory(JsonObject tastes, String category) {
        if (tastes == null || category == null) {
            return null;
        }
        if (containsTaste(tastes, "loved_categories", category)) return GiftTaste.LOVED;
        if (containsTaste(tastes, "hated_categories", category)) return GiftTaste.HATED;
        if (containsTaste(tastes, "liked_categories", category)) return GiftTaste.LIKED;
        if (containsTaste(tastes, "disliked_categories", category)) return GiftTaste.DISLIKED;
        if (containsTaste(tastes, "neutral_categories", category)) return GiftTaste.NEUTRAL;
        return null;
    }

    /**
     * Resolve item category from NBT custom data tag "StardewCategory".
     * Returns a lowercase category string (e.g. "fish", "gem", "cooking", "archaeology")
     * or null if no category is set.
     */
    static String resolveItemCategory(ItemStack held) {
        if (held.isEmpty()) return null;
        com.stardew.craft.port.net.minecraft.world.item.component.CustomData customData =
            PortItemData.getOrDefault(held, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                              com.stardew.craft.port.net.minecraft.world.item.component.CustomData.EMPTY);
        net.minecraft.nbt.CompoundTag tag = customData.copyTag();
        if (tag.contains("StardewCategory")) {
            String cat = tag.getString("StardewCategory");
            return (cat != null && !cat.isBlank()) ? cat.toLowerCase(Locale.ROOT) : null;
        }
        return null;
    }

    static int giftFriendshipDelta(ItemStack gift, GiftTaste taste, float occasionMultiplier) {
        if (isStardropTea(gift)) {
            return Math.min(750, (int) (250 * occasionMultiplier));
        }
        return switch (taste) {
            case LOVED -> (int) (80 * occasionMultiplier * qualityMultiplier(gift));
            case LIKED -> (int) (45 * occasionMultiplier * qualityMultiplier(gift));
            case NEUTRAL -> (int) (20 * occasionMultiplier);
            case DISLIKED -> (int) (-20 * occasionMultiplier);
            case HATED -> (int) (-40 * occasionMultiplier);
        };
    }

    static float qualityMultiplier(ItemStack held) {
        if (held.isEmpty()) return 1f;
        com.stardew.craft.port.net.minecraft.world.item.component.CustomData customData =
            PortItemData.getOrDefault(held, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                              com.stardew.craft.port.net.minecraft.world.item.component.CustomData.EMPTY);
        net.minecraft.nbt.CompoundTag tag = customData.copyTag();
        if (tag.contains(QualityHelper.QUALITY_NBT_KEY)) {
            return switch (tag.getInt(QualityHelper.QUALITY_NBT_KEY)) {
                case QualityHelper.SILVER -> 1.1F;
                case QualityHelper.GOLD -> 1.25F;
                case QualityHelper.IRIDIUM -> 1.5F;
                default -> 1F;
            };
        }
        // Older stacks may carry Stardew's raw quality number (iridium = 4).
        return switch (tag.getInt("StardewQuality")) {
            case 1 -> 1.1F;
            case 2 -> 1.25F;
            case 4 -> 1.5F;
            default -> 1F;
        };
    }

    static String normalizeItemId(ItemStack held) {
        ResourceLocation itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem());
        return itemId == null ? "minecraft:air" : itemId.toString().toLowerCase(Locale.ROOT);
    }

    static String qualifiedGiftId(ItemStack held) {
        var trinket = StardewTrinketItem.getType(held);
        if (trinket != null) return "(TR)" + trinket.sdvId();
        return "(O)" + VanillaGiftTasteResolver.objectToken(held);
    }
}
