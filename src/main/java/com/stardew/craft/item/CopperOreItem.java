package com.stardew.craft.item;

import com.stardew.craft.mail.MailService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class CopperOreItem extends SimpleStardewItem {
    public CopperOreItem(Properties properties) {
        super("stardewcraft.type.resource", 5, properties);
    }

    public static void recordDiscovery(ServerPlayer player) {
        if (!MailService.hasOrWillReceiveMail(player, "copperFound")) {
            MailService.addMailFlagForTomorrow(player, "copperFound");
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        // Purchases and transfers from chests do not pass through the dropped-item pickup event.
        if (holder instanceof ServerPlayer player) recordDiscovery(player);
    }
}
