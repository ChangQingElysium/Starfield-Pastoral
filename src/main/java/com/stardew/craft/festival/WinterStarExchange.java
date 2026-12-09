package com.stardew.craft.festival;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.server.ServerScopedState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** The pair, gift and receipt travel with the same player save as the inventory. */
final class WinterStarExchange {
    private static final String ROOT = "WinterStarExchanges";
    private static final Map<UUID, CompoundTag> DEBUG = ServerScopedState.track("WinterStarExchange.DEBUG", new LinkedHashMap<>());

    private WinterStarExchange() {}

    static CompoundTag years(ServerPlayer player, boolean create, boolean debug) {
        if (debug) return create ? DEBUG.computeIfAbsent(player.getUUID(), id -> new CompoundTag())
            : DEBUG.get(player.getUUID());
        var persisted = child(player.getPersistentData(), "PlayerPersisted", create);
        return persisted == null ? null : child(persisted, ROOT, create);
    }

    static CompoundTag record(ServerPlayer player, int year, boolean create, boolean debug) {
        var all = years(player, create, debug);
        return all == null ? null : child(all, Integer.toString(year), create);
    }

    private static CompoundTag child(CompoundTag parent, String key, boolean create) {
        if (!parent.contains(key, Tag.TAG_COMPOUND)) {
            if (!create) return null;
            parent.put(key, new CompoundTag());
        }
        return parent.getCompound(key);
    }

    static void clearDebug() { DEBUG.clear(); }

    static ItemStack gift(ServerPlayer player, CompoundTag record) {
        return PortItemStacks.parseOptional(player.level().registryAccess(), record.getCompound("Gift"));
    }

    static boolean deliver(ServerPlayer player, CompoundTag record) {
        if (record.getBoolean("Received")) return true;
        var remaining = record.contains("Remaining") ? PortItemStacks.parseOptional(player.level().registryAccess(), record.getCompound("Remaining"))
            : gift(player, record);
        if (remaining.isEmpty()) return false;
        var backpack = new PlayerMainInvWrapper(player.getInventory());
        var rest = ItemHandlerHelper.insertItemStacked(backpack, remaining.copy(), false);
        if (!rest.isEmpty()) {
            if (rest.getCount() != remaining.getCount()) {
                record.put("Remaining", com.stardew.craft.port.PortItemStacks.save(rest, player.level().registryAccess()));
                player.inventoryMenu.broadcastChanges();
            }
            return false;
        }
        record.putBoolean("Received", true);
        record.remove("Remaining");
        player.inventoryMenu.broadcastChanges();
        return true;
    }
}
