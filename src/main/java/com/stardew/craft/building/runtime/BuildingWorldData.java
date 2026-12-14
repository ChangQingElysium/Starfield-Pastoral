package com.stardew.craft.building.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.CabinRoom;
import com.stardew.craft.farm.SlimeHutchRoom;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/** New building storage. Use BuildingService for player requests and importLegacy for saved residences. */
public final class BuildingWorldData extends SavedData {
    private static final String DATA_NAME = "stardew_buildings";

    public void checkpoint(MinecraftServer server) {
        com.stardew.craft.util.SavedDataCheckpoint.write(server, DATA_NAME, this);
    }

    private static final int FORMAT = 1;
    private static final Map<MinecraftServer, BuildingWorldData> LIVE = new java.util.WeakHashMap<>();
    public static BuildingWorldData peek(MinecraftServer server) { return LIVE.get(server); }
    public static void unload(MinecraftServer server) { LIVE.remove(server); }
    private FarmhouseUpgrades farmhouses;
    private com.stardew.craft.animal.runtime.LivestockWorldData livestock;
    public boolean pendingLivestock(UUID home) { return livestock != null && livestock.pendingHome(home); }
    private final Map<UUID, MainFarmhouse> mainHouses = new HashMap<>();

    private final Map<UUID, BuildingRecord> buildings = new LinkedHashMap<>();
    private final Map<UUID, java.util.LinkedHashSet<UUID>> cabinsByFarm = new HashMap<>();
    public List<BuildingRecord> cabins(UUID farmId) {
        var ids = cabinsByFarm.get(farmId);
        return ids == null ? List.of() : ids.stream().map(buildings::get).toList();
    }
    private final Map<UUID, CabinRoom> cabinRooms = new LinkedHashMap<>();
    private final Set<UUID> unfinishedCabins = new java.util.HashSet<>();
    private final Map<UUID, SlimeHutchRoom> hutches = new LinkedHashMap<>();
    private int nextHutchSlot;
    private final Map<UUID, CompoundTag> coveredGround = new HashMap<>();

    CompoundTag ground(UUID id) { return coveredGround.get(id); }

    void rememberGround(UUID id, CompoundTag ground) {
        coveredGround.put(id, ground);
        setDirty();
    }

    public SlimeHutchRoom hutch(UUID id) { return hutches.get(id); }

    public SlimeHutchRoom hutchAt(BlockPos pos) {
        if (pos.getY() > -16) return null;
        for (var room : hutches.values()) if (room.bounds().contains(pos)) return room;
        return null;
    }

    public List<SlimeHutchRoom> hutches(UUID farm) {
        return hutches.values().stream().filter(room -> buildings.get(room.id()).farmId().equals(farm)).toList();
    }

    public SlimeHutchRoom reserveHutch(UUID id, BlockPos origin) {
        if (hutches.containsKey(id)) throw new IllegalStateException("Duplicate hutch room");
        var room = new SlimeHutchRoom(id, nextHutchSlot++, origin, 0, com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay(), 0);
        hutches.put(id, room);
        setDirty();
        return room;
    }

    public List<SlimeHutchRoom> hutches() { return List.copyOf(hutches.values()); }

    public void updateHutchDay(UUID id, int day, int matings) {
        var room = hutches.get(id);
        hutches.put(id, new SlimeHutchRoom(id, room.slot(), room.origin(), room.version(), day, matings));
        setDirty();
    }

    public void finishHutch(UUID id) {
        var room = hutches.get(id);
        hutches.put(id, new SlimeHutchRoom(id, room.slot(), room.origin(), SlimeHutchRoom.CURRENT_VERSION, room.lastDay(), room.matings()));
        setDirty();
    }

    private int nextCabinSlot;
    public boolean cabinUnfinished(UUID id) { return unfinishedCabins.contains(id); }
    public void finishCabinRoom(UUID id) { if (unfinishedCabins.remove(id)) setDirty(); }
    private final Set<UUID> oldNurseryBeds = new java.util.HashSet<>();
    public boolean cabinNeedsNurseryBeds(UUID id) { return oldNurseryBeds.contains(id); }
    public void finishNurseryBeds(UUID id) { if (oldNurseryBeds.remove(id)) setDirty(); }
    private final Set<UUID> oldDiningFixtures = new java.util.HashSet<>();
    public boolean cabinNeedsDiningRepair(UUID id) { return oldDiningFixtures.contains(id); }
    public void finishDiningRepair(UUID id) { if (oldDiningFixtures.remove(id)) setDirty(); }
    public CabinRoom cabinRoom(UUID id) { return cabinRooms.get(id); }
    public record CabinUpgrade(UUID buyer, int day, int nights) {}
    private final Map<UUID, CabinUpgrade> cabinUpgrades = new LinkedHashMap<>();
    public Map<UUID, CabinUpgrade> cabinUpgrades() { return Map.copyOf(cabinUpgrades); }
    public int cabinNightsLeft(UUID id) {
        var order = cabinUpgrades.get(id);
        return order == null ? -1 : order.nights();
    }
    public boolean upgradingCabin(UUID id) { return cabinUpgrades.containsKey(id); }
    public void startCabinUpgrade(UUID id, UUID buyer, int day) {
        var room = cabinRooms.get(id);
        if (room == null || room.tier() >= 3 || !buyer.equals(cabinResident(id)) || upgradingCabin(id))
            throw new IllegalStateException("Invalid cabin upgrade " + id);
        cabinUpgrades.put(id, new CabinUpgrade(buyer,day,3));
        setDirty();
    }
    public void countCabinNight(UUID id, int day, boolean present) {
        var order = cabinUpgrades.get(id);
        if (order == null || day <= order.day() || order.nights() == 0) return;
        // This project allows leaving a farm without deleting the player. Finish a paid job on the
        // original building if its resident leaves, even if the former resident never logs in again.
        boolean worked = present || !order.buyer().equals(cabinResident(id));
        cabinUpgrades.put(id,new CabinUpgrade(order.buyer(),day,order.nights() - (worked ? 1 : 0)));
        setDirty();
    }
    public void finishCabinUpgrade(UUID id, int tier) {
        cabinUpgrades.remove(id);
        var previous = java.util.Objects.requireNonNull(cabinRooms.get(id));
        cabinRooms.put(id, previous.withTier(tier));
        setDirty();
    }
    public void finishCabinRenovation(UUID id, int flags, int paid) {
        cabinRooms.put(id,java.util.Objects.requireNonNull(cabinRooms.get(id)).renovated(flags,paid));
        setDirty();
    }

