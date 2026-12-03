package com.stardew.craft.item;

import com.stardew.craft.mail.MailService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The farmer who first obtains cloth can receive Emily's invitation from the following morning. */
public final class ClothItem extends StardewQualityItem {
    public ClothItem(Properties properties) {
        super("stardewcraft.type.artisan_goods", 470, -300, false, properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (holder instanceof ServerPlayer player && !MailService.hasOrWillReceiveMail(player, "clothFound")) {
            MailService.addMailFlagForTomorrow(player, "clothFound");
        }
    }
}
