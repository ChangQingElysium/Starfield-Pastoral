package com.stardew.craft.integration.jei.archive;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * One fixed-height archive page about one item. Several pages per item flow as JEI "recipes".
 * {@code data} carries the family's source record (fish rules, cooking recipe, machine rules...), {@code part} numbers
 * continuation pages of long lists.
 */
public record ArchivePage(ItemStack subject, Kind kind, Block crop, Object data, int part, int parts) {
    public enum Kind { OVERVIEW, GIFTS, GROWING, FISH, COOKING, MACHINE, MINERAL, WEAPON, FURNITURE, VILLAGER, MONSTER, MAKING, USES, GEODE, POND, SHOP, LOCATION }

    public ArchivePage {
        subject = subject.copyWithCount(1);
    }

    public ArchivePage(ItemStack subject, Kind kind, Block crop) {
        this(subject, kind, crop, null, 0, 1);
    }

    public ResourceLocation id() {
        if (data instanceof ArchiveBeings.Villager v) return ResourceLocation.fromNamespaceAndPath("stardewcraft", "archive/villager/" + v.id());
        if (data instanceof ShopPages.Shop s) return ResourceLocation.fromNamespaceAndPath("stardewcraft",
                "archive/shop/" + s.shopId().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_"));
        if (data instanceof LocationPages.Place p) return ResourceLocation.fromNamespaceAndPath("stardewcraft", "archive/location/" + p.key());
        if (data instanceof ArchiveBeings.Monster m) return ResourceLocation.fromNamespaceAndPath("stardewcraft", "archive/monster/" + m.id());
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(subject.getItem());
        return ResourceLocation.fromNamespaceAndPath(item.getNamespace(),
                "archive/" + item.getPath() + "/" + kind.name().toLowerCase(java.util.Locale.ROOT) + (part > 0 ? "_" + part : ""));
    }

    public String signature() {
        // Pages whose contents arrive with server data change signature with them, so a refresh replaces them.
        if (data instanceof ShopPages.Shop s) {
            return id() + "#" + s.offers().stream().map(com.stardew.craft.integration.jei.ShopInfoCategory.DisplayEntry::contentSignature)
                    .toList().hashCode();
        }
        if (data instanceof GeodePages.Contents || data instanceof PondPages.Pond) return id() + "#" + data;
        return id().toString();
    }
}