    // Room slots are permanent even when the house or its resident moves.
    private final Map<Integer,CompoundTag> cabinDecor = new HashMap<>();
    public String cabinDecoration(CabinRoom room, String key) {
        var decor = cabinDecor.get(room.slot());
        return decor == null ? "" : decor.getString(key);
    }
    public void rememberCabinDecoration(CabinRoom room, String key, String value) {
        cabinDecor.computeIfAbsent(room.slot(), ignored -> new CompoundTag()).putString(key,value);
        setDirty();
    }

    public void setCabinSpouseRoom(UUID id,String spouse,boolean open) {
        var room = java.util.Objects.requireNonNull(cabinRooms.get(id));
        cabinRooms.put(id,new CabinRoom(room.slot(),room.origin(),room.tier(),room.flags(),room.paid(),spouse,open));
        setDirty();
    }

    public long[] takenCabinFurniture(CabinRoom room,String spouse) {
        var decor = cabinDecor.get(room.slot());
        return decor == null ? new long[0] : decor.getLongArray("SpouseFurniture_"+spouse);
    }
    public void rememberCabinFurniture(CabinRoom room,String spouse,long[] removed) {
        cabinDecor.computeIfAbsent(room.slot(),unused -> new CompoundTag()).putLongArray("SpouseFurniture_"+spouse,removed);
        setDirty();
    }

    public int nextCabinSlot() { return nextCabinSlot; }
    public void registerCabinRoom(UUID id, CabinRoom room) {
        if (room.slot() != nextCabinSlot || cabinRooms.containsKey(id)) throw new IllegalStateException("Duplicate cabin room");
        cabinRooms.put(id, room);
        unfinishedCabins.add(id);
        nextCabinSlot++;
        setDirty();
    }
    public CabinRoom cabinRoomAt(BlockPos pos) {
        if (pos.getY() < -57 || pos.getY() > -13) return null;
        for (var room : cabinRooms.values()) if (room.bounds().contains(pos)) return room;
        return null;
    }

    private final Map<UUID, UUID> cabinResidents = new HashMap<>();
    // Kept after demolition/farm deletion, so an archived legacy residence cannot return.
    private final Map<String, UUID> legacyImports = new LinkedHashMap<>();
    public synchronized UUID legacyImport(String sourceId) { return legacyImports.get(sourceId); }

    /** Migration only: retains a paid tier without replaying construction or replacing world blocks. */
    public synchronized Result importLegacy(String sourceId, BuildingRecord candidate) {
        if (legacyImports.containsKey(sourceId)) return Result.SUCCESS;
        if (candidate.mode() != BuildingRecord.Mode.SELF_BUILT
                || candidate.phase() != BuildingRecord.Phase.READY && candidate.phase() != BuildingRecord.Phase.MISSING) return Result.INVALID_STATE;
        for (var existing : buildings.values()) {
            if (existing.dimension().equals(candidate.dimension()) && existing.manager().equals(candidate.manager())
                    && existing.phase() != BuildingRecord.Phase.MISSING) {
                if (!existing.farmId().equals(candidate.farmId()) || !existing.family().equals(candidate.family())) return Result.OVERLAP;
                legacyImports.put(sourceId, existing.id()); setDirty(); return Result.SUCCESS;
            }
        }
        if (buildings.containsKey(candidate.id())) return Result.DUPLICATE_ID;
        if (candidate.phase() != BuildingRecord.Phase.MISSING && conflicting(candidate.dimension(), candidate.claim()) != null) return Result.OVERLAP;
        insert(candidate); legacyImports.put(sourceId, candidate.id()); setDirty(); return Result.SUCCESS;
    }

    /** Migration only: registers an already completed prefab without creating a Robin order. */
    public synchronized Result importCompletedPrefab(String sourceId, BuildingRecord candidate) {
        if (legacyImports.containsKey(sourceId)) return Result.SUCCESS;
        if (candidate.mode() != BuildingRecord.Mode.PREFAB
                || candidate.phase() != BuildingRecord.Phase.READY
                || candidate.residence() != BuildingRecord.Residence.VALID) {
            return Result.INVALID_STATE;
        }
        for (var existing : buildings.values()) {
            if (existing.farmId().equals(candidate.farmId())
                    && existing.family().equals(candidate.family())
                    && existing.anchor().equals(candidate.anchor())
                    && existing.phase() != BuildingRecord.Phase.MISSING) {
                legacyImports.put(sourceId, existing.id());
                setDirty();
                return Result.SUCCESS;
            }
        }
        if (buildings.containsKey(candidate.id())) return Result.DUPLICATE_ID;
        if (conflicting(candidate.dimension(), candidate.claim()) != null) return Result.OVERLAP;
        insert(candidate);
        legacyImports.put(sourceId, candidate.id());
        setDirty();
        return Result.SUCCESS;
    }
    private final Map<UUID, BuildingTransfer> transfers = new HashMap<>();
    public synchronized BuildingTransfer transfer(UUID id) { return transfers.get(id); }
    private final Map<UUID, BuildingMoveLift> moveLifts = new HashMap<>();
    public synchronized BuildingMoveLift moveLift(UUID id) { return moveLifts.get(id); }
    public synchronized boolean hiddenForMove(UUID id) {
        var move = moveLifts.get(id);
        return move != null && move.hidden();
    }
    public synchronized List<BuildingMoveLift> moveLifts() { return List.copyOf(moveLifts.values()); }
    private final Map<UUID, ConstructionOrder> orders = new HashMap<>();
    private final Map<UUID, UUID> permits = new HashMap<>();
    private final Set<Integer> pausedDays = new java.util.HashSet<>();
    private final Set<UUID> purchases = new java.util.HashSet<>();
    // Derived only from records. Dimension buckets keep claims from unrelated worlds independent.
    private final Map<ResourceLocation, Map<UUID, BuildingBounds>> claims = new HashMap<>();
    private final Map<ResourceLocation, Map<Long, Set<UUID>>> claimChunks = new HashMap<>();

    public enum Result { SUCCESS, NOT_FOUND, STALE_REVISION, OVERLAP, DUPLICATE_ID, INVALID_STATE }

