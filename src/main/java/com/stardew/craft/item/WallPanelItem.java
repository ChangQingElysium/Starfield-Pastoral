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

public final class WallPanelItem extends StardewBlockItem {
    private static final List<String> IDS = List.of("wood_panel", "log_panel", "flower_log_panel");
    private final int style;

    private WallPanelItem(int style) {
        super(ModBlocks.WALL_PANEL.get(), "stardewcraft.type.furniture",
                -1, new Properties());
        this.style = style;
    }

    static List<DeferredItem<WallPanelItem>> registerVariants() {
        var items = new ArrayList<DeferredItem<WallPanelItem>>();
        for (int i = 0; i < IDS.size(); i++) {
            int style = i;
            items.add(ModItems.ITEMS.register(IDS.get(style), () -> new WallPanelItem(style)));
        }
        return List.copyOf(items);
    }

    public int style() { return style; }

    public static ItemStack stack(int style) {
        return ModItems.WALL_PANELS.get(style).get().getDefaultInstance();
    }

    @Override
    public String getDescriptionId() {
        return Util.makeDescriptionId("item", BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
        if (style == 0) super.registerBlocks(blockToItemMap, item);
    }
}
