package com.stardew.craft.animal.runtime;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/** Floor removal or tool harvest and the exact entitlement share one checkpoint. Inventory and
 * skill data advance independently, each carrying its own last applied product. */
final class LivestockPickups {
    private static final String RECEIPT = "stardewcraft:floor_pickup";
    // An absent ToolStats list identifies old and current floor receipts. Even an empty
    // list identifies a tool use, which grants experience once regardless of stack size.
    private record Pickup(UUID id, CompoundTag stack, boolean truffle, int count, List<String> toolStats) {}
    private final Map<UUID, ArrayList<Pickup>> pending = new HashMap<>();
    private long retryAt;

    void save(CompoundTag tag) {
        if (pending.isEmpty()) return;
        var rows = new ListTag();
        pending.forEach((player, queue) -> queue.forEach(pickup -> {
            var row = new CompoundTag();
            row.putUUID("Player", player);
            row.putUUID("Product", pickup.id());
            row.put("Stack", pickup.stack().copy());
            row.putBoolean("Truffle", pickup.truffle());
            row.putInt("Count", pickup.count());
            if (pickup.toolStats() != null) {
                var stats = new ListTag();
                pickup.toolStats().forEach(key -> stats.add(StringTag.valueOf(key)));
                row.put("ToolStats", stats);
            }
            rows.add(row);
        }));
        tag.put("PendingPickups", rows);
    }

    void load(CompoundTag tag) {
        for (var entry : tag.getList("PendingPickups", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) entry;
            pending.computeIfAbsent(row.getUUID("Player"), ignored -> new ArrayList<>()).add(
                    new Pickup(row.getUUID("Product"), row.getCompound("Stack").copy(),
                            row.getBoolean("Truffle"), row.getInt("Count"),
                            row.contains("ToolStats", Tag.TAG_LIST)
                                    ? row.getList("ToolStats", Tag.TAG_STRING).stream().map(Tag::getAsString).toList()
                                    : null));
        }
    }

    record Claim(LivestockProductEntity entity, LivestockWorldData.Product product, ItemStack stack, int count) {}

    boolean waitingForRetry(MinecraftServer server) {
        return server.getTickCount() < retryAt;
    }

    boolean claim(ServerPlayer player, LivestockWorldData data, List<Claim> claims) {
        if (claims.isEmpty() || waitingForRetry(player.server)) return false;
        // Serialize the entire batch before changing the ledger. Each product keeps
        // its own receipt so a partially saved inventory can resume between items.
        var additions = new ArrayList<Pickup>(claims.size());
        for (var claim : claims) {
            var egg = claim.product();
            if (data.egg(egg.id()) != egg) return false;
            additions.add(new Pickup(egg.id(), (CompoundTag) PortItemStacks.save(claim.stack(), player.level().registryAccess()),
                    egg.truffle(), claim.count(), null));
        }
        for (var claim : claims) data.collect(claim.product().id());
        return commit(player, data, additions, () -> claims.forEach(claim -> data.product(claim.product())));
    }

    boolean harvest(ServerPlayer player, LivestockWorldData data, LivestockRecord animal, ItemStack stack) {
        if (data.find(animal.id()) != animal || waitingForRetry(player.server)) {
            LivestockService.message(player, "pickup_failed");
            return false;
        }
        if (!deliver(player) || !LivestockProducts.fits(player, stack)) {
            LivestockService.message(player, "inventory_full");
            return false;
        }
        // Resolve filters now. A reload, sale or change to addon data must not change the reward.
        var stats = com.stardew.craft.animal.service.AnimalProduceStatService.matchingStats(animal.species().definition(), stack);
        var pickup = new Pickup(UUID.randomUUID(), (CompoundTag) PortItemStacks.save(stack, player.level().registryAccess()), false, stack.getCount(), stats);
        var care = animal.care();
        var after = new LivestockCare(care.age(), care.ownedDays(), Math.min(1000, care.friendship() + 5),
                care.happiness(), care.fullness(), care.daysSinceLay(), care.quality(), care.petted(), care.autoPetted());
        data.put(animal.produce("").withCare(animal.settledDay(), after));
        return commit(player, data, List.of(pickup), () -> data.put(animal));
    }

