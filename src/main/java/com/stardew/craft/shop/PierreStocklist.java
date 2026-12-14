package com.stardew.craft.shop;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;

public final class PierreStocklist {
    public static final String ITEM = "stardewcraft:pierres_missing_stocklist";
    private static final String ORIGIN = "PierreStocklistFarm";
    private static final String RETURN_DAY = "ReturnDay";
    private static final StardewFarmPersistentData.Key KEY = StardewFarmPersistentData.register(
            new ResourceLocation("stardewcraft:pierre_stocklist"), 1);
    private static final Map<UUID, UUID> ANNOUNCEMENTS = ServerScopedState.track("PierreStocklist.ANNOUNCEMENTS", new HashMap<>());

    private PierreStocklist() {}

    private static FarmInstance farm(ServerPlayer player) {
        return FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
    }

    private static Optional<StardewFarmPersistentData.Value> state(MinecraftServer server, FarmInstance farm) {
        return StardewFarmPersistentData.read(server, FarmInstanceRegistry.get(server).getRegistryKey(farm), KEY);
    }

    public static boolean canPurchase(ServerPlayer player) {
        var farm = farm(player);
        return farm != null && state(player.server, farm).isEmpty();
    }

    public static boolean returned(ServerPlayer player) {
        var farm = farm(player);
        return farm != null && state(player.server, farm)
                .filter(value -> value.payload().contains(RETURN_DAY)).isPresent();
    }

    public static boolean hasOrigin(ItemStack copy) {
        return PortItemData.getOrDefault(copy, DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(ORIGIN);
    }

    /** The purchase escrow and direct inventory acquisitions use the same farm stamp. */
    public static void acquired(ServerPlayer player, ItemStack copy) {
        var farm = farm(player);
        var registry = FarmInstanceRegistry.get(player.server);
        var key = registry.getRegistryKey(farm);
        if (key == null) return;
        CustomData.update(DataComponents.CUSTOM_DATA, copy, tag -> tag.putUUID(ORIGIN, farm.getInstanceId()));
        if (state(player.server, farm).isEmpty()) {
            var data = new CompoundTag();
            data.putBoolean("Acquired", true);
            StardewFarmPersistentData.write(player.server, key, KEY, data);
        }
    }

    public static boolean deliver(ServerPlayer player, ItemStack copy) {
        var farm = farm(player);
        if (farm == null || returned(player)) return false;
        var stamp = PortItemData.getOrDefault(copy, DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (stamp.hasUUID(ORIGIN) && !farm.getInstanceId().equals(stamp.getUUID(ORIGIN))) return false;
        var data = new CompoundTag();
        data.putBoolean("Acquired", true);
        data.putInt(RETURN_DAY, StardewTimeManager.get().getAbsoluteDay());
        var key = FarmInstanceRegistry.get(player.server).getRegistryKey(farm);
        if (!StardewFarmPersistentData.write(player.server, key, KEY, data)) return false;
        copy.shrink(1);
        ANNOUNCEMENTS.put(player.getUUID(), farm.getInstanceId());
        return true;
    }

    public static void finishDialogue(UUID playerId) {
        var farmId = ANNOUNCEMENTS.remove(playerId);
        if (farmId == null) return;
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        var farm = FarmInstanceRegistry.get(server).getFarmByInstanceId(farmId);
        if (farm == null) return;
        for (var memberId : farm.getAllFarmers()) {
            var member = server.getPlayerList().getPlayer(memberId);
            if (member != null) member.sendSystemMessage(Component.translatable("stardewcraft.stocklist.announcement"));
        }
    }

    /** Sleeping worlds are cleaned when their inventories are next accessed. */
    public static boolean expired(MinecraftServer server, ItemStack stack) {
        if (!stack.is(ModItems.PIERRES_MISSING_STOCKLIST.get())) return false;
        var mark = PortItemData.getOrDefault(stack, DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!mark.hasUUID(ORIGIN)) return false;
        var farm = FarmInstanceRegistry.get(server).getFarmByInstanceId(mark.getUUID(ORIGIN));
        if (farm == null) return false;
        return state(server, farm).map(value -> value.payload())
                .filter(data -> data.contains(RETURN_DAY))
                .map(data -> data.getInt(RETURN_DAY) < StardewTimeManager.get().getAbsoluteDay()).orElse(false);
    }
}
