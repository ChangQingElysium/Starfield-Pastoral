package com.stardew.craft.item;

import com.stardew.craft.block.decor.FurnitureStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.stream.IntStream;

/** A furniture item whose stacks differ by {@link FurnitureStyle}; each style has its own name. */
public class StyledFurnitureBlockItem extends StardewBlockItem {
    private final List<String> styles;

    public StyledFurnitureBlockItem(Block block, String itemTypeKey, int sellPrice, Properties properties, String... styles) {
        super(block, itemTypeKey, sellPrice, properties);
        this.styles = List.of(styles);
    }

    @Override
    public Component getName(ItemStack stack) {
        int style = Math.min(FurnitureStyle.of(stack), styles.size() - 1);
        return Component.translatable(getDescriptionId() + ".style." + styles.get(style));
    }

    public List<ItemStack> styleStacks() {
        return IntStream.range(0, styles.size()).mapToObj(style -> FurnitureStyle.stack(this, style)).toList();
    }
}
