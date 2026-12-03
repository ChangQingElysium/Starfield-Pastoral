package com.stardew.craft.mining;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.gingerisland.IslandWeather;
import com.stardew.craft.gingerisland.WalnutDebris;
import com.stardew.craft.item.ModItems;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.common.util.TriState;
import com.stardew.craft.port.net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** Currency debris bypasses inventory capacity, but still respects pickup delay, ownership and prior denial. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class GoldenWalnutPickup {
    private GoldenWalnutPickup() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        var entity = event.getItemEntity();
        if (!(event.getPlayer() instanceof ServerPlayer player) || !entity.isAlive()
                || !entity.getItem().is(ModItems.GOLDEN_WALNUT.get()) || event.canPickup() == TriState.FALSE
                || player.isSpectator() || entity.hasPickUpDelay()
                || (com.stardew.craft.port.PortEntities.getTarget(entity) != null && !com.stardew.craft.port.PortEntities.getTarget(entity).equals(player.getUUID()))) return;
        var owner = WalnutDebris.owner(entity.getItem())
                .or(() -> IslandWeather.host(player.serverLevel(), entity.blockPosition()));
        if (owner.isEmpty() && IslandContext.isBound(entity.level(), entity.blockPosition())) {
            event.setCanPickup(TriState.FALSE);
            return;
        }
        if (owner.isEmpty()) {
            owner = Optional.ofNullable(FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID()))
                    .map(FarmInstance::getInstanceId);
        }
        if (owner.isPresent() && !IslandContext.canModify(player, owner.get())) {
            event.setCanPickup(TriState.FALSE);
            return;
        }
        WalnutFeedback.collect(player, owner, entity.getItem().getCount(), true, true);
        event.setCanPickup(TriState.FALSE);
        player.take(entity, entity.getItem().getCount());
        entity.setItem(ItemStack.EMPTY);
        entity.discard();
    }
}
