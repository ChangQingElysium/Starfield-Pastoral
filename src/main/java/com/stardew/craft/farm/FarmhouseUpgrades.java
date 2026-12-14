package com.stardew.craft.farm;

import com.stardew.craft.api.v1.economy.StardewCost;
import com.stardew.craft.api.v1.economy.StardewCosts;
import com.stardew.craft.api.v1.economy.StardewCurrencies;
import com.stardew.craft.api.v1.economy.StardewCurrencyCost;
import com.stardew.craft.api.v1.economy.StardewItemCost;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.interior.PamHouse;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Robin upgrades the main house, the purchasing resident's cabin, or the town trailer. */
public final class FarmhouseUpgrades extends SavedData {
    private static final int EXTERIOR_REVISION = 3;
    private final Map<UUID, Integer> tiers = new LinkedHashMap<>();
    private final Map<UUID, Integer> exteriors = new LinkedHashMap<>();
    private final java.util.Set<UUID> authoredExteriors = new java.util.HashSet<>();
    private final Map<UUID, Integer> interiors = new LinkedHashMap<>();

    private final java.util.Set<UUID> updatedCribs = new java.util.HashSet<>();
    private final java.util.Set<UUID> oldSouthernLandings = new java.util.HashSet<>();
    private final java.util.Set<UUID> oldStairOpenings = new java.util.HashSet<>();

    private final java.util.Set<UUID> oldNurseryBeds = new java.util.HashSet<>();
    private final java.util.Set<UUID> oldDiningFixtures = new java.util.HashSet<>();

    void repairOldFixtures(ServerLevel level, FarmInstance farm, int tier) {
        var id = farm.getInstanceId();
        if (oldNurseryBeds.contains(id) && FarmhouseFloorPlan.repairNurseryBeds(level, SpouseResidence.main(farm))) {
            oldNurseryBeds.remove(id);
            setDirty();
        }
        if (oldDiningFixtures.contains(id) && FarmhouseFloorPlan.repairDiningFixtures(level,farm,null,tier,renovations(id))) {
            oldDiningFixtures.remove(id);
            setDirty();
        }
        if (oldSouthernLandings.contains(id) && FarmhouseFloorPlan.repairSouthernLanding(level, farm, tier, renovations(id))) {
            oldSouthernLandings.remove(id);
            setDirty();
        }
        if (oldStairOpenings.contains(id) && FarmhouseFloorPlan.repairStairOpenings(level, farm, tier, renovations(id))) {
            oldStairOpenings.remove(id);
            setDirty();
        }
    }

    boolean usesLegacyCrib(UUID farm) {
        return layout(farm) >= 2 && !updatedCribs.contains(farm);
    }

    void markCribUpdated(UUID farm) {
        if (updatedCribs.add(farm)) setDirty();
    }

    private final Map<UUID,Integer> layouts = new LinkedHashMap<>();

    int layout(UUID id) {
        return layouts.getOrDefault(id, interior(id) == 0 ? -1 : 1);
    }

    void setLayout(UUID id, int tier) {
        tiers.putIfAbsent(id, 0);
        if (tier >= 2 && layout(id) < 2) markCribUpdated(id);
        layouts.put(id, tier);
        if (tier >= 1 && interior(id) == 0) setInterior(id, 1);
        setDirty();
    }

    private final Map<UUID, Integer> finishedWalls = new LinkedHashMap<>();
    private final Map<UUID, Integer> finishedWindows = new HashMap<>();

    int finishedWindows(UUID farm) { return finishedWindows.getOrDefault(farm, -1); }

    void setFinishedWindows(UUID farm, int tier) {
        finishedWindows.put(farm, tier);
        setDirty();
    }

    int finishedWalls(UUID farm) { return finishedWalls.getOrDefault(farm, 0); }

    void setFinishedWalls(UUID farm, int stage) {
        finishedWalls.put(farm, stage);
        setDirty();
    }

    private final Map<UUID,CompoundTag> spouseRooms = new LinkedHashMap<>();

    String installedRoom(UUID farm) {
        var record = spouseRooms.get(farm);
        return record == null || !record.contains("Installed") ? "alex" : record.getString("Installed");
    }

    void setInstalledRoom(UUID farm, String spouse) {
        spouseRooms.computeIfAbsent(farm, ignored -> new CompoundTag()).putString("Installed", spouse);
        setDirty();
    }

