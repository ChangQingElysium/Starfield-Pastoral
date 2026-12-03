package com.stardew.craft.item;

import com.stardew.craft.block.decor.FurnitureStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A plain legacy stack starts in the finish indicated by its registry ID. */
public final class WoodEndTableItem extends StardewBlockItem {
    private static final List<String> NAMES = List.of("block.stardewcraft.oak_end_table",
            "block.stardewcraft.walnut_end_table", "block.stardewcraft.birch_end_table",
            "item.stardewcraft.oak_end_table.style.mahogany");
    private final int firstFinish;

    public WoodEndTableItem(Block block, int firstFinish) {
        super(block, "stardewcraft.type.furniture", -1, new Properties().stacksTo(999));
        this.firstFinish = firstFinish;
    }

    @Override
    public Component getName(ItemStack stack) {
        int index = (firstFinish + FurnitureStyle.of(stack)) % NAMES.size();
        return Component.translatable(NAMES.get(index));
    }
}
