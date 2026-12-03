package com.stardew.craft.client.tooltip;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.ShopScreen;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.economy.sell.ProfessionSellPriceService;
import com.stardew.craft.economy.sell.SellSource;
import com.stardew.craft.item.WallpaperBlockItem;
import com.stardew.craft.item.cosmetic.StardewPantsItem;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import com.stardew.craft.player.PassOutService;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

public final class PriceCatalogueTooltip {
    private PriceCatalogueTooltip() {}

    /** The book reveals the sale value of the whole hovered stack. Shops supply their own quotes. */
    public static long stackValue(ItemStack stack) {
        if (stack.isEmpty() || ClientPlayerDataCache.getStat("Book_PriceCatalogue") == 0
                || Minecraft.getInstance().screen instanceof ShopScreen || !PassOutService.canBeLostOnDeath(stack)) {
            return 0;
        }
        var item = stack.getItem();
        if (stack.is(ModTags.Items.BIG_CRAFTABLES) || item instanceof WallpaperBlockItem || stack.is(ModItems.FLOORING_BLOCK.get())
                || item instanceof StardewShirtItem || item instanceof StardewPantsItem) return 0;
        if (item instanceof BlockItem blockItem) {
            var block = blockItem.getBlock().defaultBlockState();
            if (block.is(ModTags.Blocks.FURNITURE)) return 0;
        }
        var quote = ProfessionSellPriceService.quoteItemForProfessionNames(
                Set.copyOf(ClientPlayerDataCache.getProfessions()), ClientPlayerDataCache.getMailFlags(),
                ClientPlayerDataCache.getSpecialItems(), ClientPlayerDataCache.getStat("Book_Artifact") > 0,
                stack, SellSource.SHOP_COUNTER);
        return (long) Math.max(0, quote.finalUnitPrice()) * stack.getCount();
    }
}
