package com.stardew.craft.specialorder;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.farm.FarmInstanceRegistry;
import java.util.Optional;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class QiChallengeCooking {
    private static final String KEY = "StardewQiCooking";
    static final String RULE = "QI_COOKING";

    private QiChallengeCooking() {}

    public static void markCooked(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        var order = QiChallengeOrders.ruleOrder(player, RULE).orElse(null);
        if (order == null) return;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            var mark = new CompoundTag();
            mark.putUUID("Farm", farm.getInstanceId());
            mark.putInt("OrderDay", order.acceptedDay());
            data.put(KEY, mark);
        });
    }

    static Optional<Mark> markOf(ItemStack stack) {
        var custom = PortItemData.get(stack, DataComponents.CUSTOM_DATA);
        if (custom == null || !custom.contains(KEY)) return Optional.empty();
        var mark = custom.copyTag().getCompound(KEY);
        return mark.hasUUID("Farm") ? Optional.of(new Mark(mark.getUUID("Farm"), mark.getInt("OrderDay"))) : Optional.empty();
    }

    public static boolean isFresh(ItemStack stack) {
        return markOf(stack).isPresent();
    }

    private static boolean clearExpired(MinecraftServer server, ItemStack stack) {
        var mark = markOf(stack).orElse(null);
        if (mark == null) return false;
        var board = QiChallengeData.get(server.overworld()).boards().get(mark.farm());
        if (board != null && board.active().stream().anyMatch(order -> order.accepted() && !order.failed()
                && !order.complete() && mark.matches(mark.farm(), order) && QiChallengeOrders.hasRule(order, RULE))) return false;
        var tag = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.remove(KEY);
        if (tag.isEmpty()) PortItemData.remove(stack, DataComponents.CUSTOM_DATA);
        else PortItemData.set(stack, DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return true;
    }

    private static boolean expiredItem(MinecraftServer server, ItemStack stack) {
        return com.stardew.craft.shop.PierreStocklist.expired(server, stack)
                || QiChallengeBeans.expired(server, QiChallengeBeans.stampOf(stack));
    }

    static void refreshPlayer(ServerPlayer player) {
        refresh(player.server, player.getInventory());
        refresh(player.server, player.getEnderChestInventory());
        if (expiredItem(player.server, player.containerMenu.getCarried())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        } else {
            clearExpired(player.server, player.containerMenu.getCarried());
        }
        player.containerMenu.broadcastChanges();
    }

    private static void refresh(MinecraftServer server, Container container) {
        boolean changed = false;
        for (int i = 0; i < container.getContainerSize(); i++) {
            var stack = container.getItem(i);
            if (expiredItem(server, stack)) {
                container.setItem(i, ItemStack.EMPTY);
                changed = true;
            } else {
                changed |= clearExpired(server, stack);
            }
        }
        if (changed) container.setChanged();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) refreshPlayer(player);
    }

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var containers = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Container, Boolean>());
        event.getContainer().slots.forEach(slot -> containers.add(slot.container));
        containers.forEach(container -> refresh(player.server, container));
        event.getContainer().broadcastChanges();
    }

    @SubscribeEvent
    public static void onPickup(com.stardew.craft.port.net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        var stack = event.getItemEntity().getItem();
        if (expiredItem(player.server, stack)) {
            event.getItemEntity().discard();
            event.setCanPickup(com.stardew.craft.port.net.neoforged.neoforge.common.util.TriState.FALSE);
        } else {
            clearExpired(player.server, stack);
        }
    }

    record Mark(UUID farm, int day) {
        boolean matches(UUID farmId, SpecialOrderInstance order) {
            return farm.equals(farmId) && day == order.acceptedDay();
        }
    }
}
