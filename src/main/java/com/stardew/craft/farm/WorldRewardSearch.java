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
import net.minecraft.core.BlockPos;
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
    @FunctionalInterface
    private interface Match {
        boolean test(StoredWorldRewards items, UUID custody);

        default boolean world(StoredWorldRewards items, MinecraftServer server, WorldRewardStorage.Place place) {
            return test(items, farmAt(server, place.level(), place.chunk().getWorldPosition()));
        }
    }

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
        if (reason == null || !reason.shouldDestroy()) {
            held.stacks(entity.saveWithoutId(new CompoundTag()));
            held.locateRarecrows(entity.blockPosition(), held.rarecrows());
        }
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
            if (tag != null) held.blockEntity(tag, net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(chunk.getBlockState(pos).getBlock()).toString());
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

    private static UUID farmAt(MinecraftServer server, ResourceKey<Level> level, BlockPos pos) {
        if (level == IslandInstanceSlots.DIMENSION) return IslandInstanceSlots.get(server).owner(pos).orElse(null);
        if (level != ModDimensions.STARDEW_VALLEY) return null;
        var farms = FarmInstanceRegistry.get(server);
        var owner = farms.getOwnerAt(pos);
        var farm = owner == null ? null : farms.getFarm(owner);
        return farm == null ? null : farm.getInstanceId();
    }

    private static UUID rarecrowFarmAt(MinecraftServer server, ResourceKey<Level> dimension, BlockPos pos) {
        if (dimension == ModDimensions.STARDEW_VALLEY && com.stardew.craft.interior.FarmCaveRuntime.isCaveRegion(pos)) {
            var farm = com.stardew.craft.interior.FarmCaveRuntime.farmAt(server.getLevel(dimension), pos);
            if (farm != null) return farm.getInstanceId();
        }
        UUID farm = farmAt(server, dimension, pos);
        if (farm != null) return farm;
        // An unassigned public location is unambiguous only in a world with a single farm.
        var farms = FarmInstanceRegistry.get(server).getAllFarms();
        return farms.size() == 1 ? farms.iterator().next().getInstanceId() : null;
    }

    private static boolean touchesFarm(MinecraftServer server, WorldRewardStorage.Place place, UUID farm) {
        var pos = place.chunk().getWorldPosition();
        if (place.level() == ModDimensions.STARDEW_VALLEY) {
            var caves = com.stardew.craft.interior.FarmCaveLayout.BASE;
            if (place.chunk().x == (caves.getX() >> 4) && place.chunk().z >= (caves.getZ() >> 4)) return true;
        }
        for (int x = 0; x <= 15; x += 15) {
            for (int z = 0; z <= 15; z += 15) {
                if (farm.equals(rarecrowFarmAt(server, place.level(), pos.offset(x, 0, z)))) return true;
            }
        }
        return false;
    }

    private static UUID playerFarm(MinecraftServer server, UUID id) {
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(id);
        return farm == null ? null : farm.getInstanceId();
    }

    private static boolean storedRows(ServerPlayer reader, Match match, CompoundTag data, String list, String ownerKey) {
        for (var entry : data.getList(list, Tag.TAG_COMPOUND)) {
            var row = (CompoundTag)entry;
            var held = new StoredWorldRewards();
            held.stacks(row);
            if (held.any() && match.test(held, playerFarm(reader.server, row.getUUID(ownerKey)))) return true;
        }
        return false;
    }

    private static boolean inFarmStorage(ServerPlayer reader, Match match) {
        var server = reader.server;
        var registry = reader.level().registryAccess();
        var junimo = com.stardew.craft.inventory.JunimoChestData.get(server).save(new CompoundTag());
        if (storedRows(reader, match, junimo, "Farms", "Owner")) return true;
        var shop = com.stardew.craft.shop.ShopPendingPickupData.get(server).save(new CompoundTag());
        if (storedRows(reader, match, shop, "Players", "Player")) return true;
        var recovery = com.stardew.craft.player.PassOutRecoveryData.get(server).save(new CompoundTag());
        if (storedRows(reader, match, recovery, "Entries", "Player")) return true;
        java.util.function.BiPredicate<UUID, net.minecraft.world.item.ItemStack> matches = (farm, stack) -> {
            var held = new StoredWorldRewards();
            held.stacks(PortItemStacks.saveOptional(stack, registry));
            return match.test(held, farm);
        };
        if (com.stardew.craft.auction.AuctionWorldData.get().anyHeldItem(
                (owner, stack) -> matches.test(playerFarm(server, owner), stack))) return true;
        return com.stardew.craft.specialorder.SpecialOrderWorldData.anyDeposit(reader.serverLevel(), matches);
    }

    static boolean exists(ServerPlayer reader, FarmInstance farm) {
        return findStoredReward(reader, (held, custody) -> held.matches(farm.getInstanceId(), custody), null);
    }

    public static boolean pendantExists(ServerPlayer reader) {
        if (!ready) throw new IllegalStateException("World item index has not finished loading");
        return findStoredReward(reader, (held, custody) -> held.hasPendant(), null);
    }

    static boolean hasRarecrowCollection(ServerPlayer reader, FarmInstance farm) {
        class Collection implements Match {
            private int found;
            @Override public boolean test(StoredWorldRewards items, UUID custody) {
                if (farm.getInstanceId().equals(custody)) found |= items.rarecrows();
                return found == 0xff;
            }
            @Override public boolean world(StoredWorldRewards items, MinecraftServer server, WorldRewardStorage.Place place) {
                for (var entry : items.rarecrowLocations().entrySet()) {
                    if (farm.getInstanceId().equals(rarecrowFarmAt(server, place.level(), entry.getKey()))) found |= entry.getValue();
                }
                return found == 0xff;
            }
        }
        return findStoredReward(reader, new Collection(), farm.getInstanceId());
    }

    private static boolean findStoredReward(ServerPlayer reader, Match match, @javax.annotation.Nullable UUID onlyFarm) {
        var server = reader.server;
        for (var e : index.chunks.entrySet())
            if (!loaded.containsKey(e.getKey()) && match.world(e.getValue(), server, e.getKey())) return true;
        var online = new HashSet<>(server.getPlayerList().getPlayers());
        online.add(reader);
        var live = new HashSet<UUID>();
        for (var player : online) {
            live.add(player.getUUID());
            var playerOwner = playerFarm(server, player.getUUID());
            if (onlyFarm != null && !onlyFarm.equals(playerOwner)) continue;
            var held = WorldRewardStorage.playerItems(player.saveWithoutId(new CompoundTag()));
            held.stacks(PortItemStacks.saveOptional(player.containerMenu.getCarried(), player.level().registryAccess()));
            // A visiting farmer can open someone else's chest. Inspect its contents at its world location.
            if (onlyFarm == null) for (var slot : player.containerMenu.slots) {
                if (slot.container != player.getInventory() && slot.hasItem())
                    held.stacks(PortItemStacks.saveOptional(slot.getItem(), player.level().registryAccess()));
            }
            if (match.test(held, playerOwner)) return true;
        }
        for (var e : index.players.entrySet())
            if (!live.contains(e.getKey()) && match.test(e.getValue(), playerFarm(server, e.getKey()))) return true;
        for (var e : PlayerDataManager.get().getAllPlayerData().entrySet()) {
            var held = new StoredWorldRewards();
            held.stacks(PortItemStacks.saveOptional(e.getValue().getMarlonRecoveredItem(), reader.level().registryAccess()));
            for (var stack : e.getValue().getItemsLostLastDeath()) held.stacks(PortItemStacks.saveOptional(stack, reader.level().registryAccess()));
            if (match.test(held, playerFarm(server, e.getKey()))) return true;
        }
        if (inFarmStorage(reader, match)) return true;
        var returns = LostAndFoundData.get(reader.serverLevel()).save(new CompoundTag());
        var teams = returns.getCompound("Farms");
        for (var key : teams.getAllKeys()) {
            var held = new StoredWorldRewards();
            held.stacks(teams.get(key));
            if (match.test(held, playerFarm(server, UUID.fromString(key)))) return true;
        }
        for (var tag : returns.getList("Granges", Tag.TAG_COMPOUND)) {
            var held = new StoredWorldRewards();
            held.stacks(tag);
            if (match.test(held, playerFarm(server, ((CompoundTag)tag).getUUID("Farm")))) return true;
        }
        for (var e : loaded.entrySet()) {
            var key = e.getKey();
            if (onlyFarm != null && !touchesFarm(server, key, onlyFarm)) continue;
            var level = server.getLevel(key.level());
            if (level == null) continue;
            var held = chunkItems(level, e.getValue());
            if (held.any() && match.world(held, server, key)) return true;
        }
        for (var level : server.getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                if (entity instanceof ServerPlayer) continue;
                live.add(entity.getUUID());
                UUID custody = onlyFarm == null
                        ? farmAt(server, level.dimension(), entity.chunkPosition().getWorldPosition())
                        : rarecrowFarmAt(server, level.dimension(), entity.blockPosition());
                if (onlyFarm != null && !onlyFarm.equals(custody)) continue;
                var held = new StoredWorldRewards();
                held.stacks(entity.saveWithoutId(new CompoundTag()));
                if (held.any() && match.test(held, custody)) return true;
            }
        }
        for (var e : index.entities.entrySet())
            if (!live.contains(e.getKey()) && match.world(e.getValue().items(), server, e.getValue().place())) return true;
        return false;
    }
}
