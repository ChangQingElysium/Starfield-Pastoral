package com.stardew.craft.item;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.decor.MedicalPrivacyScreenBlock;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import java.util.Map;

public final class MedicalPrivacyScreenItem extends StardewBlockItem {
    public MedicalPrivacyScreenItem(Block block, Properties properties) {
        super(block, "stardewcraft.type.furniture", -1, properties);
    }

    public static boolean desert(ItemStack stack) {
        return Boolean.TRUE.equals(PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(MedicalPrivacyScreenBlock.DESERT));
    }

    public static ItemStack stack(Item item, boolean desert) {
        ItemStack result = new ItemStack(item);
        if (desert) PortItemData.set(result, DataComponents.BLOCK_STATE, new BlockItemStateProperties(Map.of("desert", "true")));
        return result;
    }

    @Override public Component getName(ItemStack stack) {
        return desert(stack) ? Component.translatable("block.stardewcraft.medical_privacy_screen.desert") : super.getName(stack);
    }
}
