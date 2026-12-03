package com.stardew.craft.gingerisland;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.specialorder.SpecialOrderManager;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Special fishing furniture carries its personal mail flag until the catch is received. */
public final class CalderaPaintingItem extends GingerIslandDecorBlockItem {
    private final String pickupFlag;
    private static final String UNCOLLECTED = "StardewCalderaCatch";

    CalderaPaintingItem(Block block, String type, Properties properties, String placement, String pickupFlag) {
        super(block, type, -1, properties, placement);
        this.pickupFlag = pickupFlag;
    }

    public void receiveFromLake(ServerPlayer player, ItemStack catchStack) {
        var remainder = catchStack.copy();
        player.getInventory().add(remainder);
        int received = catchStack.getCount() - remainder.getCount();
        if (received > 0) {
            PlayerStardewDataAPI.getData(player).addMailFlag(pickupFlag);
            SpecialOrderManager.recordItemReceived(player, catchStack, received);
        }
        if (!remainder.isEmpty()) {
            CustomData.update(DataComponents.CUSTOM_DATA, remainder, tag -> tag.putBoolean(UNCOLLECTED, true));
            player.drop(remainder, false);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (entity instanceof ServerPlayer player
                && PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(UNCOLLECTED)) {
            PlayerStardewDataAPI.getData(player).addMailFlag(pickupFlag);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(UNCOLLECTED));
        }
    }
}
