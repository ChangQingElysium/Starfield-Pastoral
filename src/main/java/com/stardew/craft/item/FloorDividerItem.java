package com.stardew.craft.item;

import com.stardew.craft.block.ModBlocks;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class FloorDividerItem extends StardewBlockItem {
    private final int variant;

    private FloorDividerItem(int variant) {
        super(ModBlocks.FLOOR_DIVIDER.get(), "stardewcraft.type.furniture", -1, new Properties());
        this.variant = variant;
    }

    static List<DeferredItem<FloorDividerItem>> registerVariants() {
        var items = new ArrayList<DeferredItem<FloorDividerItem>>();
        for (int index = 0; index < 16; index++) {
            int variant = index;
            String id = "floor_divider_" + (2637 + variant);
            items.add(ModItems.ITEMS.register(id, () -> new FloorDividerItem(variant)));
        }
        return List.copyOf(items);
    }

    public int variant() {
        return variant;
    }

    public static ItemStack stack(int variant) {
        return ModItems.FLOOR_DIVIDERS.get(variant).get().getDefaultInstance();
    }

    @Override
    public String getDescriptionId() {
        return Util.makeDescriptionId("item", BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
        if (variant == 0) super.registerBlocks(blockToItemMap, item);
    }
}
