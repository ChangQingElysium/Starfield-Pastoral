package com.stardew.craft.festival.desert;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.festival.FestivalInteractionBlocks;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.payload.FestivalCurrencyHudStatePayload;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopItemEntry;
import com.stardew.craft.shop.ShopRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class DesertFestivalService {
    public static final String FESTIVAL_ID = "DesertFestival";
    public static final String EGG_SHOP_ID = "DesertFestival_EggShop";
    public static final String EGG_SHOP_TARGET_ID = "desert_festival_egg_shop";
    public static final String EGG_SHOP_MARKER_TAG = "sdv_festival_marker:desert_egg_shop";
    public static final BlockPos EGG_SHOP_INTERACTION_POS = DesertFestivalMap.tile(37, 13).above(1);
    private static final Set<UUID> CURRENCY_HUD_PLAYERS = ServerScopedState.track("DesertFestivalService.CURRENCY_HUD_PLAYERS", new HashSet<>());

    private DesertFestivalService() {
    }

    public static boolean isFestivalDay() {
        return FestivalService.isPassiveFestivalDay(FESTIVAL_ID);
    }

    public static boolean isFestivalOpen() {
        return FestivalService.isPassiveFestivalOpen(FESTIVAL_ID);
    }

    static boolean canReachInteraction(ServerPlayer player, BlockPos min, BlockPos max) {
        if (player == null || !FestivalService.isPassiveVenuePresent(player.serverLevel(), FESTIVAL_ID)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (PortEntities.canInteractWithBlock(player, pos, 1.0)) return true;
        }
        return false;
    }

    public static void syncCurrencyHud(MinecraftServer server) {
        if (server == null) {
            return;
        }
        Set<UUID> online = new HashSet<>();
        boolean venuePresent = DesertFestivalMap.isPresent(server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY));
        if (!venuePresent && CURRENCY_HUD_PLAYERS.isEmpty()) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
            boolean shouldShow = venuePresent
                && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && DesertConstants.isInDesertRegion(player.blockPosition());
            boolean showing = CURRENCY_HUD_PLAYERS.contains(player.getUUID());
            if (shouldShow == showing) {
                continue;
            }
            if (shouldShow) {
                CURRENCY_HUD_PLAYERS.add(player.getUUID());
            } else {
                CURRENCY_HUD_PLAYERS.remove(player.getUUID());
            }
            PacketDistributor.sendToPlayer(player, new FestivalCurrencyHudStatePayload(
                shouldShow ? FestivalCurrencyHudStatePayload.CALICO_EGG : FestivalCurrencyHudStatePayload.NONE));
        }
        CURRENCY_HUD_PLAYERS.retainAll(online);
    }

    public static void clearCurrencyHud(MinecraftServer server) {
        if (server != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(player,
                    new FestivalCurrencyHudStatePayload(FestivalCurrencyHudStatePayload.NONE));
            }
        }
        CURRENCY_HUD_PLAYERS.clear();
    }

    public static int countEggs(ServerPlayer player) {
        if (player == null) {
            return 0;
        }
        return player.getInventory().countItem(ModItems.CALICO_EGG.get());
    }

    public static int giveEggs(ServerPlayer player, int count) {
        if (player == null || count <= 0) {
            return 0;
        }
        ItemStack eggs = new ItemStack(ModItems.CALICO_EGG.get(), count);
        ItemStack hudStack = eggs.copy();
        player.getInventory().add(eggs);
        while (!eggs.isEmpty()) player.drop(eggs.split(eggs.getMaxStackSize()), false);
        player.inventoryMenu.broadcastChanges();
        ItemPickupHudPacket.sendTo(player, hudStack, count, false);
        return count;
    }

    public static boolean consumeEggs(ServerPlayer player, int count) {
        if (player == null || count <= 0) {
            return true;
        }
        if (countEggs(player) < count) {
            return false;
        }
        removeEggs(player, count);
        return true;
    }

    public static int clearEggs(ServerPlayer player) {
        if (player == null) {
            return 0;
        }
        int removed = CalicoEggs.remove(player.getInventory()) + CalicoEggs.remove(player.getEnderChestInventory());
        var carried = player.containerMenu.getCarried();
        int fromCursor = CalicoEggs.remove(carried);
        if (fromCursor > 0) player.containerMenu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        removed += fromCursor;
        if (player.containerMenu != player.inventoryMenu) {
            for (Slot slot : player.containerMenu.slots) {
                var stack = slot.getItem();
                int count = CalicoEggs.remove(stack);
                if (count > 0) slot.set(stack.isEmpty() ? ItemStack.EMPTY : stack);
                removed += count;
            }
        }
        if (removed > 0) {
            player.inventoryMenu.broadcastChanges();
            player.containerMenu.broadcastChanges();
        }
        return removed;
    }

    public static void cleanupExpiredEggs(MinecraftServer server) {
        if (server == null || isFestivalDay()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            clearEggs(player);
        }
    }

    public static void cleanupExpiredEggsOnLogin(ServerPlayer player) {
        CalicoEggExpiry.onLogin(player);
        if (!isFestivalDay()) clearEggs(player);
    }

    private static final com.stardew.craft.shop.ShopCounterFront EGG_CUSTOMERS =
            com.stardew.craft.shop.ShopCounterFront.southOf(DesertFestivalMap.tile(37, 13), 2, 3);

    public static void visitEggShop(ServerPlayer player) {
        if (!canReachInteraction(player, EGG_SHOP_INTERACTION_POS, EGG_SHOP_INTERACTION_POS)) return;
        if (!EGG_CUSTOMERS.contains(player)) {
            ObjectDialogueService.show(player, "stardewcraft.desert_festival.egg_shop.greeting");
            return;
        }
        if (isFestivalOpen()) {
            openEggShop(player);
        } else {
            ObjectDialogueService.show(player, "stardewcraft.desert_festival.egg_shop.closed");
        }
    }

    public static boolean canBuyFromEggShop(ServerPlayer player) {
        return EGG_CUSTOMERS.contains(player) && isFestivalOpen() && canReachInteraction(player, EGG_SHOP_INTERACTION_POS, EGG_SHOP_INTERACTION_POS);
    }

    public static boolean openEggShop(ServerPlayer player) {
        if (player == null || !isFestivalOpen()) return false;
        ShopRegistry.ShopDefinition shop = ShopRegistry.get(EGG_SHOP_ID);
        if (shop == null) {
            return false;
        }
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer(EGG_SHOP_ID, shop, player);
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(
            EGG_SHOP_ID,
            PlayerStardewDataAPI.getMoney(player),
            items,
            shop.ownerNpcId(),
            shop.ownerDialogue(),
            List.copyOf(shop.acceptedSellTypes())
        ));
        return true;
    }

    public static void placeEggShopInteraction(ServerLevel level) {
        setupFestivalInteractions(level);
    }

    public static void setupFestivalInteractions(ServerLevel level) {
        if (level == null) {
            return;
        }
        DesertFestivalActors.refresh(level);
        DesertFestivalSpecialInteractionService.syncFestivalTravelingCart(level);
    }

    public static void removeEggShopInteraction(ServerLevel level) {
        cleanupFestivalInteractions(level);
    }

    public static void cleanupFestivalInteractions(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalInteractionBlocks.remove(level, EGG_SHOP_INTERACTION_POS, EGG_SHOP_TARGET_ID);
        removeInteractionArea(level, DesertFestivalRaceService.RACE_MAN_INTERACTION_MIN, DesertFestivalRaceService.RACE_MAN_INTERACTION_MAX, DesertFestivalRaceService.RACE_MAN_TARGET_ID);
        removeInteractionArea(level, DesertFestivalRaceService.SHADY_GUY_INTERACTION_MIN, DesertFestivalRaceService.SHADY_GUY_INTERACTION_MAX, DesertFestivalRaceService.SHADY_GUY_TARGET_ID);
        removeInteractionArea(level, DesertFestivalSpecialInteractionService.SCHOLAR_INTERACTION_MIN,
            DesertFestivalSpecialInteractionService.SCHOLAR_INTERACTION_MAX, DesertFestivalSpecialInteractionService.SCHOLAR_TARGET_ID);
        removeInteraction(level, DesertFestivalWillyFishingService.TARGET_ID,
            DesertFestivalWillyFishingService.INTERACTION_POS);
        removeInteractionArea(level, DesertFestivalCookService.INTERACTION_MIN,
            DesertFestivalCookService.INTERACTION_MAX, DesertFestivalCookService.TARGET_ID);
        removeInteraction(level, DesertFestivalCookService.TARGET_ID,
            DesertFestivalCookService.INTERACTION_MIN);
        removeInteraction(level, DesertFestivalSpecialInteractionService.WARPER_TARGET_ID,
            DesertFestivalSpecialInteractionService.WARPER_INTERACTION_POS);
        DesertFestivalSpecialInteractionService.removeWarperInteraction(level);
        DesertFestivalSpecialInteractionService.removeWarperDisplay(level);
        DesertFestivalSpecialInteractionService.removeFestivalTravelingCart(level);
        removeInteraction(level, DesertFestivalRaceService.RACE_MAN_TARGET_ID, DesertFestivalRaceService.RACE_MAN_INTERACTION_POS);
        removeInteraction(level, DesertFestivalRaceService.SHADY_GUY_TARGET_ID, DesertFestivalRaceService.SHADY_GUY_INTERACTION_POS);
    }

    public static int forceRefreshNpcSchedules(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
        int moved = 0;
        for (String npcId : NpcDataRegistry.schedules().keySet()) {
            if (NpcSpawnManager.forceNpcToCurrentSchedule(level, npcId)) {
                moved++;
            }
        }
        return moved;
    }

    private static void removeInteractionArea(ServerLevel level, BlockPos min, BlockPos max, String targetId) {
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            FestivalInteractionBlocks.remove(level, pos, targetId);
        }
    }

    private static void removeInteraction(ServerLevel level, String targetId, BlockPos center) {
        // Older maps placed these triggers at different sites within the venue.
        int range = 96;
        for (int cx = (center.getX() - range) >> 4; cx <= (center.getX() + range) >> 4; cx++) {
            for (int cz = (center.getZ() - range) >> 4; cz <= (center.getZ() + range) >> 4; cz++) {
                for (BlockPos pos : List.copyOf(level.getChunk(cx, cz).getBlockEntitiesPos())) {
                    if (Math.abs(pos.getX() - center.getX()) <= range && Math.abs(pos.getZ() - center.getZ()) <= range
                        && Math.abs(pos.getY() - center.getY()) <= 4) {
                        FestivalInteractionBlocks.remove(level, pos, targetId);
                    }
                }
            }
        }
    }

    private static int removeEggs(ServerPlayer player, int count) {
        return removeEggs(player.getInventory(), count);
    }

    private static int removeEggs(Container container, int count) {
        Item eggItem = ModItems.CALICO_EGG.get();
        int remaining = count;
        int removed = 0;
        for (int slot = 0; slot < container.getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty() || !stack.is(eggItem)) {
                continue;
            }
            int take = Math.min(stack.getCount(), remaining);
            stack.shrink(take);
            removed += take;
            remaining -= take;
        }
        if (removed > 0) {
            container.setChanged();
        }
        return removed;
    }

}
