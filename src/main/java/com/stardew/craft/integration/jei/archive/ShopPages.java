package com.stardew.craft.integration.jei.archive;

import com.stardew.craft.client.gui.archive.ArchiveKit;
import com.stardew.craft.integration.jei.JeiPortraitCache;
import com.stardew.craft.integration.jei.ShopInfoCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.CW;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X0;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.X1;
import static com.stardew.craft.integration.jei.archive.ItemArchiveCategory.tr;

/**
 * "货单": one page per shop, headed by its shopkeeper, listing every offer with its price or trade and what limits it.
 * R on an item finds the shops that sell it, U on a shopkeeper or a trade good finds the shop.
 */
final class ShopPages {
    private static final ResourceLocation COIN = ArchiveKit.gui("common/gold_coin_1_6.png");
    private static final ResourceLocation NOTE = ArchiveKit.gui("junimo_note_icon.png");

    record Shop(String shopId, String owner, List<ShopInfoCategory.DisplayEntry> offers) {
        List<ItemStack> goods() {
            return offers.stream().map(ShopInfoCategory.DisplayEntry::item).filter(s -> !s.isEmpty()).toList();
        }

        List<ItemStack> trades() {
            return offers.stream().map(ShopInfoCategory.DisplayEntry::tradeItem).filter(s -> !s.isEmpty()).toList();
        }
    }

    private ShopPages() {
    }

    static void addAll(List<ArchivePage> pages) {
        Map<String, List<ShopInfoCategory.DisplayEntry>> byShop = new LinkedHashMap<>();
        Map<String, String> owners = new LinkedHashMap<>();
        for (ShopInfoCategory.DisplayEntry entry : ShopInfoCategory.currentEntries()) {
            if (entry.item().isEmpty() || entry.shopId().isEmpty()) continue;
            byShop.computeIfAbsent(entry.shopId(), k -> new ArrayList<>()).add(entry);
            owners.putIfAbsent(entry.shopId(), owner(entry.shopId(), entry.ownerNpcId()));
        }
        // Biggest first, so a shopkeeper's main shop leads and festival stalls follow.
        List<Map.Entry<String, List<ShopInfoCategory.DisplayEntry>>> shops = new ArrayList<>(byShop.entrySet());
        shops.sort((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()));
        shops.forEach(e -> addPage(pages, e.getKey(), owners.get(e.getKey()), e.getValue()));
    }

    private static void addPage(List<ArchivePage> pages, String id, String owner, List<ShopInfoCategory.DisplayEntry> offers) {
        pages.add(new ArchivePage(ItemStack.EMPTY, ArchivePage.Kind.SHOP, null, new Shop(id, owner, List.copyOf(offers)), 0, 1));
    }

    /** The villager id who runs the shop, or "" (traveling cart, machines, catalogues). */
    private static String owner(String shopId, String ownerNpcId) {
        String id = ownerNpcId == null || ownerNpcId.isBlank() ? JeiPortraitCache.shopIdToPortraitKey(shopId) : ownerNpcId;
        return id == null ? "" : id.toLowerCase(Locale.ROOT);
    }

    static boolean isShop(ArchivePage page) {
        return page.data() instanceof Shop;
    }

    static void draw(ArchiveKit kit, ArchivePage page) {
        if (!(page.data() instanceof Shop shop)) return;
        Component name = ShopInfoCategory.displayName(shop.shopId(), shop.owner());
        List<ArchiveKit.Chip> chips = new ArrayList<>();
        if (!shop.owner().isEmpty()) chips.add(new ArchiveKit.Chip(Component.literal(ArchiveBeings.villagerName(shop.owner()).getString())));
        chips.add(new ArchiveKit.Chip(tr("tab.shop")));
        int y = BeingPages.plaqueHeader(kit, name, chips, () -> {
            if (!shop.owner().isEmpty()) ArchiveBeings.drawFace(kit.g, shop.owner(), X0 + 5, 12);
            else kit.item(shop.goods().get(0), X0 + 5, 12, 1f);
        });

        y = kit.open(X0, y, CW, NOTE, 15, 14, tr("shop_goods"), tr("kinds", shop.offers().size()));
        y -= 4;
        // Price column as wide as the widest price, so names line up.
        int pw = 0;
        for (var offer : shop.offers()) pw = Math.max(pw, priceWidth(kit, offer));
        for (int i = 0; i < shop.offers().size(); i++) {
            var offer = shop.offers().get(i);
            Component limits = ShopInfoCategory.restrictions(offer);
            int tx = X0 + 26, tw = X1 - 4 - pw - 6 - tx;
            Component label = Component.literal(offer.item().getHoverName().getString()
                    + (offer.recipe() ? Component.translatable("stardewcraft.jei.shop.recipe_tag").getString() : ""));
            int limitLines = limits == null ? 0 : Math.min(2, kit.lineCount(limits, tw));
            int h = Math.max(20, 11 + 9 * limitLines + 2);
            if (i % 2 == 1) kit.g.fill(X0 + 1, y - 1, X0 + CW - 1, y + h - 1, kit.theme.colour("strip"));
            ItemStack shown = offer.item().copyWithCount(Math.max(1, offer.purchaseStack()));
            kit.slotItems(List.of(shown), X0 + 4, y);
            kit.wrap(label, tx, limits == null ? y + 6 : y + 1, tw, kit.theme.txt(), 1, 10);
            if (limits != null) kit.wrap(limits, tx, y + 10, tw, kit.theme.hint(), 2, 9);
            price(kit, offer, X1 - 4, y);
            y += h;
        }
        kit.close(y + 2);
    }

    private static int priceWidth(ArchiveKit kit, ShopInfoCategory.DisplayEntry offer) {
        if (!offer.tradeItem().isEmpty()) {
            return 18 + (offer.price() > 0 && offer.price() < Integer.MAX_VALUE ? 4 + kit.width(gold(offer.price())) + 16 : 0);
        }
        if (offer.price() > 0 && offer.price() < Integer.MAX_VALUE) return kit.width(gold(offer.price())) + 16;
        return kit.width(Component.translatable("stardewcraft.jei.shop.free"));
    }

    /** Right-aligned at {@code right}: gold with the coin, a trade good slot, or "免费". */
    private static void price(ArchiveKit kit, ShopInfoCategory.DisplayEntry offer, int right, int y) {
        int x = right;
        if (offer.price() > 0 && offer.price() < Integer.MAX_VALUE) {
            Component gold = gold(offer.price());
            x -= kit.width(gold);
            kit.text(gold, x, y + 6, kit.theme.txt());
            x -= 16;
            kit.icon(COIN, x, y + 3, 14, 13);
            x -= 4;
        }
        if (!offer.tradeItem().isEmpty()) {
            x -= 18;
            kit.slotItems(List.of(offer.tradeItem().copyWithCount(Math.max(1, offer.tradeItemCount()))), x, y);
        } else if (x == right) {
            kit.rtext(Component.translatable("stardewcraft.jei.shop.free"), right, y + 6, kit.theme.hint());
        }
    }

    private static Component gold(int price) {
        return Component.literal(String.format(Locale.ROOT, "%,d", price));
    }
}
