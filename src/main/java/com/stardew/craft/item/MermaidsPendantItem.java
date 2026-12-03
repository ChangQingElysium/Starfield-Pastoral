package com.stardew.craft.item;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import java.util.UUID;

public final class MermaidsPendantItem extends SimpleStardewItem {
    private static final String BUYER = "MarinerBuyer";

    public MermaidsPendantItem(Properties properties) {
        super("stardewcraft.type.special", -1, properties);
    }

    public static void markPurchase(ItemStack stack, UUID buyer) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(BUYER, buyer));
    }

    public static boolean isPurchased(ItemStack stack) {
        return stack.is(ModItems.MERMAIDS_PENDANT) && PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BUYER);
    }

    /** Like a purchased SDV specialItem, a transferred pendant registers for its new holder. */
    @Override public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (owner instanceof ServerPlayer player) {
            var data = PlayerDataManager.getPlayerData(player);
            if (!data.hasSpecialItem("460") && isPurchased(stack)) data.addSpecialItem("460");
        }
    }
}