    private boolean commit(ServerPlayer player, LivestockWorldData data, List<Pickup> additions, Runnable rollback) {
        var queue = pending.computeIfAbsent(player.getUUID(), ignored -> new ArrayList<>());
        int start = queue.size();
        queue.addAll(additions);
        try {
            data.checkpoint(player.server);
        } catch (RuntimeException failure) {
            queue.subList(start, queue.size()).clear();
            if (queue.isEmpty()) pending.remove(player.getUUID());
            rollback.run();
            if (!(failure instanceof UncheckedIOException)) throw failure;
            retryAt = player.server.getTickCount() + 100L;
            StardewCraft.LOGGER.error("Could not reserve {} animal products for {}", additions.size(), player.getUUID(), failure);
            LivestockService.message(player, "pickup_failed");
            return false;
        }
        deliver(player);
        return true;
    }

    private static UUID receipt(CompoundTag persistent) {
        var saved = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        return saved.hasUUID(RECEIPT) ? saved.getUUID(RECEIPT) : null;
    }

    // A missing marker predates the retained prefix. Never infer delivery from
    // the current number of eggs: the player may already have used or sold them.
    private static int applied(ArrayList<Pickup> queue, UUID marker) {
        for (int i = queue.size() - 1; i >= 0; i--) if (queue.get(i).id().equals(marker)) return i + 1;
        return 0;
    }

    boolean deliver(ServerPlayer player) {
        var queue = pending.get(player.getUUID());
        if (queue == null) return true;
        var persistent = player.getPersistentData();
        int delivered = applied(queue, receipt(persistent));
        while (delivered < queue.size()) {
            var pickup = queue.get(delivered);
            var stack = PortItemStacks.parseOptional(player.level().registryAccess(), pickup.stack());
            if (!LivestockProducts.deliver(player, stack)) break;
            var saved = persistent.getCompound(Player.PERSISTED_NBT_TAG);
            saved.putUUID(RECEIPT, pickup.id());
            persistent.put(Player.PERSISTED_NBT_TAG, saved);
            delivered++;
        }
        var stats = PlayerDataManager.getPlayerData(player);
        for (int i = applied(queue, stats.lastFloorPickup()); i < delivered; i++) {
            var pickup = queue.get(i);
            if (!pickup.truffle()) stats.recordAnimalProductsCollected(pickup.count());
            if (pickup.toolStats() != null) {
                for (String stat : pickup.toolStats()) PlayerStardewDataAPI.incrementStat(player, stat, pickup.count());
                PlayerStardewDataAPI.addExperience(player, SkillType.FARMING, 5);
            } else {
                PlayerStardewDataAPI.addExperience(player, pickup.truffle() ? SkillType.FORAGING : SkillType.FARMING,
                        (pickup.truffle() ? 7 : 5) * pickup.count());
            }
            stats.lastFloorPickup(pickup.id());
        }
        return delivered == queue.size();
    }

    void tick(MinecraftServer server, LivestockWorldData data) {
        if (pending.isEmpty()) return;
        boolean checkSave = server.getTickCount() % 1200 == 0;
        for (var player : server.getPlayerList().getPlayers()) recover(player, data, checkSave);
    }

    boolean recover(ServerPlayer player, LivestockWorldData data, boolean checkSave) {
        var queue = pending.get(player.getUUID());
        if (queue == null) return true;
        if (!deliver(player)) return false;
        if (!checkSave) return true;
        try {
            int saved = applied(queue, savedInventoryReceipt(player));
            if (saved == 0) return true;
            PlayerDataManager.get().checkpointStats(player.server);
            queue.subList(0, saved).clear();
            if (queue.isEmpty()) pending.remove(player.getUUID());
            data.setDirty();
        } catch (IOException | UncheckedIOException failure) {
            StardewCraft.LOGGER.warn("Keeping animal pickup receipts for {}", player.getUUID(), failure);
        }
        return true;
    }

    // Match PlayerList.load. Saving playerdata alone does not update the host
    // inventory embedded in level.dat. Wait for normal saves instead of forcing
    // a whole-world save on every touch.
    private static UUID savedInventoryReceipt(ServerPlayer player) throws IOException {
        var server = player.server;
        if (server.isSingleplayerOwner(player.getGameProfile())) {
            var path = server.getWorldPath(LevelResource.LEVEL_DATA_FILE);
            if (!Files.exists(path)) return null;
            var world = NbtIo.readCompressed(path.toFile()).getCompound("Data");
            return receipt(world.getCompound("Player").getCompound("ForgeData"));
        }
        var path = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getUUID() + ".dat");
        if (!Files.exists(path)) return null;
        return receipt(NbtIo.readCompressed(path.toFile()).getCompound("ForgeData"));
    }
}
