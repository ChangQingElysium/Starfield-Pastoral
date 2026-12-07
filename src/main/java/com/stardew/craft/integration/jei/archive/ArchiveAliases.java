package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.item.artisan.PreservesItem;
import com.stardew.craft.item.catalog.StardewItemCatalog;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JEI search aliases: our Chinese and English names work in either language, and a flavoured product is found by its
 * source ("葡萄" / "grape" finds the grape wine). Names come from our own lang files.
 */
public final class ArchiveAliases {
    private static final List<String> LANGUAGES = List.of("en_us", "zh_cn");

    private ArchiveAliases() {
    }

    public static void register(IIngredientAliasRegistration registration) {
        String current = Minecraft.getInstance().getLanguageManager().getSelected();
        List<Map<String, String>> others = new java.util.ArrayList<>();
        List<Map<String, String>> all = new java.util.ArrayList<>();
        for (String language : LANGUAGES) {
            Map<String, String> names = lang(language);
            all.add(names);
            if (!language.equals(current)) others.add(names);
        }
        int count = 0;
        // Every item of ours, under its name in the other languages.
        for (Item item : BuiltInRegistries.ITEM) {
            if (!StardewCraft.MODID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())) continue;
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty() || stack.is(ModTags.Items.HIDDEN)) continue;
            Set<String> aliases = names(others, item.getDescriptionId());
            if (!aliases.isEmpty()) {
                registration.addAliases(VanillaTypes.ITEM_STACK, stack, aliases);
                count += aliases.size();
            }
        }
        // Flavoured products: the source's name in every language, plus the product's name in the others.
        for (ItemStack variant : StardewItemCatalog.jeiExtraIngredientStacks()) {
            ResourceLocation source;
            try {
                source = variant.getItem() instanceof com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem
                        ? com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem.getSourceItemId(variant)
                        : PreservesItem.getSourceItemId(variant);
            } catch (RuntimeException e) {
                continue;
            }
            if (source == null || !BuiltInRegistries.ITEM.containsKey(source)) continue;
            Set<String> aliases = names(all, BuiltInRegistries.ITEM.get(source).getDescriptionId());
            aliases.addAll(names(others, variant.getItem().getDescriptionId()));
            if (!aliases.isEmpty()) {
                registration.addAliases(VanillaTypes.ITEM_STACK, variant, aliases);
                count += aliases.size();
            }
        }
        // Villagers and monsters: other-language name, plus the kind word ("村民" / "villager") so it lists them all.
        Set<String> villagerWord = names(all, "jei.stardewcraft.archive.villager");
        Set<String> monsterWord = names(all, "jei.stardewcraft.archive.monster");
        for (ArchiveBeings.Villager villager : ArchiveBeings.villagers()) {
            Set<String> aliases = names(others, "entity.stardewcraft.npc." + villager.id());
            aliases.addAll(villagerWord);
            if (!aliases.isEmpty()) registration.addAliases(ArchiveBeings.VILLAGER, villager, aliases);
        }
        for (ArchiveBeings.Monster monster : ArchiveBeings.monsterList()) {
            Set<String> aliases = names(others, "entity.stardewcraft." + monster.id());
            aliases.addAll(monsterWord);
            if (!aliases.isEmpty()) registration.addAliases(ArchiveBeings.MONSTER, monster, aliases);
        }
        StardewCraft.LOGGER.debug("Archive: {} search aliases", count);
    }

    private static Set<String> names(List<Map<String, String>> languages, String key) {
        Set<String> out = new LinkedHashSet<>();
        for (Map<String, String> names : languages) {
            String name = names.get(key);
            if (name != null && !name.isBlank() && !name.contains("%")) out.add(name);
        }
        return out;
    }

    /** Our own lang file for a language (the resource pack copy, so packs can retranslate). */
    private static Map<String, String> lang(String language) {
        Map<String, String> out = new HashMap<>();
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "lang/" + language + ".json");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return out;
        try (var reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            for (var entry : json.entrySet()) {
                if (entry.getValue().isJsonPrimitive()) out.put(entry.getKey(), entry.getValue().getAsString());
            }
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("Archive: cannot read {}", file, e);
        }
        return out;
    }
}