    public static BuildingWorldData get(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Building access requires the server thread");
        BuildingWorldData data = server.overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(BuildingWorldData::new, BuildingWorldData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(BuildingWorldData::new, BuildingWorldData::load)), DATA_NAME);
        data.farmhouses = FarmhouseUpgrades.get(server);
        data.livestock = com.stardew.craft.animal.runtime.LivestockWorldData.get(server);
        // Reconcile deletion even if a shutdown saved farms before the building file.
        Set<UUID> liveFarms = FarmInstanceRegistry.get(server).getAllFarms().stream()
                .map(farm -> farm.getInstanceId()).collect(Collectors.toSet());
        data.removeMissingFarms(liveFarms);
        for (var farm : FarmInstanceRegistry.get(server).getAllFarms()) {
            var house = data.mainHouses.get(farm.getInstanceId());
            if (house == null) {
                var valley=server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
                if (valley!=null) farm.identifyLegacyHouse(valley);
                var door = farm.farmhouseFrontDoor();
                if (door == null) continue;
                house = farm.mainHouse()!=null ? farm.mainHouse() : new MainFarmhouse(farm.getInstanceId(), door, com.stardew.craft.farm.FarmhouseInterior.origin(farm));
                data.mainHouses.put(farm.getInstanceId(), house);
                data.setDirty();
            }
            farm.bindMainHouse(house);
        }
        LIVE.put(server, data);
        return data;
    }

    public synchronized BuildingRecord find(UUID id) {
        return buildings.get(id);
    }

    public synchronized List<BuildingRecord> all() {
        return List.copyOf(buildings.values());
    }

    public synchronized UUID occupying(ResourceLocation dimension, BlockPos pos) {
        for (var transfer : transfers.values()) if (transfer.after().dimension().equals(dimension) && transfer.after().claim().contains(pos)) return transfer.after().id();
        long chunk = net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
        for (UUID id : claimChunks.getOrDefault(dimension, Map.of()).getOrDefault(chunk, Set.of())) {
            if (claims.get(dimension).get(id).contains(pos)) return id;
        }
        return null;
    }

    public synchronized UUID conflicting(ResourceLocation dimension, BuildingBounds bounds) { return conflicting(dimension, bounds, null); }
    public synchronized UUID conflicting(ResourceLocation dimension, BuildingBounds bounds, UUID ignored) {
        return conflicting(dimension,bounds,ignored,true);
    }

    public synchronized UUID conflictingCabinUpgrade(ResourceLocation dimension, BuildingBounds bounds, UUID cabin) {
        return conflicting(dimension,bounds,cabin,false);
    }

    private UUID conflicting(ResourceLocation dimension, BuildingBounds bounds, UUID ignored, boolean reserveWings) {
        for (var transfer : transfers.values()) if (!transfer.after().id().equals(ignored) && transfer.after().dimension().equals(dimension)
                && transfer.after().claim().intersects(bounds)) return transfer.after().id();
        if (dimension.equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY.location())) {
            for (var room : hutches.values())
                if (!room.id().equals(ignored) && room.bounds().intersects(bounds)) return room.id();
            for (var entry : cabinRooms.entrySet()) {
                if (entry.getKey().equals(ignored)) continue;
                var room = entry.getValue();
                var occupied = reserveWings ? room.reservation() : room.bounds();
                if (!reserveWings && upgradingCabin(entry.getKey()))
                    occupied = room.withTier(room.tier()+1).bounds();
                if (occupied.intersects(bounds)) return entry.getKey();
            }
            for (var house : mainHouses.values()) {
                if (house.overlaps(bounds)) return house.farmId();
            }
        }
        Set<UUID> checked = new java.util.HashSet<>();
        var chunks = claimChunks.getOrDefault(dimension, Map.of());
        for (int x = bounds.min().getX() >> 4; x <= bounds.maxInclusive().getX() >> 4; x++) {
            for (int z = bounds.min().getZ() >> 4; z <= bounds.maxInclusive().getZ() >> 4; z++) {
                for (UUID id : chunks.getOrDefault(net.minecraft.world.level.ChunkPos.asLong(x, z), Set.of())) {
                    if (!id.equals(ignored) && checked.add(id) && claims.get(dimension).get(id).intersects(bounds)) return id;
                }
            }
        }
        return null;
    }

    private final Map<UUID, ResourceLocation> permitFamilies = new HashMap<>();
    private final Map<UUID, Integer> permitTiers = new HashMap<>();

    public synchronized boolean hasPurchase(UUID requestId) { return purchases.contains(requestId); }

    public synchronized void recordPurchase(UUID requestId, UUID farmId, boolean prefab, ResourceLocation family) {
        if (!purchases.add(requestId)) throw new IllegalStateException("Purchase already processed");
        if (prefab) { permits.put(requestId, farmId); permitFamilies.put(requestId, family); }
        setDirty();
    }

    /** Farmhands share the household slot count in the MC farm registry. */
    public synchronized boolean hasStableSlot(com.stardew.craft.farm.FarmInstance farm, UUID placingPermit) {
        return occupiedSlots(farm, UtilityBuildings.STABLE, placingPermit) < farm.getFarmerCount();
    }

    public synchronized boolean canOrderCabin(com.stardew.craft.farm.FarmInstance farm, UUID actor, int playerLimit, UUID placingPermit) {
        return farm != null && farm.getOwnerUUID().equals(actor)
                && occupiedSlots(farm, UtilityBuildings.CABIN, placingPermit) < playerLimit - 1;
    }

    public synchronized UUID cabinResident(UUID cabinId) {
        return cabinResidents.get(cabinId);
    }

    public synchronized BuildingRecord cabinFor(UUID farmId, UUID resident) {
        for (var entry : cabinResidents.entrySet()) {
            if (!entry.getValue().equals(resident)) continue;
            var cabin = buildings.get(entry.getKey());
            if (cabin != null && cabin.farmId().equals(farmId)) return cabin;
        }
        return null;
    }

    /** Keep existing residents. Assign unclaimed rooms by current location, last sleep, then delivery order. */
    public synchronized void assignCabins(FarmInstance farm, MinecraftServer server) {
        var waiting = new java.util.LinkedHashSet<>(farm.getMembers());
        var vacant = new java.util.ArrayList<BuildingRecord>();
        for (var cabin : cabins(farm.getInstanceId())) {
            UUID resident = cabinResidents.get(cabin.id());
            if (resident != null && waiting.remove(resident)) continue;
            if (cabinResidents.remove(cabin.id()) != null) setDirty();
            if (cabin.phase() == BuildingRecord.Phase.READY && transfer(cabin.id()) == null && moveLift(cabin.id()) == null)
                vacant.add(cabin);
        }
        if (waiting.isEmpty() || vacant.isEmpty()) return;

        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley != null) assignMatchingRooms(waiting,vacant,member -> {
            var player = valley.getPlayerByUUID(member);
            return player == null ? null : player.blockPosition();
        });
        if (!waiting.isEmpty() && !vacant.isEmpty()) {
            var players = PlayerDataManager.get();
            assignMatchingRooms(waiting,vacant,member -> {
                var known = players.getData(member);
                return known == null ? null : known.getLastSleepPointIn(ModDimensions.STARDEW_VALLEY).orElse(null);
            });
        }
        var members = waiting.iterator();
        for (var cabin : vacant) {
            if (!members.hasNext()) break;
            cabinResidents.put(cabin.id(), members.next());
            setDirty();
        }
    }

    private void assignMatchingRooms(Set<UUID> waiting, List<BuildingRecord> vacant,
                                     java.util.function.Function<UUID, BlockPos> position) {
        for (var members = waiting.iterator(); members.hasNext() && !vacant.isEmpty();) {
            UUID member = members.next();
            BlockPos at = position.apply(member);
            if (at == null) continue;
            for (var candidates = vacant.iterator(); candidates.hasNext();) {
                var cabin = candidates.next();
                var room = cabinRoom(cabin.id());
                if (room == null || cabinUnfinished(cabin.id()) || !room.bounds().contains(at)) continue;
                cabinResidents.put(cabin.id(),member);
                setDirty();
                candidates.remove();
                members.remove();
                break;
            }
        }
    }

    private long occupiedSlots(com.stardew.craft.farm.FarmInstance farm, ResourceLocation family, UUID placingPermit) {
        long built = buildings.values().stream().filter(record -> record.farmId().equals(farm.getInstanceId())
                && sameSlotFamily(family,record.family())).count();
        long reserved = permits.entrySet().stream().filter(entry -> entry.getValue().equals(farm.getInstanceId())
                && !entry.getKey().equals(placingPermit) && sameSlotFamily(family,permitFamilies.get(entry.getKey()))).count();
        return built + reserved;
    }

    private static boolean sameSlotFamily(ResourceLocation family, ResourceLocation candidate) {
        return family.equals(candidate) || UtilityBuildings.isCabin(family) && UtilityBuildings.isCabin(candidate);
    }

    public synchronized boolean redeemLegacyCabin(UUID permit, UUID owner, FarmInstanceRegistry farms) {
        var source = permits.get(permit);
        var farm = source == null ? null : farms.getFarmByInstanceId(source);
        if (farm == null || !owner.equals(farm.getOwnerUUID()) || permitTiers.containsKey(permit)) return false;
        var stone = UtilityBuildings.STONE_CABIN;
        if (stone.equals(permitFamilies.get(permit))) return true;
        if (!UtilityBuildings.CABIN.equals(permitFamilies.get(permit))) return false;
        permitFamilies.put(permit, stone);
        setDirty();
        return true;
    }

    public synchronized boolean permits(UUID permit, UUID farmId, ResourceLocation family) {
        return farmId.equals(permits.get(permit)) && family.equals(permitFamilies.get(permit)) && permitTiers.getOrDefault(permit, 0) == 0;
    }

    /**
     * A paid blueprint may be placed on another farm that the same player currently manages.
     * This matters for the debug multi-farm workflow, where the selected farm can change between
     * Robin's shop and the physical placement site. The permit is still family-specific and cannot
     * cross to an unrelated player's farm.
     */
    public synchronized boolean permitsPlacement(UUID permit, UUID targetFarmId, ResourceLocation family,
                                                     UUID actor, FarmInstanceRegistry registry) {
        if (permit == null || targetFarmId == null || actor == null
                || !family.equals(permitFamilies.get(permit)) || permitTiers.getOrDefault(permit, 0) != 0) return false;
        UUID sourceFarmId = permits.get(permit);
        if (UtilityBuildings.isCabin(family)) {
            var target = registry.getFarmByInstanceId(targetFarmId);
            return targetFarmId.equals(sourceFarmId) && target != null && target.getOwnerUUID().equals(actor);
        }
        if (targetFarmId.equals(sourceFarmId)) return true;
        var source = registry.getFarmByInstanceId(sourceFarmId);
        var target = registry.getFarmByInstanceId(targetFarmId);
        return source != null && target != null && source.isFarmer(actor) && target.isFarmer(actor);
    }

    public synchronized void recordUpgradePurchase(UUID requestId, UUID farmId, ResourceLocation family, int tier) {
        if (tier < 2 || tier > PrefabDefinitions.maxTier(family)) throw new IllegalArgumentException("Invalid permit tier");
        recordPurchase(requestId, farmId, true, family); permitTiers.put(requestId, tier); setDirty();
    }
    public synchronized boolean permitsUpgrade(UUID permit, UUID farm, ResourceLocation family, int tier) {
        return permit != null && farm.equals(permits.get(permit)) && family.equals(permitFamilies.get(permit))
                && permitTiers.getOrDefault(permit, 0) == tier;
    }
    public synchronized boolean hasUpgradePermit(UUID farm, ResourceLocation family, int tier) {
        return upgradePermit(farm, family, tier) != null;
    }
    public synchronized UUID upgradePermit(UUID farm, ResourceLocation family, int tier) {
        return permits.keySet().stream().filter(id -> permitsUpgrade(id, farm, family, tier)).findFirst().orElse(null);
    }
    public synchronized Result beginPermittedUpgrade(UUID id, long revision, UUID permit, int tier, int day) {
        var record = buildings.get(id);
        if (record == null || record.tier() + 1 != tier || !permitsUpgrade(permit, record.farmId(), record.family(), tier)) return Result.INVALID_STATE;
        Result result = beginUpgrade(id, revision, day);
        if (result == Result.SUCCESS) { permits.remove(permit); permitFamilies.remove(permit); permitTiers.remove(permit); setDirty(); }
        return result;
    }

    public synchronized ConstructionOrder order(UUID buildingId) { return orders.get(buildingId); }

    /** Returns whether Robin already has unfinished work on this farm. */
    public synchronized boolean hasActiveConstruction(UUID farmId) {
        if (farmId == null) return false;
        if (farmhouses != null && farmhouses.hasOrder(farmId)) return true;
        return buildings.values().stream().anyMatch(record ->
                farmId.equals(record.farmId())
                        && orders.containsKey(record.id())
                        && (record.phase() == BuildingRecord.Phase.CONSTRUCTING
                            || record.phase() == BuildingRecord.Phase.UPGRADING));
    }

    public synchronized Result beginPrefab(BuildingRecord record, UUID permit, int absoluteDay) {
        if (record.mode() != BuildingRecord.Mode.PREFAB || !permits(permit, record.farmId(), record.family())) return Result.INVALID_STATE;
        return beginPrefabValidated(record, permit, absoluteDay);
    }

    public synchronized Result beginPrefab(BuildingRecord record, UUID permit, int absoluteDay,
                                           UUID actor, FarmInstanceRegistry registry) {
        if (record.mode() != BuildingRecord.Mode.PREFAB
                || !permitsPlacement(permit, record.farmId(), record.family(), actor, registry)) return Result.INVALID_STATE;
        return beginPrefabValidated(record, permit, absoluteDay);
    }

    private Result beginPrefabValidated(BuildingRecord record, UUID permit, int absoluteDay) {
        if (hasActiveConstruction(record.farmId())) return Result.INVALID_STATE;
        int days = newConstructionDays(record.family());
        ConstructionOrder order = new ConstructionOrder(days, absoluteDay, days == 0);
        Result result = register(record);
        if (result != Result.SUCCESS) return result;
        buildings.put(record.id(), record.advance(BuildingRecord.Action.START_CONSTRUCTION));
        orders.put(record.id(), order);
        permits.remove(permit); permitFamilies.remove(permit);
        setDirty();
        return Result.SUCCESS;
    }

    /** Original Buildings.json BuildDays: Coop/Barn 3 days, Silo and Fish Pond 2 days. */
    private static int newConstructionDays(net.minecraft.resources.ResourceLocation family) {
        if (UtilityBuildings.isCabin(family)) return 0;
        return UtilityBuildings.SILO.equals(family)
                || UtilityBuildings.prefabOnly(family) ? 2 : 3;
    }

    public synchronized Result beginUpgrade(UUID id, long revision, int absoluteDay) {
        if (pendingLivestock(id)) return Result.INVALID_STATE;
        var record = buildings.get(id);
        if (record == null || transfers.containsKey(id) || moveLifts.containsKey(id) || orders.containsKey(id)) return Result.INVALID_STATE;
        if (hasActiveConstruction(record.farmId())) return Result.INVALID_STATE;
        if (UtilityBuildings.isCabin(record.family()) || record.tier() >= PrefabDefinitions.maxTier(record.family())) return Result.INVALID_STATE;
        var order = new ConstructionOrder(PrefabDefinitions.get(record.family()).tier(record.tier() + 1).upgrade().days(), absoluteDay, false);
        Result result = advance(id, revision, BuildingRecord.Action.START_UPGRADE);
        if (result == Result.SUCCESS) {
            orders.put(id, order);
            setDirty();
        }
        return result;
    }
    public synchronized Result beginTransfer(BuildingTransfer transfer) {
        if (pendingLivestock(transfer.before().id())) return Result.INVALID_STATE;
        var before = buildings.get(transfer.before().id());
        if (before == null || !before.equals(transfer.before()) || transfers.containsKey(before.id())
                || moveLifts.containsKey(before.id())) return Result.STALE_REVISION;
        if (before.phase() != BuildingRecord.Phase.READY && before.phase() != BuildingRecord.Phase.UPGRADING) return Result.INVALID_STATE;
        if (before.phase() == BuildingRecord.Phase.UPGRADING && (orders.get(before.id()) == null || orders.get(before.id()).remainingDays() != 0)) return Result.INVALID_STATE;
        if (conflicting(before.dimension(), transfer.after().claim(), before.id()) != null) return Result.OVERLAP;
        transfers.put(before.id(), transfer); setDirty(); return Result.SUCCESS;
    }

    public synchronized Result beginMoveLift(BuildingMoveLift lift) {
        if (pendingLivestock(lift.before().id())) return Result.INVALID_STATE;
        var before = buildings.get(lift.before().id());
        if (before == null || !before.equals(lift.before())
                || transfers.containsKey(before.id()) || moveLifts.containsKey(before.id())) {
            return Result.STALE_REVISION;
        }
        moveLifts.put(before.id(), lift);
        setDirty();
        return Result.SUCCESS;
    }

    synchronized void markSourceRestored(BuildingMoveLift old) {
        var current = new BuildingMoveLift(old.owner(), old.document(), old.before(), old.preview(), null);
        if (!moveLifts.replace(old.before().id(), old, current)) throw new IllegalStateException("Move changed during recovery");
        setDirty();
    }

    public synchronized Result promoteMoveLift(UUID id, UUID owner, BuildingTransfer transfer) {
        BuildingMoveLift lift = moveLifts.get(id);
        BuildingRecord before = buildings.get(id);
        if (lift == null || !lift.owner().equals(owner) || before == null
                || !before.equals(transfer.before()) || transfers.containsKey(id)) {
            return Result.STALE_REVISION;
        }
        if (conflicting(before.dimension(), transfer.after().claim(), before.id()) != null) {
            return Result.OVERLAP;
        }
        transfers.put(id, transfer);
        moveLifts.remove(id);
        setDirty();
        return Result.SUCCESS;
    }

    public synchronized BuildingMoveLift finishMoveLift(UUID id, UUID owner, UUID document) {
        BuildingMoveLift lift = moveLifts.get(id);
        if (lift == null || !lift.owner().equals(owner) || !lift.document().equals(document)) return null;
        moveLifts.remove(id);
        setDirty();
        return lift;
    }
    public synchronized void finishTransfer(UUID id) {
        BuildingTransfer transfer = transfers.get(id);
        if (transfer == null) throw new IllegalStateException("Missing transfer");
        if (transfer.extras().contains("NextGround"))
            rememberGround(id, transfer.extras().getCompound("NextGround").copy());
        remove(id); insert(transfer.after()); BuildingProtection.clearMasks(); setDirty();
    }

    public synchronized void markScaffold(UUID id) {
        ConstructionOrder order = orders.get(id);
        if (order != null && !order.scaffoldReady()) { orders.put(id, order.withScaffold()); setDirty(); }
    }

    public synchronized void constructionDay(int absoluteDay, boolean workingDay) {
        orders.replaceAll((id, order) -> order.onDay(absoluteDay, workingDay));
        if (!orders.isEmpty()) setDirty();
    }

    public synchronized void constructionThrough(int day, boolean workingToday, java.util.function.IntPredicate calendar) {
        if (!workingToday && pausedDays.add(day)) setDirty();
        orders.replaceAll((id, order) -> {
            ConstructionOrder next = order.through(day, date -> !pausedDays.contains(date) && calendar.test(date));
            if (!next.equals(order)) setDirty(); return next;
        });
    }

    public synchronized Result finishPrefab(UUID id) {
        BuildingRecord record = buildings.get(id);
        ConstructionOrder order = orders.get(id);
        if (record == null || order == null || order.remainingDays() != 0 || !order.scaffoldReady()) return Result.INVALID_STATE;
        Result result = advance(id, record.revision(), BuildingRecord.Action.FINISH_CONSTRUCTION);
        if (result == Result.SUCCESS) orders.remove(id);
        return result;
    }

    public synchronized boolean removeSelfBuilt(UUID id) {
        BuildingRecord record = buildings.get(id);
        if (record == null || record.mode() != BuildingRecord.Mode.SELF_BUILT) return false;
        remove(id); setDirty(); return true;
    }

    /** Claim check and record insertion are one operation; previews confer no reservation. */
    public synchronized Result register(BuildingRecord record) {
        if (buildings.containsKey(record.id())) return Result.DUPLICATE_ID;
        if (record.phase() != BuildingRecord.Phase.WAITING || record.tier() != 1
                || record.residence() != BuildingRecord.Residence.UNCHECKED || record.revision() != 0) {
            return Result.INVALID_STATE;
        }
        if (conflicting(record.dimension(), record.claim()) != null) return Result.OVERLAP;
        insert(record);
        setDirty();
        return Result.SUCCESS;
    }

    /** Server order runner only: elapsed days and world placement are verified by that runner. */
    public synchronized Result advance(UUID id, long expectedRevision, BuildingRecord.Action action) {
        return update(id, expectedRevision, record -> record.advance(action));
    }

    /** Server residence scanner only; never accept eligibleTier directly from a client packet. */
    public synchronized Result assessResidence(UUID id, long expectedRevision, int eligibleTier) {
        return update(id, expectedRevision, record -> record.assessResidence(eligibleTier));
    }

    public synchronized Result acceptSelf(UUID id, long revision, int eligibleTier) {
        return update(id, revision, record -> record.acceptSelf(eligibleTier));
    }
    /** Finalize the validated silo column, releasing the temporary candidate search envelope. */
    public synchronized Result acceptSelfColumn(UUID id, long revision, BuildingBounds column) {
        var record = buildings.get(id);
        if (record == null) return Result.NOT_FOUND;
        if (record.revision() != revision) return Result.STALE_REVISION;
        if (!UtilityBuildings.supported(record.family()) || record.phase() != BuildingRecord.Phase.WAITING
                || record.mode() != BuildingRecord.Mode.SELF_BUILT || !column.contains(record.manager())
                || !record.claim().contains(column.min()) || !record.claim().contains(column.maxInclusive())
                || column.maxExclusive().getX()-column.min().getX()!=2 || column.maxExclusive().getY()-column.min().getY()!=10
                || column.maxExclusive().getZ()-column.min().getZ()!=2) return Result.INVALID_STATE;
        var accepted = new BuildingRecord(record.id(),record.farmId(),record.farmSlot(),record.family(),record.mode(),record.dimension(),
                record.anchor(),record.manager(),record.facing(),column,BuildingRecord.Phase.READY,1,BuildingRecord.Residence.VALID,revision+1,record.displayName());
        remove(id); insert(accepted); setDirty(); return Result.SUCCESS;
    }
    synchronized boolean advanceHutchManager(BuildingRecord home, BlockPos target) {
        if (!HutchManagerPlacement.legacy(home) || !target.equals(home.manager().relative(home.facing()))) return false;
        return update(home.id(), home.revision(), b -> new BuildingRecord(b.id(), b.farmId(), b.farmSlot(),
                b.family(), b.mode(), b.dimension(), b.anchor(), target, b.facing(), b.claim(), b.phase(),
                b.tier(), b.residence(), b.revision() + 1, b.displayName())) == Result.SUCCESS;
    }

    public synchronized Result rename(UUID id, long revision, String name) {
        return update(id, revision, record -> record.rename(name));
    }
    synchronized void cancelManagerRestore(BuildingRecord missing, BuildingRecord restored) {
        if (!restored.equals(buildings.get(missing.id()))) return;
        remove(missing.id());
        insert(new BuildingRecord(missing.id(), missing.farmId(), missing.farmSlot(), missing.family(), missing.mode(),
                missing.dimension(), missing.anchor(), missing.manager(), missing.facing(), missing.claim(),
                missing.phase(), missing.tier(), missing.residence(), restored.revision() + 1, missing.displayName()));
        setDirty();
    }
    public synchronized void detachSelf(UUID id) {
        var record = buildings.get(id);
        if (record == null || record.mode() != BuildingRecord.Mode.SELF_BUILT || record.phase() == BuildingRecord.Phase.MISSING || transfers.containsKey(id)) return;
        remove(id); insert(record.missing()); setDirty();
    }
    public synchronized Result restoreSelf(BuildingRecord old, BlockPos manager, net.minecraft.core.Direction facing, BuildingBounds claim) {
        if (!old.equals(buildings.get(old.id())) || old.phase() != BuildingRecord.Phase.MISSING) return Result.INVALID_STATE;
        if (conflicting(old.dimension(), claim) != null) return Result.OVERLAP;
        var restored = new BuildingRecord(old.id(), old.farmId(), old.farmSlot(), old.family(), old.mode(), old.dimension(), manager, manager, facing, claim,
                old.residence() == BuildingRecord.Residence.UNCHECKED || UtilityBuildings.supported(old.family()) ? BuildingRecord.Phase.WAITING : BuildingRecord.Phase.READY, old.tier(), BuildingRecord.Residence.INVALID, old.revision() + 1, old.displayName());
        remove(old.id()); insert(restored); setDirty(); return Result.SUCCESS;
    }
    public synchronized void demolish(UUID id) { if (buildings.containsKey(id)) { coveredGround.remove(id); hutches.remove(id); unfinishedCabins.remove(id); oldNurseryBeds.remove(id); oldDiningFixtures.remove(id); cabinUpgrades.remove(id); var room=cabinRooms.remove(id); if (room!=null) cabinDecor.remove(room.slot()); cabinResidents.remove(id); remove(id); setDirty(); } }

    private Result update(UUID id, long expectedRevision, UnaryOperator<BuildingRecord> update) {
        BuildingRecord before = buildings.get(id);
        if (before == null) return Result.NOT_FOUND;
        if (before.revision() != expectedRevision) return Result.STALE_REVISION;
        BuildingRecord after;
        try {
            after = update.apply(before);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return Result.INVALID_STATE;
        }
        var move = moveLifts.get(id);
        if (move != null && !before.equals(after)) {
            if (move.hidden()) return Result.INVALID_STATE;
            moveLifts.remove(id);
        }
        buildings.put(id, after);
        setDirty();
        return Result.SUCCESS;
    }

    /** Authoritative farm deletion; player demolition will use its own checked service. */
    public synchronized void removeFarm(UUID farmId) {
        if (mainHouses.remove(farmId) != null) setDirty();
        List<UUID> removed = buildings.values().stream().filter(record -> record.farmId().equals(farmId))
                .map(BuildingRecord::id).toList();
        removed.forEach(this::demolish);
        boolean removedPermits = permits.values().removeIf(farmId::equals);
        permitFamilies.keySet().retainAll(permits.keySet()); permitTiers.keySet().retainAll(permits.keySet());
        if (!removed.isEmpty() || removedPermits) setDirty();
    }

    private synchronized void removeMissingFarms(Set<UUID> liveFarms) {
        if (mainHouses.keySet().removeIf(id -> !liveFarms.contains(id))) setDirty();
        List<UUID> removed = buildings.values().stream().filter(record -> !liveFarms.contains(record.farmId()))
                .map(BuildingRecord::id).toList();
        removed.forEach(this::demolish);
        boolean removedPermits = permits.values().removeIf(farmId -> !liveFarms.contains(farmId));
        permitFamilies.keySet().retainAll(permits.keySet()); permitTiers.keySet().retainAll(permits.keySet());
        if (!removed.isEmpty() || removedPermits) setDirty();
    }

    private void remove(UUID id) {
        BuildingRecord record = buildings.remove(id);
        if (UtilityBuildings.isCabin(record.family())) {
            var cabins = cabinsByFarm.get(record.farmId());
            cabins.remove(id);
            if (cabins.isEmpty()) cabinsByFarm.remove(record.farmId());
        }
        orders.remove(id); transfers.remove(id); moveLifts.remove(id);
        if (record.phase() == BuildingRecord.Phase.MISSING) return;
        Map<UUID, BuildingBounds> bucket = claims.get(record.dimension());
        bucket.remove(id);
        if (bucket.isEmpty()) claims.remove(record.dimension());
        var chunks = claimChunks.get(record.dimension());
        visitChunks(record.claim(), key -> {
            Set<UUID> ids = chunks.get(key);
            ids.remove(id);
            if (ids.isEmpty()) chunks.remove(key);
        });
        if (chunks.isEmpty()) claimChunks.remove(record.dimension());
    }

    private void insert(BuildingRecord record) {
        if (UtilityBuildings.isCabin(record.family())) cabinsByFarm.computeIfAbsent(record.farmId(), ignored -> new java.util.LinkedHashSet<>()).add(record.id());
        buildings.put(record.id(), record);
        if (record.phase() == BuildingRecord.Phase.MISSING) return;
        claims.computeIfAbsent(record.dimension(), ignored -> new LinkedHashMap<>())
                .put(record.id(), record.claim());
        var chunks = claimChunks.computeIfAbsent(record.dimension(), ignored -> new HashMap<>());
        visitChunks(record.claim(), key -> chunks.computeIfAbsent(key, ignored -> new java.util.LinkedHashSet<>()).add(record.id()));
    }

    private static void visitChunks(BuildingBounds bounds, java.util.function.LongConsumer consumer) {
        for (int x = bounds.min().getX() >> 4; x <= bounds.maxInclusive().getX() >> 4; x++) {
            for (int z = bounds.min().getZ() >> 4; z <= bounds.maxInclusive().getZ() >> 4; z++) {
                consumer.accept(net.minecraft.world.level.ChunkPos.asLong(x, z));
            }
        }
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("Format", FORMAT);
        tag.putInt("NextHutchSlot", nextHutchSlot);
        tag.putInt("NextCabinSlot", nextCabinSlot);
        var imported = new CompoundTag(); legacyImports.forEach(imported::putUUID); tag.put("LegacyImports", imported);
        ListTag list = new ListTag();
        buildings.values().forEach(record -> {
            var row = record.save();
            if (coveredGround.containsKey(record.id())) row.put("CoveredGround", coveredGround.get(record.id()).copy());
            var hutch = hutches.get(record.id());
            if (hutch != null) {
                row.putInt("HutchSlot", hutch.slot());
                row.putLong("HutchOrigin", hutch.origin().asLong());
                row.putInt("HutchVersion", hutch.version());
                row.putInt("HutchDay", hutch.lastDay());
                row.putInt("HutchMatings", hutch.matings());
            }
            var room = cabinRooms.get(record.id());
            if (room != null) {
                if (unfinishedCabins.contains(record.id())) row.putBoolean("CabinUnfinished", true);
                row.putInt("CabinSlot", room.slot());
                row.putLong("CabinOrigin", room.origin().asLong());
                row.putInt("CabinTier",room.tier());
                if (!room.spouseRoom().isEmpty()) {
                    row.putString("CabinSpouseRoom",room.spouseRoom());
                    row.putBoolean("CabinSpouseDoor",room.open());
                }
                row.putInt("CabinRenovations",room.flags());
                if (!oldNurseryBeds.contains(record.id())) row.putBoolean("CabinChildBeds",true);
                if (!oldDiningFixtures.contains(record.id())) row.putBoolean("CabinDiningFixtures",true);
                row.putInt("CabinPaidRenovations",room.paid());
                if (cabinDecor.containsKey(room.slot())) row.put("CabinDecor",cabinDecor.get(room.slot()).copy());
                var order = cabinUpgrades.get(record.id());
                if (order != null) {
                    row.putUUID("CabinUpgradeBuyer",order.buyer());
                    row.putInt("CabinUpgradeDay",order.day());
                    row.putInt("CabinUpgradeNights",order.nights());
                }
            }
            UUID resident = cabinResidents.get(record.id());
            if (resident != null) row.putUUID("CabinResident", resident);
            list.add(row);
        });
        tag.put("Buildings", list);
        ListTag orderTags = new ListTag();
        orders.forEach((id, order) -> { CompoundTag value = order.save(); value.putUUID("Id", id); orderTags.add(value); });
        tag.put("Orders", orderTags);
        ListTag transferTags = new ListTag(); transfers.values().forEach(value -> transferTags.add(value.save()));
        tag.put("Transfers", transferTags);
        ListTag liftTags = new ListTag(); moveLifts.values().forEach(value -> liftTags.add(value.save()));
        tag.put("MoveLifts", liftTags);
        ListTag permitTags = new ListTag();
        permits.forEach((id, farm) -> { CompoundTag value = new CompoundTag(); value.putUUID("Id", id); value.putUUID("Farm", farm); value.putString("Family", permitFamilies.get(id).toString()); value.putInt("TargetTier", permitTiers.getOrDefault(id, 0)); permitTags.add(value); });
        tag.put("Permits", permitTags);
        ListTag purchaseTags = new ListTag();
        purchases.forEach(id -> { CompoundTag value = new CompoundTag(); value.putUUID("Id", id); purchaseTags.add(value); });
        tag.put("Purchases", purchaseTags);
        var homes = new ListTag();
        mainHouses.values().forEach(house -> homes.add(house.save()));
        tag.put("MainHouses", homes);
        tag.putIntArray("PausedDays", pausedDays.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    public static BuildingWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.getInt("Format") != FORMAT || !tag.contains("Buildings", Tag.TAG_LIST)) {
            throw new IllegalArgumentException("Unsupported building storage format");
        }
        BuildingWorldData data = new BuildingWorldData();
        var imported = tag.getCompound("LegacyImports");
        for (var key : imported.getAllKeys()) data.legacyImports.put(key, imported.getUUID(key));
        for (int day : tag.getIntArray("PausedDays")) if (day > 0) data.pausedDays.add(day);
        ListTag list = (ListTag) tag.get("Buildings");
        if (!list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) {
            throw new IllegalArgumentException("Invalid building record list");
        }
        for (int i = 0; i < list.size(); i++) {
            BuildingRecord record = BuildingRecord.load(list.getCompound(i));
            if (data.buildings.containsKey(record.id()) || record.phase() != BuildingRecord.Phase.MISSING && data.conflicting(record.dimension(), record.claim()) != null) {
                throw new IllegalArgumentException("Duplicate or overlapping saved building: " + record.id());
            }
            data.insert(record);
            if (list.getCompound(i).contains("CoveredGround"))
                data.coveredGround.put(record.id(), list.getCompound(i).getCompound("CoveredGround").copy());
            if (UtilityBuildings.isCabin(record.family()) && list.getCompound(i).hasUUID("CabinResident"))
                data.cabinResidents.put(record.id(), list.getCompound(i).getUUID("CabinResident"));
        }
        data.nextHutchSlot = tag.getInt("NextHutchSlot");
        var hutchSlots = new java.util.HashSet<Integer>();
        for (int i = 0; i < list.size(); i++) {
            var row = list.getCompound(i);
            if (!row.contains("HutchOrigin", Tag.TAG_LONG)) continue;
            var id = row.getUUID("Id");
            var record = data.find(id);
            int version = row.contains("HutchVersion") ? row.getInt("HutchVersion") : row.getBoolean("HutchReady") ? 1 : 0;
            var room = new SlimeHutchRoom(id, row.getInt("HutchSlot"), BlockPos.of(row.getLong("HutchOrigin")), version,
                    row.getInt("HutchDay"), row.getInt("HutchMatings"));
            if (!UtilityBuildings.SLIME_HUTCH.equals(record.family()) || !hutchSlots.add(room.slot())
                    || data.conflicting(record.dimension(), room.bounds()) != null)
                throw new IllegalArgumentException("Invalid or overlapping hutch room " + id);
            data.hutches.put(id, room);
            data.nextHutchSlot = Math.max(data.nextHutchSlot, room.slot() + 1);
        }
        data.nextCabinSlot = tag.getInt("NextCabinSlot");
        var slots = new java.util.HashSet<Integer>();
        for (int i = 0; i < list.size(); i++) {
            var row = list.getCompound(i);
            if (!row.contains("CabinOrigin", Tag.TAG_LONG)) continue;
            var id = row.getUUID("Id");
            var room = new CabinRoom(row.getInt("CabinSlot"), BlockPos.of(row.getLong("CabinOrigin")),row.getInt("CabinTier"),
                    row.getInt("CabinRenovations"),row.getInt("CabinPaidRenovations"),row.getString("CabinSpouseRoom"),row.getBoolean("CabinSpouseDoor"));
            if (row.contains("CabinDecor",Tag.TAG_COMPOUND)) data.cabinDecor.put(room.slot(),row.getCompound("CabinDecor").copy());
            if (!UtilityBuildings.isCabin(data.find(id).family()) || room.slot() < 0 || !slots.add(room.slot()))
                throw new IllegalArgumentException("Invalid cabin room: " + id);
            data.cabinRooms.put(id, room);
            if (room.tier() >= 2 && !row.getBoolean("CabinChildBeds")) data.oldNurseryBeds.add(id);
            if (com.stardew.craft.farm.FarmhouseRenovation.DINING.installed(room.flags()) && !row.getBoolean("CabinDiningFixtures"))
                data.oldDiningFixtures.add(id);
            if (row.hasUUID("CabinUpgradeBuyer") && room.tier() < 3)
                data.cabinUpgrades.put(id,new CabinUpgrade(row.getUUID("CabinUpgradeBuyer"),
                        row.getInt("CabinUpgradeDay"),com.stardew.craft.port.PortJava.clamp(row.getInt("CabinUpgradeNights"),0,3)));
            if (row.getBoolean("CabinUnfinished")) data.unfinishedCabins.add(id);
            data.nextCabinSlot = Math.max(data.nextCabinSlot, room.slot() + 1);
        }
        for (var entry : tag.getList("Orders", Tag.TAG_COMPOUND)) {
            CompoundTag value = (CompoundTag) entry;
            UUID id = value.getUUID("Id");
            BuildingRecord record = data.find(id);
            if (record == null || record.mode() != BuildingRecord.Mode.PREFAB
                    || record.phase() != BuildingRecord.Phase.CONSTRUCTING && record.phase() != BuildingRecord.Phase.UPGRADING) throw new IllegalArgumentException("Orphan construction order");
            data.orders.put(id, ConstructionOrder.load(value));
        }
        for (var entry : tag.getList("Transfers", Tag.TAG_COMPOUND)) {
            BuildingTransfer transfer = BuildingTransfer.load((CompoundTag) entry, registries);
            if (!transfer.before().equals(data.find(transfer.before().id()))
                    || data.conflicting(transfer.after().dimension(), transfer.after().claim(), transfer.before().id()) != null) throw new IllegalArgumentException("Invalid saved transfer");
            data.transfers.put(transfer.before().id(), transfer);
        }
        for (var entry : tag.getList("MoveLifts", Tag.TAG_COMPOUND)) {
            BuildingMoveLift lift = BuildingMoveLift.load((CompoundTag) entry, registries);
            UUID id = lift.before().id();
            // A superseded in-place preview has no world changes to recover.
            if (!lift.hidden() && !lift.before().equals(data.find(id))) continue;
            if (!lift.before().equals(data.find(id)) || data.transfers.containsKey(id)
                    || data.moveLifts.put(id, lift) != null) {
                throw new IllegalArgumentException("Invalid saved building move lift");
            }
        }
        for (var entry : tag.getList("Permits", Tag.TAG_COMPOUND)) {
            CompoundTag value = (CompoundTag) entry;
            data.permitTiers.put(value.getUUID("Id"), value.getInt("TargetTier"));
            data.permits.put(value.getUUID("Id"), value.getUUID("Farm"));
            data.permitFamilies.put(value.getUUID("Id"), new ResourceLocation(value.getString("Family")));
        }
        // Previously valid saved buildings can predate reservation of the main house.
        // Finish loading those claims before enabling the reservation for future construction.
        for (var entry : tag.getList("MainHouses", Tag.TAG_COMPOUND)) {
            var house = MainFarmhouse.load((CompoundTag) entry);
            data.mainHouses.put(house.farmId(), house);
        }
        for (var entry : tag.getList("Purchases", Tag.TAG_COMPOUND)) data.purchases.add(((CompoundTag) entry).getUUID("Id"));
        return data;
    }
}
