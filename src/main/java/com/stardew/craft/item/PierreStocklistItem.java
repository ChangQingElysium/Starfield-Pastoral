package com.stardew.craft.item;

import com.stardew.craft.shop.PierreStocklist;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Original object 897. Obtaining the paper and returning it are separate farm milestones. */
public final class PierreStocklistItem extends SimpleStardewItem {
    public PierreStocklistItem(Properties properties) {
        super("stardewcraft.type.quest", 0, properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (holder instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            if (!PierreStocklist.hasOrigin(stack)) PierreStocklist.acquired(player, stack);
            else if (PierreStocklist.expired(player.server, stack)) stack.setCount(0);
        }
    }
}
