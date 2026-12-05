package com.stardew.craft.item.cosmetic;

import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.world.item.ItemStack;

public enum StardewCosmeticSlot {
    HAT("(H)", "stardewcraft.type.hat"),
    SHIRT("(S)", "stardewcraft.type.shirt"),
    PANTS("(P)", "stardewcraft.type.pants");

    private final String prefix;
    private final String typeKey;

    StardewCosmeticSlot(String prefix, String typeKey) {
        this.prefix = prefix;
        this.typeKey = typeKey;
    }

    public static boolean isWearableProp(net.minecraft.world.item.Item item) {
        return item == com.stardew.craft.item.ModItems.MILK_PAIL.get()
                || item == com.stardew.craft.item.ModItems.CINEMA_TRAFFIC_CONE.get();
    }

    @javax.annotation.Nullable
    public static StardewCosmeticSlot forEquipment(ItemStack stack) {
        if (stack.getItem() instanceof StardewCosmeticItem cosmetic) return cosmetic.getCosmeticSlot();
        return isWearableProp(stack.getItem()) ? HAT : null;
    }

    public String typeKey() {
        return typeKey;
    }

    public String prefix() {
        return prefix;
    }

    public ItemStack equipped(PlayerStardewData data) {
        return switch (this) {
            case HAT -> data.getEquippedHatStack();
            case SHIRT -> data.getEquippedShirtStack();
            case PANTS -> data.getEquippedPantsStack();
        };
    }

    public void equip(PlayerStardewData data, ItemStack stack) {
        switch (this) {
            case HAT -> data.setEquippedHatStack(stack);
            case SHIRT -> data.setEquippedShirtStack(stack);
            case PANTS -> data.setEquippedPantsStack(stack);
        }
    }
}
