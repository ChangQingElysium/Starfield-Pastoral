package com.stardew.craft.menu;

import com.google.gson.Gson;
import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.cosmetic.StardewCosmeticItem;
import com.stardew.craft.npc.runtime.VanillaGiftTasteResolver;
import com.stardew.craft.specialorder.SpecialOrderContextTagService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Data/TailoringRecipes order is significant. The first matching row owns the pair. */
final class TailoringRecipes {
    private TailoringRecipes() {}

    record Recipe(List<String> FirstItemTags, List<String> SecondItemTags, boolean SpendRightItem,
                  String CraftedItemId, String CraftedItemIdFeminine, List<String> CraftedItemIds) {
        List<String> outputs(boolean feminine) {
            if (feminine && CraftedItemIdFeminine != null) return List.of(CraftedItemIdFeminine);
            return CraftedItemIds == null ? List.of(CraftedItemId) : CraftedItemIds;
        }
    }

    private static final List<Recipe> RECIPES = load();

    private static List<Recipe> load() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(TailoringRecipes.class.getResourceAsStream(
                "/data/stardewcraft/tailoring/recipes.json")), StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(reader, Recipe[].class));
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot load tailoring recipes", e);
        }
    }

    static Item result(String sourceId) {
        return "(O)71".equals(sourceId) ? ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.get()
                : StardewCosmeticItem.byQualifiedId(sourceId);
    }

    static Recipe match(ItemStack left, ItemStack right) {
        if (left.isEmpty() || right.isEmpty()) return null;
        Set<String> feed = tags(left);
        Set<String> spool = tags(right);
        for (Recipe recipe : RECIPES) {
            if (feed.containsAll(recipe.FirstItemTags) && spool.containsAll(recipe.SecondItemTags)) return recipe;
        }
        return null;
    }

    static boolean feedItem(ItemStack stack) {
        Set<String> tags = tags(stack);
        return RECIPES.stream().anyMatch(recipe -> tags.containsAll(recipe.FirstItemTags));
    }

    static boolean spoolItem(ItemStack stack) {
        Set<String> tags = tags(stack);
        return RECIPES.stream().anyMatch(recipe -> tags.containsAll(recipe.SecondItemTags));
    }

    static Set<String> tags(ItemStack stack) {
        var object = VanillaObjectCatalog.resolve(stack);
        // Geode specimens share registry paths with building blocks like minecraft:granite.
        if (object != null && "Minerals".equals(object.type()) && stack.getItem() instanceof BlockItem
                && !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("stardewcraft")) {
            var specimen = VanillaObjectCatalog.stackFor(object);
            if (!specimen.isEmpty() && !(specimen.getItem() instanceof BlockItem)) return Set.of();
        }
        Set<String> tags = SpecialOrderContextTagService.tagsFor(stack);
        tags.addAll(VanillaGiftTasteResolver.contextTags(stack));
        if (object != null) {
            // Project crop items span several original categories. Recipe priority depends on the source row.
            tags.removeIf(tag -> tag.startsWith("category_"));
            String category = VanillaGiftTasteResolver.categoryContextTag(object.category());
            if (category != null) tags.add(category);
            tags.add("item_" + object.name().trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace("'", ""));
            tags.add("id_o_" + object.key().toLowerCase(Locale.ROOT));
        }
        return tags;
    }
}