    long[] takenRoomFurniture(UUID farm, String spouse) {
        var record = spouseRooms.get(farm);
        return record == null ? new long[0] : record.getLongArray(spouse);
    }

    void recordTakenRoomFurniture(UUID farm, String spouse, long[] positions) {
        spouseRooms.computeIfAbsent(farm, ignored -> new CompoundTag()).putLongArray(spouse, positions);
        setDirty();
    }

    int interior(UUID farm) { return interiors.getOrDefault(farm, 0); }
    void setInterior(UUID farm, int state) {
        interiors.put(farm, state);
        setDirty();
    }

    private final Map<UUID, Order> orders = new LinkedHashMap<>();

    public enum Offer {
        KITCHEN(10_000, "wood_normal", 450),
        ROOMS(65_000, "wood_hard", 100),
        CELLAR(100_000, "", 0),
        PAM_HOUSE(500_000, "wood_normal", 950);

        private final int money;
        private final String material;
        private final int count;

        Offer(int money, String material, int count) {
            this.money = money;
            this.material = material;
            this.count = count;
        }

        private StardewCost cost() {
            var gold = new StardewCurrencyCost(StardewCurrencies.MONEY, money);
            return count == 0 ? StardewCost.of(gold) : StardewCost.of(gold,
                    new StardewItemCost(ResourceLocation.fromNamespaceAndPath("stardewcraft", material), count));
        }

        public String questionKey() {
            return "stardewcraft.robin.upgrade.offer." + (ordinal() + 1);
        }
    }

    public enum PurchaseResult { ACCEPTED, STALE, NOT_ENOUGH_MONEY, NOT_ENOUGH_MATERIAL, SITE_CHANGED }

