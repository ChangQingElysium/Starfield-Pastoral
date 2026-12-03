package com.stardew.craft.farm;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.port.PortEntities;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import com.stardew.craft.lostandfound.LostAndFoundData;
import com.stardew.craft.player.PlayerDataManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class WorldRewardSearch {
    private static final Map<WorldRewardStorage.Place, LevelChunk> loaded = new HashMap<>();
    private static final Set<UUID> pending = new HashSet<>();
    private static WorldRewardStorage index = new WorldRewardStorage();
    private static CompletableFuture<WorldRewardStorage> reading;
    private static boolean ready;

    @SubscribeEvent static void stopped(ServerStoppedEvent event) {
        loaded.clear();
        pending.clear();
        index = new WorldRewardStorage();
        reading = null;
        ready = false;
    }

    @SubscribeEvent static void load(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk)
            loaded.put(new WorldRewardStorage.Place(level.dimension(), chunk.getPos()), chunk);
    }

    @SubscribeEvent static void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var place = new WorldRewardStorage.Place(level.dimension(), chunk.getPos());
        var held = chunkItems(level, chunk);
        update(index.chunks, place, held, held.any());
        loaded.remove(place, chunk);
    }

    @SubscribeEvent static void saved(ChunkDataEvent.Save event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var place = new WorldRewardStorage.Place(level.dimension(), event.getChunk().getPos());
        var held = StoredWorldRewards.chunk(event.getData());
        level.getServer().execute(() -> update(index.chunks, place, held, held.any()));
    }

    @SubscribeEvent static void leave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getEntity() instanceof ServerPlayer) return;
        var entity = event.getEntity();
        var reason = entity.getRemovalReason();
        var held = new StoredWorldRewards();
        if (reason == null || !reason.shouldDestroy()) held.stacks(entity.saveWithoutId(new CompoundTag()));
        var place = new WorldRewardStorage.Place(level.dimension(), entity.chunkPosition());
        update(index.entities, entity.getUUID(), new WorldRewardStorage.Held(place, held), held.any());
    }

    @SubscribeEvent static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var held = WorldRewardStorage.playerItems(player.saveWithoutId(new CompoundTag()));
            update(index.players, player.getUUID(), held, held.any());
        }
    }

    // While the cold snapshot is running, an empty newer observation must supersede an older disk entry.
    private static <K,V> void update(Map<K,V> map, K key, V value, boolean occupied) {
        if (occupied || reading != null && !ready) map.put(key, value);
        else map.remove(key);
    }

    private static StoredWorldRewards chunkItems(ServerLevel level, LevelChunk chunk) {
        var held = new StoredWorldRewards();
        for (var pos : chunk.getBlockEntitiesPos()) {
            var tag = chunk.getBlockEntityNbtForSaving(pos);
            if (tag != null) held.blockEntity(tag, chunk.getBlockState(pos).is(com.stardew.craft.block.ModBlocks.STATUE_OF_PERFECTION.get()));
        }
        return held;
    }

    static void request(ServerPlayer player, FarmInstance farm) {
        var server = player.server;
        if (ready) {
            awardIfAbsent(player, farm);
            return;
        }
        if (!pending.add(player.getUUID())) return;
        prepare(server);
        var scan = reading;
        scan.thenAcceptAsync(cold -> {
            if (reading != scan) return;
            if (server.getPlayerList().getPlayer(player.getUUID()) == player && !player.isSpectator() && player.isAlive()
                    && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                    && FarmInstanceRegistry.get(server).getFarmForPlayer(player.getUUID()) == farm
                    && farm.grandpaCandles() == 4 && PortEntities.canInteractWithBlock(player, GrandpaShrine.site(farm), 1))
                awardIfAbsent(player, farm);
        }, server).whenCompleteAsync((unused, failure) -> pending.remove(player.getUUID()), server);
    }

    /** Resolves on the server thread after the first disk scan. A failed scan never authorizes a replacement. */
    public static java.util.concurrent.CompletionStage<?> prepare(MinecraftServer server) {
        if (reading != null) return reading;

        Path root = server.getWorldPath(LevelResource.ROOT);
        var levels = new HashMap<ResourceKey<Level>, Path>();
        for (var key : server.levelKeys()) levels.put(key, DimensionType.getStorageFolder(key, root));
        var scan = CompletableFuture.supplyAsync(() -> {
            try { return WorldRewardStorage.read(levels, root.resolve("playerdata")); }
            catch (IOException e) { throw new UncheckedIOException(e); }
        }, Util.ioPool());
        reading = scan.thenApplyAsync(cold -> {
            cold.chunks.putAll(index.chunks);
            cold.entities.putAll(index.entities);
            cold.players.putAll(index.players);
            cold.chunks.values().removeIf(value -> !value.any());
            cold.entities.values().removeIf(value -> !value.items().any());
            cold.players.values().removeIf(value -> !value.any());
            index = cold;
            ready = true;
            return cold;
        }, server);
        var result = reading;
        result.whenCompleteAsync((unused, failure) -> {
            if (failure != null && reading == result) {
                reading = null;
                StardewCraft.LOGGER.error("Could not read the world item index for the shrine and old mariner", failure);
            }
        }, server);
        return result;
    }

    static void awardIfAbsent(ServerPlayer player, FarmInstance farm) {
        if (!exists(player, farm)) GrandpaShrine.giveStatue(player, farm);
    }

    private static UUID farmAt(MinecraftServer server, WorldRewardStorage.Place place) {
        var pos = place.chunk().getWorldPosition();
        if (place.level() == IslandInstanceSlots.DIMENSION) return IslandInstanceSlots.get(server).owner(pos).orElse(null);
        if (place.level() != ModDimensions.STARDEW_VALLEY) return null;
        var farms = FarmInstanceRegistry.get(server);
        var owner = farms.getOwnerAt(pos);
        var farm = owner == null ? null : farms.getFarm(owner);
        return farm == null ? null : farm.getInstanceId();
    }

    private static UUID playerFarm(MinecraftServer server, UUID id) {
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(id);
        return farm == null ? null : farm.getInstanceId();
    }

    private static boolean storedRows(ServerPlayer reader, UUID farm, CompoundTag data, String list, String ownerKey) {
        for (var entry : data.getList(list, Tag.TAG_COMPOUND)) {
            var row = (CompoundTag)entry;
            var held = new StoredWorldRewards();
            held.stacks(row);
            if (held.any() && held.matches(farm, playerFarm(reader.server, row.getUUID(ownerKey)))) return true;
        }
        return false;
    }

    private static boolean inFarmStorage(ServerPlayer reader, UUID id) {
        var server = reader.server;
        var registry = reader.level().registryAccess();
        var junimo = com.stardew.craft.inventory.JunimoChestData.get(server).save(new CompoundTag());
        if (storedRows(reader, id, junimo, "Farms", "Owner")) return true;
        var shop = com.stardew.craft.shop.ShopPendingPickupData.get(server).save(new CompoundTag());
        if (storedRows(reader, id, shop, "Players", "Player")) return true;
        var recovery = com.stardew.craft.player.PassOutRecoveryData.get(server).save(new CompoundTag());
        if (storedRows(reader, id, recovery, "Entries", "Player")) return true;
        java.util.function.BiPredicate<UUID, net.minecraft.world.item.ItemStack> matches = (farm, stack) -> {
            var held = new StoredWorldRewards();
            held.stacks(PortItemStacks.saveOptional(stack, registry));
            return held.matches(id, farm);
        };
        if (com.stardew.craft.auction.AuctionWorldData.get().anyHeldItem(
                (owner, stack) -> matches.test(playerFarm(server, owner), stack))) return true;
        return com.stardew.craft.specialorder.SpecialOrderWorldData.anyDeposit(reader.serverLevel(), matches);
    }

    static boolean exists(ServerPlayer reader, FarmInstance farm) {
        return findStoredReward(reader, farm.getInstanceId());
    }

    public static boolean pendantExists(ServerPlayer reader) {
        if (!ready) throw new IllegalStateException("World item index has not finished loading");
        return findStoredReward(reader, null);
    }

    private static boolean findStoredReward(ServerPlayer reader, @javax.annotation.Nullable UUID id) {
        var server = reader.server;
        for (var e : index.chunks.entrySet())
            if (!loaded.containsKey(e.getKey()) && e.getValue().matches(id, farmAt(server, e.getKey()))) return true;
        var online = new HashSet<>(server.getPlayerList().getPlayers());
        online.add(reader);
        var live = new HashSet<UUID>();
        for (var player : online) {
            live.add(player.getUUID());
            var held = WorldRewardStorage.playerItems(player.saveWithoutId(new CompoundTag()));
            held.stacks(PortItemStacks.saveOptional(player.containerMenu.getCarried(), player.level().registryAccess()));
            for (var slot : player.containerMenu.slots) {
                if (slot.container != player.getInventory() && slot.hasItem())
                    held.stacks(PortItemStacks.saveOptional(slot.getItem(), player.level().registryAccess()));
            }
            if (held.matches(id, playerFarm(server, player.getUUID()))) return true;
        }
        for (var e : index.players.entrySet())
            if (!live.contains(e.getKey()) && e.getValue().matches(id, playerFarm(server, e.getKey()))) return true;
        for (var e : PlayerDataManager.get().getAllPlayerData().entrySet()) {
            var held = new StoredWorldRewards();
            held.stacks(PortItemStacks.saveOptional(e.getValue().getMarlonRecoveredItem(), reader.level().registryAccess()));
            for (var stack : e.getValue().getItemsLostLastDeath()) held.stacks(PortItemStacks.saveOptional(stack, reader.level().registryAccess()));
            if (held.matches(id, playerFarm(server, e.getKey()))) return true;
        }
        if (inFarmStorage(reader, id)) return true;
        var returns = LostAndFoundData.get(reader.serverLevel()).save(new CompoundTag());
        var teams = returns.getCompound("Farms");
        for (var key : teams.getAllKeys()) {
            var held = new StoredWorldRewards();
            held.stacks(teams.get(key));
            if (held.matches(id, playerFarm(server, UUID.fromString(key)))) return true;
        }
        for (var tag : returns.getList("Granges", Tag.TAG_COMPOUND)) {
            var held = new StoredWorldRewards();
            held.stacks(tag);
            if (held.matches(id, playerFarm(server, ((CompoundTag)tag).getUUID("Farm")))) return true;
        }
        for (var e : loaded.entrySet()) {
            var level = server.getLevel(e.getKey().level());
            if (level == null) continue;
            var held = chunkItems(level, e.getValue());
            if (held.any() && held.matches(id, farmAt(server, e.getKey()))) return true;
        }
        for (var level : server.getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof ServerPlayer) continue;
                live.add(entity.getUUID());
                var held = new StoredWorldRewards();
                held.stacks(entity.saveWithoutId(new CompoundTag()));
                if (held.any() && held.matches(id, farmAt(server, new WorldRewardStorage.Place(level.dimension(), entity.chunkPosition())))) return true;
            }
        }
        for (var e : index.entities.entrySet())
            if (!live.contains(e.getKey()) && e.getValue().items().matches(id, farmAt(server, e.getValue().place()))) return true;
        return false;
    }
}
