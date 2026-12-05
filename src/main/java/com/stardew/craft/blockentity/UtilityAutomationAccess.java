package com.stardew.craft.blockentity;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

public interface UtilityAutomationAccess {
    ItemStack getAutomationInput();

    ItemStack getAutomationOutput();

    ItemStack insertAutomation(ItemStack stack, boolean simulate);

    /** Attempt one input on bin close or collection. Supplementary ingredients come from this bin. */
    default ItemStack insertFromIslandHopper(ItemStack stack, net.minecraft.world.Container bin,
                                            net.minecraft.server.level.ServerPlayer player) {
        return insertAutomation(stack, false);
    }

    ItemStack extractAutomation(int amount, boolean simulate);

    default boolean isAutomationReady() {
        return !getAutomationOutput().isEmpty();
    }

    default ItemStack getRemovalDrop() {
        return isAutomationReady() ? getAutomationOutput() : getAutomationInput();
    }

    default ItemStack getAutomationExtraDrop() {
        return ItemStack.EMPTY;
    }

    default IItemHandler getAutomationItemHandler() {
        return new UtilityItemHandler(this);
    }

    default int getAutomationSlotLimit(int slot) {
        return 64;
    }
}
