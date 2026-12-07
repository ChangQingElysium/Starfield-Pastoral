package com.stardew.craft.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.integration.jei.archive.ArchivePage;
import com.stardew.craft.integration.jei.archive.ArchivePages;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Archive coverage: every item has an archive page, every crop has seasons, tastes match the gift resolver. */
@GameTestHolder("stardewcraft_archive")
@PrefixGameTestTemplate(false)
public final class ArchiveCatalogGameTests {
    private static final String NS = "stardewcraft_archive";

    @GameTest(templateNamespace = NS, template = "empty")
    public static void everyItemHasAnArchivePage(GameTestHelper helper) {
        Set<Item> covered = new HashSet<>();
        for (ArchivePage page : ArchivePages.overviewPages()) {
            if (page.kind() == ArchivePage.Kind.OVERVIEW) covered.add(page.subject().getItem());
        }
        List<ResourceLocation> missing = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!StardewCraft.MODID.equals(id.getNamespace())) continue;
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty() || stack.is(ModTags.Items.HIDDEN)) continue;
            if (!covered.contains(item)) missing.add(id);
        }
        helper.assertTrue(missing.isEmpty(), "Items without an archive page: " + missing.stream().limit(20).toList());
        helper.succeed();
    }

    @GameTest(templateNamespace = NS, template = "empty")
    public static void cropSeasonsAndTastesComeFromServerRules(GameTestHelper helper) {
        ArchiveCatalogSyncPayload catalog = ArchiveCatalogSyncPayload.current(helper.getLevel());
        List<ResourceLocation> seasonless = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof StardewCropBlock)) continue;
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            Integer mask = catalog.cropSeasonMasks().get(id);
            if (mask == null || mask == 0) seasonless.add(id);
        }
        helper.assertTrue(seasonless.isEmpty(), "Crops without a growing season: " + seasonless.stream().limit(20).toList());
        ResourceLocation pumpkinCrop = BuiltInRegistries.BLOCK.getKey(ArchivePages.cropFor(BuiltInRegistries.ITEM.get(id("pumpkin"))));
        helper.assertTrue(catalog.cropSeasonMasks().get(pumpkinCrop) == 1 << 2, "Pumpkin must grow in fall only");

        byte[] pumpkinTastes = catalog.tastes().get(id("pumpkin"));
        int abigail = catalog.npcs().indexOf("abigail");
        helper.assertTrue(pumpkinTastes != null && abigail >= 0 && pumpkinTastes[abigail] == 0, "Abigail must love pumpkin");
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
    }
}
