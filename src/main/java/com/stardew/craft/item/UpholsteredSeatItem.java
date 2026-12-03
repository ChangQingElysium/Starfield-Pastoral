package com.stardew.craft.item;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.block.utility.OfficeSeatBlock;
import com.stardew.craft.block.utility.WoodenChestColorPalette;
import com.stardew.craft.block.utility.UpholsteredChairBlock;
import java.util.Map;
import net.minecraft.Util;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The named originals use the same seat blocks and upholstery as custom-dyed furniture. */
public final class UpholsteredSeatItem extends StardewBlockItem {
    public static final int BLUE = 1;
    public static final int LIGHT_BLUE = 2;
    public static final int TEAL = 3;
    public static final int RED = 10;
    public static final int PINK = 12;
    public static final int PURPLE = 14;
    public static final int GREEN = 5;
    public static final int BURNT_ORANGE = 9;
    public static final int ORANGE = 8;

    UpholsteredSeatItem(Block block, int color) {
        super(block, "stardewcraft.type.furniture", -1, new com.stardew.craft.port.PortItemProperties().stacksTo(999)
                .component(DataComponents.BLOCK_STATE, finish(block, color)));
    }

    private static BlockItemStateProperties finish(Block block, int color) {
        if (block instanceof UpholsteredChairBlock)
            return BlockItemStateProperties.EMPTY.with(UpholsteredChairBlock.UPHOLSTERY, color + 1);
        return BlockItemStateProperties.EMPTY.with(block instanceof SofaBlock ? SofaBlock.COLOR : DyeableChairBlock.COLOR, color);
    }

    @Override
    public String getDescriptionId() {
        return Util.makeDescriptionId("item", BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
        // The uncoloured seat remains the canonical block item for existing saves and recipes.
    }

    public static int unitsPerPurchase(Item item) {
        if (item == ModItems.LONG_SOFA.get() || item == ModItems.JOJA_COUCH.get()) return 3;
        return item instanceof net.minecraft.world.item.BlockItem seat && seat.getBlock() instanceof SofaBlock ? 2 : 1;
    }

    public static ItemStack sofaWithColor(ItemStack stack, int color) {
        PortItemData.set(stack, DataComponents.BLOCK_STATE, PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE,
                BlockItemStateProperties.EMPTY).with(SofaBlock.COLOR, color));
        return stack;
    }

    public static ItemStack stockStack(ItemStack stack, int unitsPerOffer) {
        return stack.is(ModItems.SOFA.get()) && unitsPerOffer == 1 ? sofaWithColor(stack, BLUE) : stack;
    }

    public static int color(ItemStack stack) {
        var color = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(
                stack.getItem() instanceof net.minecraft.world.item.BlockItem seat && seat.getBlock() instanceof SofaBlock
                        ? SofaBlock.COLOR : DyeableChairBlock.COLOR);
        return color == null ? WoodenChestColorPalette.defaultColorIndex() : color;
    }

    public static ItemStack fromState(BlockState state) {
        var property = state.getBlock() instanceof SofaBlock ? SofaBlock.COLOR
                : state.getBlock() instanceof OfficeSeatBlock
                ? OfficeSeatBlock.COLOR : DyeableChairBlock.COLOR;
        int color = state.getValue(property);
        if (state.is(com.stardew.craft.block.ModBlocks.STOOL.get()) && color == GREEN) return new ItemStack(ModItems.GREEN_STOOL.get());
        if (state.is(com.stardew.craft.block.ModBlocks.IRON_STOOL.get()) && color == TEAL) return new ItemStack(ModItems.BLUE_STOOL.get());
        var stack = new ItemStack(state.getBlock());
        if (color != color(stack))
            PortItemData.set(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(property, state));
        return stack;
    }
}