    public static FarmhouseUpgrades get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(FarmhouseUpgrades::new, FarmhouseUpgrades::load), "stardew_farmhouses");
    }

    public int tier(UUID farmId) {
        return tiers.getOrDefault(farmId, 0);
    }

    int exteriorTier(UUID farmId) {
        return exteriors.getOrDefault(farmId, 0);
    }

    void recordExteriorForTest(UUID farmId, int tier) {
        exteriors.put(farmId, tier);
    }

    private final Map<UUID,Map<Long,String>> removedFittings = new LinkedHashMap<>();

    boolean fittingRemoved(UUID farm, BlockPos local, String block) {
        return block.equals(removedFittings.getOrDefault(farm,Map.of()).get(local.asLong()));
    }

    void rememberRemovedFittings(UUID farm, Map<Long,String> removed) {
        if (removed.isEmpty()) return;
        removedFittings.computeIfAbsent(farm, ignored -> new LinkedHashMap<>()).putAll(removed);
        setDirty();
    }

    private final Map<UUID,CompoundTag> finishes = new LinkedHashMap<>();

    String finish(UUID farm, String area) {
        var rooms = finishes.get(farm);
        return rooms == null ? "" : rooms.getString(area);
    }

    void rememberFinish(UUID farm, String area, String style) {
        finishes.computeIfAbsent(farm, ignored -> new CompoundTag()).putString(area, style);
        setDirty();
    }

    private final Map<UUID,Integer> renovated = new LinkedHashMap<>();
    private final Map<UUID,Integer> paidRenovations = new LinkedHashMap<>();

    public int renovations(UUID farm) { return renovated.getOrDefault(farm, 0); }
    public int paidRenovations(UUID farm) { return paidRenovations.getOrDefault(farm, 0); }

    public boolean canRenovate(ServerPlayer player, FarmInstance farm) {
        UUID home = residence(player,farm);
        if (home == null || !farm.isInitialized()) return false;
        var buildings = BuildingWorldData.get(player.server);
        if (buildings.hasActiveConstruction(farm.getInstanceId())) return false;
        if (home.equals(farm.getInstanceId())) return tier(home) >= 2 && FarmhousePlans.supported(farm);
        var cabin = buildings.cabinRoom(home);
        return cabin != null && cabin.tier() >= 2 && !buildings.upgradingCabin(home) && buildings.moveLift(home) == null;
    }

    public boolean canModifyCrib(MinecraftServer server, UUID home) {
        return home != null && !com.stardew.craft.npc.runtime.HouseholdChildren.get(server)
                .cribInUse(home, StardewTimeManager.get().getAbsoluteDay());
    }

    public PurchaseResult renovate(ServerPlayer player, UUID quotedHome, int flags, FarmhouseRenovation change) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (!canRenovate(player,farm) || !quotedHome.equals(residence(player,farm)) || !change.available(flags))
            return PurchaseResult.STALE;
        if (change == FarmhouseRenovation.CRIB && !canModifyCrib(player.server,quotedHome))
            return PurchaseResult.SITE_CHANGED;
        var buildings = BuildingWorldData.get(player.server);
        var cabin = buildings.cabinRoom(quotedHome);
        if (flags != (cabin == null ? renovations(quotedHome) : cabin.flags())) return PurchaseResult.STALE;
        int paid = cabin == null ? paidRenovations(quotedHome) : cabin.paid();
        int amount = change.cost(flags,paid);
        int balance = PlayerStardewDataAPI.getMoney(player);
        if (balance < amount) return PurchaseResult.NOT_ENOUGH_MONEY;
        int tier = cabin == null ? tier(quotedHome) : cabin.tier();
        int nextFlags = flags ^ change.bit();
        int nextPaid = amount > 0 ? paid | change.bit() : paid;
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return PurchaseResult.SITE_CHANGED;
        if (cabin != null) {
            if (!FarmhouseFloorPlan.changeCabin(level,farm,quotedHome,cabin,cabin.renovated(nextFlags,nextPaid),true))
                return PurchaseResult.SITE_CHANGED;
            buildings.finishCabinRenovation(quotedHome,nextFlags,nextPaid);
        } else {
            if (!FarmhouseInterior.prepareLayout(level,farm,tier)
                    || !FarmhouseFloorPlan.apply(level,farm,tier,flags,tier,nextFlags,true))
                return PurchaseResult.SITE_CHANGED;
            renovated.put(quotedHome,nextFlags);
            if (change == FarmhouseRenovation.SOUTHERN) oldSouthernLandings.remove(quotedHome);
            if (change == FarmhouseRenovation.CRIB) markCribUpdated(quotedHome);
            if (amount > 0) paidRenovations.put(quotedHome,nextPaid);
            setDirty();
        }
        if (amount != 0) PlayerStardewDataAPI.setMoney(player,(int)Math.min(Integer.MAX_VALUE,(long)balance - amount));
        change.playAtSite(player,level,farm,cabin,tier,flags);
        return PurchaseResult.ACCEPTED;
    }

    public int remainingDays(UUID farm, int today) {
        var order = orders.get(farm);
        return order == null ? 0 : Math.max(0, order.finishDay() - today);
    }

    public boolean hasOrder(UUID farmId) {
        return orders.containsKey(farmId);
    }

    /** Stable identity used by the counter quote and by marriage prerequisites. */
    public static UUID residence(ServerPlayer player, FarmInstance farm) {
        if (farm == null) return null;
        if (farm.getOwnerUUID().equals(player.getUUID())) return farm.getInstanceId();
        var cabin = BuildingWorldData.get(player.server).cabinFor(farm.getInstanceId(),player.getUUID());
        return cabin == null ? null : cabin.id();
    }

    public int residentTier(MinecraftServer server, UUID player, FarmInstance farm) {
        if (farm == null) return 0;
        if (farm.getOwnerUUID().equals(player)) return tier(farm.getInstanceId());
        var buildings = BuildingWorldData.get(server);
        var cabin = buildings.cabinFor(farm.getInstanceId(),player);
        var room = cabin == null ? null : buildings.cabinRoom(cabin.id());
        return room == null ? 0 : room.tier();
    }

    public Offer offer(ServerPlayer player) {
        var server = player.serverLevel().getServer();
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(player.getUUID());
        if (farm == null || !farm.isInitialized()
                || hasOrder(farm.getInstanceId())
                || BuildingWorldData.get(server).hasActiveConstruction(farm.getInstanceId())) return null;
        if (!farm.getOwnerUUID().equals(player.getUUID())) {
            var buildings = BuildingWorldData.get(server);
            var id = residence(player,farm);
            if (id == null || buildings.upgradingCabin(id) || buildings.moveLift(id) != null) return null;
            var room = buildings.cabinRoom(id);
            int tier = room == null ? 0 : room.tier();
            return tier < 3 ? Offer.values()[tier] : null;
        }
        int level = tier(farm.getInstanceId());
        if (level < 3) return FarmhousePlans.supported(farm) ? Offer.values()[level] : null;

        if (CCStoryFlags.anyPlayerHasFlag(PamHouse.UPGRADE_FLAG)
                || orders.values().stream().anyMatch(order -> order.offer() == Offer.PAM_HOUSE)) return null;
        return CCStoryFlags.hasFlag(player, CCStoryFlags.CC_IS_COMPLETE) || CCStoryFlags.isJojaMember(player)
                || CCStoryFlags.finishedCommunityCenter(PlayerDataManager.getPlayerData(player))
                ? Offer.PAM_HOUSE : null;
    }

    public PurchaseResult purchase(ServerPlayer player, Offer requested) {
        if (requested == null || requested != offer(player)) return PurchaseResult.STALE;
        var farm = FarmInstanceRegistry.get(player.serverLevel().getServer()).getFarmForPlayer(player.getUUID());
        if (farm == null) return PurchaseResult.STALE;
        if (PlayerStardewDataAPI.getMoney(player) < requested.money) return PurchaseResult.NOT_ENOUGH_MONEY;
        if (!farm.getOwnerUUID().equals(player.getUUID())) {
            var buildings = BuildingWorldData.get(player.server);
            var cabin = buildings.cabinFor(farm.getInstanceId(),player.getUUID());
            if (cabin == null || buildings.upgradingCabin(cabin.id())) return PurchaseResult.STALE;
            var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
            if (level == null) return PurchaseResult.SITE_CHANGED;
            var room = CabinRoom.prepare(level,buildings,cabin,farm);
            if (room == null || !FarmhouseFloorPlan.upgradeCabin(level,farm,cabin.id(),room,requested.ordinal()+1,false))
                return PurchaseResult.SITE_CHANGED;
            if (!StardewCosts.pay(player,requested.cost()).success()) return PurchaseResult.NOT_ENOUGH_MATERIAL;
            buildings.startCabinUpgrade(cabin.id(),player.getUUID(),StardewTimeManager.get().getAbsoluteDay());
            return PurchaseResult.ACCEPTED;
        }
        // Main-house orders buy three days of work. Inspect the physical site on delivery,
        // when the farm and its occupants are loaded, not while the buyer is at the counter.
        if (requested == Offer.PAM_HOUSE && !PamHouse.canScheduleUpgrade(player.serverLevel()))
            return PurchaseResult.SITE_CHANGED;
        if (!StardewCosts.pay(player, requested.cost()).success()) return PurchaseResult.NOT_ENOUGH_MATERIAL;

        orders.put(farm.getInstanceId(), new Order(requested, player.getUUID(),
                StardewTimeManager.get().getAbsoluteDay() + 3, false));
        setDirty();
        return PurchaseResult.ACCEPTED;
    }

    public static final String ROBIN_WORK_POINT = "robin_farmhouse_work";
    public static final String ROBIN_WORK_CLIP = "animation.robin.construction_low";

    /** Robin is a single town resident. Concurrent farms retain separate paid orders. */
    public static RobinWork activeRobinWork(ServerLevel level) {
        var clock = StardewTimeManager.get();
        if (FestivalService.isFestivalDay(clock.getCurrentDay(), clock.getCurrentSeason())
                || clock.getCurrentYear() == 1 && "GreenRain".equals(WeatherManager.getCurrentWeather(level))) return null;

        var registry = FarmInstanceRegistry.get(level.getServer());
        int today = clock.getAbsoluteDay();
        var sites = get(level.getServer()).orders.entrySet().stream()
                .filter(e -> e.getValue().finishDay() > today && e.getValue().finishDay() <= today + 2)
                .toList();
        if (sites.isEmpty()) return null;
        // One town Robin. Simultaneous two-day jobs alternate her visible worksite.
        int first = Math.floorMod(today, sites.size());
        for (int offset = 0; offset < sites.size(); offset++) {
            var entry = sites.get((first + offset) % sites.size());
            int daysLeft = entry.getValue().finishDay() - today;
            if (entry.getValue().offer() == Offer.PAM_HOUSE) {
                return new RobinWork(PAM_WORK_POSITION, daysLeft, 3);
            }
            var farm = registry.getFarmByInstanceId(entry.getKey());
            if (farm == null || !farm.isInitialized() || !FarmhousePlans.supported(farm)) continue;
            var cell = workCell(farm);
            var position = Vec3.atBottomCenterOf(cell);
            var body = new AABB(position.x - .29, position.y, position.z - .29,
                    position.x + .29, position.y + 2, position.z + .29);
            boolean surface=farm.westFacingHouse()
                    ? level.getBlockState(cell.east()).isFaceSturdy(level,cell.east(),Direction.WEST)
                    : level.getBlockState(cell.north()).is(ModBlocks.OUTDOOR_TABLE.get()) && level.getBlockState(cell.north().above()).isAir();
            if (!surface || !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), Direction.UP)
                    || level.getBlockCollisions(null, body).iterator().hasNext()) continue;
            return new RobinWork(position, daysLeft, farm.westFacingHouse() ? 1 : 0);
        }
        return null;
    }

    // At impact, the striking face is about 1.1 blocks in front of Robin's feet.
    // The east face of the trailer is X=80. Keep the hammer outside that plane.
    private static final Vec3 PAM_WORK_POSITION = new Vec3(81.125, 64, 7.5);
    private static final BlockPos PAM_WORK_CELL = BlockPos.containing(PAM_WORK_POSITION);

    public static boolean isRobinWorkCell(ServerLevel level, BlockPos position) {
        if (PAM_WORK_CELL.equals(position)) return true;
        var registry = FarmInstanceRegistry.get(level.getServer());
        var key = registry.getOwnerAt(position);
        var farm = key == null ? null : registry.getFarm(key);
        return farm != null && FarmhousePlans.supported(farm) && workCell(farm).equals(position);
    }

    private static BlockPos workCell(FarmInstance farm) {
        // East porch, at the clear end of the built-in work surface.
        return farm.westFacingHouse() ? FarmhousePlans.frontDoor(farm).offset(-1,0,-2) : FarmhousePlans.frontDoor(farm).offset(3,0,2);
    }

    public record RobinWork(Vec3 position, int daysLeft, int facing) {
        public String location() { return BlockPos.containing(position).equals(PAM_WORK_CELL) ? "town" : "farm"; }
    }

    public static void finishDueOrders(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var server = level.getServer();
        var data = get(server);
        int day = StardewTimeManager.get().getAbsoluteDay();
        var farms = FarmInstanceRegistry.get(server);
        // Catch up the shell after its chunks load, including homes that already had the earlier exterior.
        for (var entry : data.tiers.entrySet()) {
            int from = data.exteriorTier(entry.getKey());
            int to = Math.min(2, entry.getValue());
            if (to == 0 || from == to && data.authoredExteriors.contains(entry.getKey())) continue;
            var farm = farms.getFarmByInstanceId(entry.getKey());
            if (farm == null || !farm.isInitialized() || !FarmhousePlans.supported(farm)) continue;
            boolean finished = data.authoredExteriors.contains(entry.getKey())
                    ? FarmhouseExterior.update(level, farm, from, to, true)
                    : FarmhouseExterior.restoreAuthoredExterior(level, farm, from, to);
            if (finished) {
                data.exteriors.put(entry.getKey(), to);
                data.authoredExteriors.add(entry.getKey());
                data.setDirty();
            }
        }
        var buildings = BuildingWorldData.get(server);
        for (var entry : buildings.cabinUpgrades().entrySet()) {
            var id = entry.getKey();
            var order = entry.getValue();
            buildings.countCabinNight(id, day, server.getPlayerList().getPlayer(order.buyer()) != null);
            if (buildings.cabinNightsLeft(id) != 0 || buildings.moveLift(id) != null) continue;
            var cabin = buildings.find(id);
            var room = buildings.cabinRoom(id);
            var farm = cabin == null ? null : farms.getFarmByInstanceId(cabin.farmId());
            if (farm == null || room == null) continue;
            int tier = room.tier()+1;
            if (!FarmhouseFloorPlan.upgradeCabin(level,farm,id,room,tier,false)) continue;
            if (!com.stardew.craft.building.runtime.UtilityBuildings.finishCabinExterior(level,cabin,tier)) continue;
            if (!FarmhouseFloorPlan.upgradeCabin(level,farm,id,room,tier,true)) continue;
            buildings.finishCabinUpgrade(id,tier);
            if (tier == 3) grantCellarRecipe(server,order.buyer());
            NpcDialogueEventData.get(server).activate(order.buyer(),"houseUpgrade_" + tier);
        }
        var pending = data.orders.entrySet().iterator();
        while (pending.hasNext()) {
            var entry = pending.next();
            var farm = farms.getFarmByInstanceId(entry.getKey());
            var order = entry.getValue();
            if (farm == null) {
                pending.remove();
                data.setDirty();
                continue;
            }
            if (day < order.finishDay()) continue;
            if (order.offer() == Offer.PAM_HOUSE) {
                if (!finishPamHouse(level, order)) continue;
            } else {
                int tier = order.offer().ordinal() + 1;
                int exterior = data.exteriorTier(entry.getKey());
                int layout = data.layout(entry.getKey());
                var chunks = new java.util.HashSet<>(FarmhouseFloorPlan.upgradeChunks(level,farm,layout,tier,data.renovations(entry.getKey())));
                if (exterior < Math.min(tier,2)) chunks.addAll(FarmhouseExterior.siteChunks(farm));
                if (!FarmhouseRenovation.prepareSite(level,chunks)) continue;
                if (exterior > 0 && !data.authoredExteriors.contains(entry.getKey())
                        && !FarmhouseExterior.restoreAuthoredExterior(level, farm, exterior, exterior)) continue;
                if (!FarmhouseExterior.update(level, farm, exterior, tier, false)
                        || !FarmhouseFloorPlan.apply(level, farm, data.layout(entry.getKey()), tier, false)
                        || order.legacySite() && !farm.westFacingHouse() && !FarmhousePlans.install(level, farm, tier)
                        || !FarmhouseInterior.prepareLayout(level, farm, tier)
                        || !FarmhouseExterior.update(level, farm, exterior, tier, true)) continue;
                data.exteriors.put(entry.getKey(), Math.min(2, tier));
                data.authoredExteriors.add(entry.getKey());
                data.tiers.put(entry.getKey(), tier);
                if (tier == 3) grantCellarRecipe(server, farm.getOwnerUUID());
                NpcDialogueEventData.get(server).activate(order.buyer(), "houseUpgrade_" + tier);
            }
            pending.remove();
            data.setDirty();
        }
    }

    private static void grantCellarRecipe(MinecraftServer server, UUID owner) {
        var playerData = PlayerDataManager.getPlayerData(owner);
        if (!playerData.unlockRecipe("cask")) return;
        PlayerDataManager.get().setDirty();
        var player = server.getPlayerList().getPlayer(owner);
        if (player != null) com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player,playerData);
    }

    public static void recoverCellarRecipe(ServerPlayer player) {
        if (PlayerDataManager.getPlayerData(player).isRecipeUnlocked("cask")) return;
        var homes = get(player.server);
        if (FarmInstanceRegistry.get(player.server).getFarmsForPlayer(player.getUUID()).stream().anyMatch(farm ->
                homes.residentTier(player.server,player.getUUID(),farm) >= 3))
            grantCellarRecipe(player.server,player.getUUID());
    }

    private static boolean finishPamHouse(ServerLevel level, Order order) {
        if (!PamHouse.tryInstall(level)) return false;
        if (!CCStoryFlags.anyPlayerHasFlag(PamHouse.UPGRADE_FLAG)) {
            PlayerDataManager.getPlayerData(order.buyer()).addMailFlag(PamHouse.UPGRADE_FLAG);
            var friendships = NpcFriendshipDataManager.get(level);
            friendships.getOrCreate(order.buyer(), "pam").addPoints(1000,
                    NpcInteractionService.getMaxFriendshipPointsFor("pam"));
            friendships.setDirty();
        }
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var homes = new ListTag();
        tiers.forEach((id, tier) -> {
            var home = new CompoundTag();
            home.putUUID("Farm", id);
            home.putInt("Tier", tier);
            home.putInt("Interior", interior(id));
            if (spouseRooms.containsKey(id)) home.put("SpouseRooms", spouseRooms.get(id).copy());
            home.putInt("Layout", layout(id));
            if (!oldNurseryBeds.contains(id)) home.putBoolean("ChildBeds",true);
            if (!oldDiningFixtures.contains(id)) home.putBoolean("DiningFixtures",true);
            if (layout(id) >= 2 && !oldStairOpenings.contains(id)) home.putBoolean("StairOpenings", true);
            if (updatedCribs.contains(id)) home.putBoolean("UpdatedCrib",true);
            home.putInt("Renovations", renovations(id));
            if (FarmhouseRenovation.SOUTHERN.installed(renovations(id)) && !oldSouthernLandings.contains(id))
                home.putBoolean("SouthernLanding", true);
            home.putInt("PaidRenovations", paidRenovations(id));
            if (finishes.containsKey(id)) home.put("RoomFinishes", finishes.get(id).copy());
            home.putInt("FinishedWalls", finishedWalls(id));
            if (finishedWindows.containsKey(id)) home.putInt("FinishedWindows", finishedWindows(id));
            home.putInt("Exterior", exteriorTier(id));
            if (authoredExteriors.contains(id)) home.putInt("AuthoredExterior", EXTERIOR_REVISION);
            if (removedFittings.containsKey(id)) {
                var fittings = new ListTag();
                removedFittings.get(id).forEach((pos,block) -> {
                    var fitting = new CompoundTag();
                    fitting.putLong("Position", pos);
                    fitting.putString("Block", block);
                    fittings.add(fitting);
                });
                home.put("RemovedFittings", fittings);
            }
            homes.add(home);
        });
        var jobs = new ListTag();
        orders.forEach((id, order) -> {
            var job = new CompoundTag();
            job.putUUID("Farm", id);
            job.putUUID("Buyer", order.buyer());
            job.putString("Offer", order.offer().name());
            job.putInt("FinishDay", order.finishDay());
            job.putBoolean("LegacySite", order.legacySite());
            jobs.add(job);
        });
        tag.put("Homes", homes);
        tag.put("Orders", jobs);
        return tag;
    }

    static FarmhouseUpgrades load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FarmhouseUpgrades();
        for (var value : tag.getList("Homes", Tag.TAG_COMPOUND)) {
            var home = (CompoundTag) value;
            data.tiers.put(home.getUUID("Farm"), home.getInt("Tier"));
            if (home.getBoolean("UpdatedCrib")) data.updatedCribs.add(home.getUUID("Farm"));
            if (home.contains("RoomFinishes", Tag.TAG_COMPOUND))
                data.finishes.put(home.getUUID("Farm"),home.getCompound("RoomFinishes").copy());
            var fittings = new LinkedHashMap<Long,String>();
            for (var entry : home.getList("RemovedFittings",Tag.TAG_COMPOUND)) {
                var fitting = (CompoundTag)entry;
                fittings.put(fitting.getLong("Position"),fitting.getString("Block"));
            }
            if (!fittings.isEmpty()) data.removedFittings.put(home.getUUID("Farm"),fittings);
            data.renovated.put(home.getUUID("Farm"), home.getInt("Renovations"));
            if (FarmhouseRenovation.SOUTHERN.installed(home.getInt("Renovations")) && !home.getBoolean("SouthernLanding"))
                data.oldSouthernLandings.add(home.getUUID("Farm"));
            data.paidRenovations.put(home.getUUID("Farm"), home.getInt("PaidRenovations"));
            if (home.contains("Layout")) data.layouts.put(home.getUUID("Farm"), Math.clamp(home.getInt("Layout"), -1, 3));
            if (FarmhouseRenovation.DINING.installed(home.getInt("Renovations")) && !home.getBoolean("DiningFixtures"))
                data.oldDiningFixtures.add(home.getUUID("Farm"));
            if (home.getInt("Layout") >= 2 && !home.getBoolean("ChildBeds")) data.oldNurseryBeds.add(home.getUUID("Farm"));
            if (home.getInt("Layout") >= 2 && !home.getBoolean("StairOpenings"))
                data.oldStairOpenings.add(home.getUUID("Farm"));
            data.finishedWalls.put(home.getUUID("Farm"), home.getInt("FinishedWalls"));
            if (home.contains("FinishedWindows")) data.finishedWindows.put(home.getUUID("Farm"), home.getInt("FinishedWindows"));
            data.interiors.put(home.getUUID("Farm"), home.getInt("Interior"));
            if (home.contains("SpouseRooms")) data.spouseRooms.put(home.getUUID("Farm"), home.getCompound("SpouseRooms").copy());
            data.exteriors.put(home.getUUID("Farm"), Math.clamp(home.getInt("Exterior"), 0, 2));
            if (home.getInt("AuthoredExterior") >= EXTERIOR_REVISION) data.authoredExteriors.add(home.getUUID("Farm"));
        }
        for (var value : tag.getList("Orders", Tag.TAG_COMPOUND)) {
            var job = (CompoundTag) value;
            data.orders.put(job.getUUID("Farm"),
                    new Order(Offer.valueOf(job.getString("Offer")), job.getUUID("Buyer"), job.getInt("FinishDay"), !job.contains("LegacySite") || job.getBoolean("LegacySite")));
        }
        return data;
    }

    private record Order(Offer offer, UUID buyer, int finishDay, boolean legacySite) {}
}
