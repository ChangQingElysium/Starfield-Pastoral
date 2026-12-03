package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Fixed style variants of one furniture family (e.g. counter with doors / with drawers).
 * The style lives in the block state; the item carries it in BLOCK_STATE, which vanilla
 * BlockItem placement copies back onto the placed block. Style 0 is the plain stack, so
 * stacks from before the family had styles still merge with style-0 drops.
 */
public final class FurnitureStyle {
    public static final IntegerProperty STYLE = IntegerProperty.create("variant", 0, 1);

    private FurnitureStyle() {
    }

    private static IntegerProperty styleProperty(ItemStack stack) {
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem
                && blockItem.getBlock().getStateDefinition().getProperty(STYLE.getName()) instanceof IntegerProperty property)
            return property;
        return STYLE;
    }

    public static int of(ItemStack stack) {
        Integer style = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(styleProperty(stack));
        return style == null ? 0 : style;
    }

    public static ItemStack stack(ItemLike item, int style) {
        ItemStack stack = new ItemStack(item);
        if (style != 0) {
            PortItemData.set(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(styleProperty(stack), style));
        }
        return stack;
    }
}
