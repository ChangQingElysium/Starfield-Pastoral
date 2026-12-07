package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.client.ClientArchiveCatalog;
import com.stardew.craft.core.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds the archive pages: every StardewCraft item gets an overview; families add their own pages. */
public final class ArchivePages {
    private static volatile Map<Item, StardewCropBlock> cropsByItem;

    private ArchivePages() {
    }

    /** Pages that need no server data. Gift pages arrive with the archive catalog, see {@link #giftPages()}. */
    public static List<ArchivePage> basePages() {
        FamilyPages.prepare();
        CollectionPages.prepare();
        UsagePages.prepare();
        List<ArchivePage> pages = new ArrayList<>();
        for (ArchivePage overview : overviewPages()) {
            ItemStack stack = overview.subject();
            Item item = stack.getItem();
            pages.add(overview);
            StardewCropBlock crop = cropFor(item);
            if (crop != null) {
                pages.add(new ArchivePage(stack, ArchivePage.Kind.GROWING, crop));
            }
            FamilyPages.addFamilyPages(stack, pages);
            CollectionPages.addPages(stack, pages);
            UsagePages.addPages(stack, pages);
        }
        GeodePages.addAll(pages);
        PondPages.addAll(pages);
        ShopPages.addAll(pages);
        for (ArchiveBeings.Villager villager : ArchiveBeings.villagers()) {
            pages.add(new ArchivePage(ItemStack.EMPTY, ArchivePage.Kind.VILLAGER, null, villager, 0, 1));
        }
        for (ArchiveBeings.Monster monster : ArchiveBeings.monsterList()) {
            pages.add(new ArchivePage(ItemStack.EMPTY, ArchivePage.Kind.MONSTER, null, monster, 0, 1));
        }
        return pages;
    }

    /** Shared overview index. Building the additional JEI categories requires a client. */
    public static List<ArchivePage> overviewPages() {
        List<ArchivePage> pages = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!StardewCraft.MODID.equals(id.getNamespace())) continue;
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty() || stack.is(ModTags.Items.HIDDEN)) continue;
            pages.add(new ArchivePage(stack, ArchivePage.Kind.OVERVIEW, null));
        }
        return pages;
    }

    public static List<ArchivePage> giftPages() {
        ClientArchiveCatalog.Snapshot catalog = ClientArchiveCatalog.snapshot();
        if (!catalog.synced()) return List.of();
        List<ArchivePage> pages = new ArrayList<>();
        for (ResourceLocation id : catalog.tastesByItem().keySet().stream().sorted().toList()) {
            Item item = BuiltInRegistries.ITEM.get(id);
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty() || stack.is(ModTags.Items.HIDDEN)) continue;
            pages.add(new ArchivePage(stack, ArchivePage.Kind.GIFTS, null));
        }
        return pages;
    }

    /** The crop this item plants or is harvested from. */
    public static StardewCropBlock cropFor(Item item) {
        Map<Item, StardewCropBlock> map = cropsByItem;
        if (map == null) {
            map = new HashMap<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (!(block instanceof StardewCropBlock crop)) continue;
                try {
                    Item seed = crop.getSeedItemForDisplay();
                    Item harvest = crop.getCropItemForDisplay();
                    if (seed != null) map.putIfAbsent(seed, crop);
                    if (harvest != null) map.putIfAbsent(harvest, crop);
                } catch (RuntimeException e) {
                    StardewCraft.LOGGER.debug("Archive: crop {} has no display items", BuiltInRegistries.BLOCK.getKey(block), e);
                }
            }
            cropsByItem = map;
        }
        return map.get(item);
    }
}
