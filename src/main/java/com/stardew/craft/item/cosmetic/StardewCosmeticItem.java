package com.stardew.craft.item.cosmetic;

import com.stardew.craft.item.IStardewItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

public abstract class StardewCosmeticItem extends Item implements IStardewItem {
    private final StardewCosmeticSlot cosmeticSlot;
    private final String vanillaId;
    private final int sellPrice;

    protected StardewCosmeticItem(StardewCosmeticSlot cosmeticSlot, String vanillaId, int sellPrice, Properties properties) {
        super(properties);
        this.cosmeticSlot = cosmeticSlot;
        this.vanillaId = vanillaId;
        this.sellPrice = sellPrice;
    }

    public StardewCosmeticSlot getCosmeticSlot() {
        return cosmeticSlot;
    }

    public String getVanillaId() {
        return vanillaId;
    }

    public String qualifiedId() {
        return cosmeticSlot.prefix() + vanillaId;
    }

    public static StardewCosmeticItem byQualifiedId(String id) {
        return Index.items.get(id);
    }

    // Build after deferred item registration, on the first recipe or outfit lookup.
    private static final class Index {
        private static final Map<String, StardewCosmeticItem> items = index();

        private static Map<String, StardewCosmeticItem> index() {
            Map<String, StardewCosmeticItem> items = new HashMap<>();
            for (var item : BuiltInRegistries.ITEM) {
                if (item instanceof StardewCosmeticItem garment) items.put(garment.qualifiedId(), garment);
            }
            return Map.copyOf(items);
        }
    }

    @Override
    public String getItemTypeKey() {
        return cosmeticSlot.typeKey();
    }

    @Override
    public int getSellPrice(ItemStack stack) {
        return sellPrice <= 0 ? -1 : sellPrice;
    }
}
