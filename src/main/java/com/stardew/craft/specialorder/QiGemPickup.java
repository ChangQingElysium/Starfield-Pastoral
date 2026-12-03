package com.stardew.craft.specialorder;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.economy.StardewCurrencies;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** World drops of Qi Gems go into the collecting player's wallet. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class QiGemPickup {
    private QiGemPickup() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        var gem = event.getItemEntity();
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isSpectator()
                || !gem.isAlive() || gem.hasPickUpDelay() || event.canPickup() == TriState.FALSE
                || !gem.getItem().is(ModItems.QI_GEM.get())
                || (gem.getTarget() != null && !gem.getTarget().equals(player.getUUID()))) return;

        event.setCanPickup(TriState.FALSE);
        int amount = gem.getItem().getCount();
        if (!StardewCurrencies.deposit(StardewCurrencies.QI_GEMS, player, amount)) return;
        gem.setItem(ItemStack.EMPTY);
        gem.discard();
        player.playNotifySound(ModSounds.QI_SHOP_PURCHASE.get(), SoundSource.PLAYERS, 1F, 1F);
        ItemPickupHudPacket.sendTo(player, ModItems.QI_GEM.get().getDefaultInstance(), amount, false);
    }
}
