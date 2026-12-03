package com.stardew.craft.specialorder;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreserveType;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.npc.runtime.VanillaGiftTasteResolver;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class SpecialOrderContextTagService {
    private SpecialOrderContextTagService() {
    }

    public static boolean matches(ItemStack stack, String acceptedTags, SpecialOrderInstance order) {
        if (stack.isEmpty()) {
            return false;
        }
        String resolved = SpecialOrderText.resolveRaw(acceptedTags, order);
        if (resolved == null || resolved.isBlank()) {
            return false;
        }
        Set<String> tags = tagsFor(stack);
        if (resolved.contains("color_")) {
            VanillaGiftTasteResolver.contextTags(colorSource(stack)).stream()
                    .filter(tag -> tag.startsWith("color_")).forEach(tags::add);
        }
        for (String andPart : resolved.split(",")) {
            String part = andPart.trim();
            if (part.isEmpty()) {
                continue;
            }
            boolean negated = part.startsWith("!");
            if (negated) {
                part = part.substring(1).trim();
            }
            boolean any = false;
            for (String option : part.split("/")) {
                String tag = option.trim().toLowerCase(Locale.ROOT);
                if (!tag.isBlank() && tags.contains(tag)) {
                    any = true;
                    break;
                }
            }
            if (negated == any) {
                return false;
            }
        }
        return true;
    }

    public static boolean hasWorldTag(String tag, int season, Set<String> mailFlags) {
        if (tag == null || tag.isBlank()) {
            return true;
        }
        boolean negated = tag.startsWith("!");
        String normalized = (negated ? tag.substring(1) : tag).trim();
        boolean result = switch (normalized) {
            case "island" -> mailFlags.contains("island");
            case "season_spring" -> season == 0;
            case "season_summer" -> season == 1;
            case "season_fall" -> season == 2;
            case "season_winter" -> season == 3;
            // event_<id>: the player has seen that event; the manager injects "event_<id>" entries into mailFlags.
            default -> normalized.startsWith("mail_") && mailFlags.contains(normalized.substring("mail_".length()))
                    || normalized.startsWith("event_") && mailFlags.contains(normalized);
        };
        return negated != result;
    }

    public static String itemId(ItemStack stack) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    public static Set<String> tagsFor(ItemStack stack) {
        Set<String> tags = new HashSet<>();
        if (stack.isEmpty()) {
            return tags;
        }
        Item item = stack.getItem();
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        if (key == null) {
            return tags;
        }
        String namespace = key.getNamespace();
        String path = key.getPath();
        tags.add("item_" + path);
        tags.add(namespace + ":" + path);
        if (QiChallengeCooking.isFresh(stack)) tags.add("quality_qi");
        if (StardewCraft.MODID.equals(namespace)) {
            tags.add(path);
        }
        tags.add(switch (QualityHelper.getQuality(stack)) {
            case QualityHelper.SILVER -> "quality_silver";
            case QualityHelper.GOLD -> "quality_gold";
            case QualityHelper.IRIDIUM -> "quality_iridium";
            default -> "quality_none";
        });
        String type = StardewItemDataApi.getTypeKey(stack);
        if (!type.isBlank()) {
            tags.add(type);
            if (type.contains("fish")) tags.add("fish_item");
        }
        if (item instanceof FlavoredArtisanDrinkItem drink) {
            tags.add("drink_item");
            tags.add(drink.getFlavorType() == PreserveType.WINE ? "wine_item" : "juice_item");
            if (drink.getFlavorType() == PreserveType.WINE) {
                tags.add("alcohol_item");
            }
            ResourceLocation sourceId = FlavoredArtisanDrinkItem.getSourceItemId(stack);
            if (sourceId != null && BuiltInRegistries.ITEM.containsKey(sourceId)) {
                VanillaObjectCatalog.Entry source = VanillaObjectCatalog.resolve(
                        new ItemStack(BuiltInRegistries.ITEM.get(sourceId)));
                if (source != null) {
                    tags.add("preserve_sheet_index_" + source.key().trim()
                            .toLowerCase(Locale.ROOT).replace(' ', '_').replace("'", ""));
                }
            }
        }
        for (String tag : VanillaGiftTasteResolver.contextTags(stack)) {
            if (tag.equals("fish_river") || tag.equals("fish_lake") || tag.equals("fish_ocean")
                    || tag.equals("category_vegetable") || tag.equals("forage_item")) {
                tags.add(tag);
            }
        }
        addAliases(path, tags);
        return tags;
    }

    public static ItemStack colorSource(ItemStack stack) {
        ResourceLocation source = switch (stack.getItem()) {
            case PreservesItem ignored -> PreservesItem.getSourceItemId(stack);
            case FlavoredArtisanDrinkItem ignored -> FlavoredArtisanDrinkItem.getSourceItemId(stack);
            default -> null;
        };
        return source != null && BuiltInRegistries.ITEM.containsKey(source)
                ? new ItemStack(BuiltInRegistries.ITEM.get(source)) : stack;
    }

    private static void addAliases(String path, Set<String> tags) {
        switch (path) {
            case "bug_meat" -> tags.add("item_bug_meat");
            case "wood_hard", "hardwood" -> tags.add("item_hardwood");
            case "wood_normal", "wood" -> tags.add("item_wood_normal");
            case "stone" -> tags.add("item_stone");
            case "leek" -> tags.add("item_leek");
            case "ectoplasm" -> tags.add("item_ectoplasm");
            case "prismatic_jelly" -> tags.add("item_prismatic_jelly");
            case "ruby" -> tags.add("item_ruby");
            case "topaz" -> tags.add("item_topaz");
            case "emerald" -> tags.add("item_emerald");
            case "jade" -> tags.add("item_jade");
            case "amethyst" -> tags.add("item_amethyst");
            case "egg_white", "egg_brown", "large_egg_white", "large_egg_brown", "duck_egg", "void_egg", "golden_egg", "ostrich_egg" -> tags.add("egg_item");
            case "trash", "driftwood", "broken_glasses", "broken_cd", "soggy_newspaper", "joja_cola" -> tags.add("trash_item");
            case "bone_fragment", "prehistoric_scapula", "prehistoric_tibia", "prehistoric_skull", "skeletal_hand", "skeletal_tail", "nautilus_fossil", "amphibian_fossil", "palm_fossil", "trilobite", "dinosaur_egg", "bone_flute" -> tags.add("bone_item");
            default -> {
            }
        }
    }
}
