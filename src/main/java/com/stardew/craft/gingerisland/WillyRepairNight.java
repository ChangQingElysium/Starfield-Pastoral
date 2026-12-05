package com.stardew.craft.gingerisland;

import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.communitycenter.quarry.QuarryBridge;
import com.stardew.craft.minecart.MinecartRepair;
import com.stardew.craft.communitycenter.state.FarmCinema;
import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.desert.DesertBusRepair;
import com.stardew.craft.greenhouse.GreenhouseRepair;
import com.stardew.craft.farm.WitchNight;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.network.overnight.OvernightSettlementPayload;
import com.stardew.craft.network.overnight.OvernightSettlementTracker;
import com.stardew.craft.player.PassOutService;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** A personal, overnight trip to the actual valley. The settlement ledger survives reconnects. */
@EventBusSubscriber(modid = "stardewcraft")
public final class WillyRepairNight {
    public static final String EVENT = "willy_boat_repair_night";
    public static final String TREE_EVENT = "leo_mountain_construction";
    public static final String GOLD_EVENT = "golden_joja_parrot_night";
    static final BlockPos WAREHOUSE_WATCH = new BlockPos(54, 66, -47);
    static final BlockPos GOLD_WATCH = new BlockPos(180,62,1810);
    public static final BlockPos BRIDGE_WATCH = new BlockPos(132,81,-117);
    static final BlockPos BOULDER_WATCH = new BlockPos(74,81,-142);
    static final BlockPos TREE_WATCH = new BlockPos(38,85,-148);
    public static boolean isNightScene(String id) { return WitchNight.isScene(id) || FarmCinema.isBuildScene(id) || AbandonedJojaMart.STRIKE.equals(id) || GreenhouseRepair.isScene(id) || DesertBusRepair.isScene(id) || MinecartRepair.isScene(id) || QuarryBridge.isScene(id) || EVENT.equals(id) || TREE_EVENT.equals(id) || GOLD_EVENT.equals(id) || com.stardew.craft.mining.MountainBoulder.isScene(id); }

    static final BlockPos WATCH = new BlockPos(63, 28, 135);
    private record Trip(long token, int since, boolean playing, String event, BlockPos watch, BlockPos anchor, BlockPos lens) {
    }
    private static final Map<UUID, Trip> trips = new HashMap<>();
    private static final Map<UUID, Integer> waitingForWitch = new HashMap<>();
    private WillyRepairNight() {}

    private static BlockPos watchNear(net.minecraft.server.level.ServerLevel level, BlockPos manager) {
        for (var pos : BlockPos.spiralAround(manager, 10, net.minecraft.core.Direction.SOUTH,
                net.minecraft.core.Direction.EAST)) {
            for (int dy : new int[]{-1, 0, 1, -2}) {
                var feet = pos.above(dy);
                if (safeFeet(level, feet)) return feet.immutable();
            }
        }
        return null;
    }

    static void begin(ServerPlayer player) {
        if (trips.containsKey(player.getUUID())) return;
        var settlement = OvernightSettlementTracker.peekPendingSettlement(player);
        if (settlement == null || !settlement.context().hasNightScene()) return;
        var night = settlement.context();
        int day = (night.newYear()-1)*112 + night.newSeason()*28 + night.newDay();
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        String scene = nextScene(night);
        boolean dock = EVENT.equals(scene);
        BlockPos watch;
        BlockPos sceneAnchor = null;
        BlockPos lens = null;
        BlockPos greenhouseWatch = null;
        if (valley == null || PassOutService.isKnockedOut(player) || ServerCutsceneTracker.isActive(player.getUUID())) {
            if (!dock) restoreReturn(player);
            resume(player, settlement);
            return;
        }
        if (dock && !WillyDockService.isRepairMorning(player, day)) {
            continueSettlement(player, settlement, EVENT);
            return;
        }
        if (night.witchFarm() != null) {
            var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
            var visit = farm == null || !night.witchFarm().equals(farm.getInstanceId()) ? null
                    : WitchNight.get(valley).visit(night.witchFarm(), day);
            if (visit != null && visit.pending()) {
                waitingForWitch.putIfAbsent(player.getUUID(), player.server.getTickCount());
                return;
            }
            var home = visit == null || visit.building() == null ? null
                    : BuildingWorldData.get(player.server).find(visit.building());
            if (home == null || !home.farmId().equals(farm.getInstanceId())
                    || (watch = watchNear(valley, home.manager())) == null) {
                restoreReturn(player);
                resume(player, settlement);
                return;
            }
            scene = visit.golden() ? WitchNight.GOLD : WitchNight.EVENT;
            var min = home.claim().min();
            var max = home.claim().maxExclusive();
            sceneAnchor = new BlockPos(Math.floorDiv(min.getX() + max.getX(), 2), max.getY(),
                    Math.floorDiv(min.getZ() + max.getZ(), 2));
            lens = WitchNight.camera(valley, sceneAnchor, home.facing());
        } else if (TREE_EVENT.equals(scene)) {
            watch = TREE_WATCH;
            valley.getChunkAt(LeoMountainHouse.ROOM);
            valley.getChunkAt(LeoMountainHouse.DOOR);
            valley.getChunkAt(LeoMountainHouse.ROOM.offset(8,0,0));
            if (!LeoMountainHouse.prepare(valley)) {
                restoreReturn(player);
                continueSettlement(player, settlement, TREE_EVENT);
                return;
            }
        } else if (FarmCinema.isBuildScene(scene)) {
            watch = FarmCinema.JOJA_NIGHT.equals(scene) ? WAREHOUSE_WATCH : AbandonedJojaMart.WATCH;
            valley.getChunkAt(watch.north(6));
        } else if (AbandonedJojaMart.STRIKE.equals(scene)) {
            watch = AbandonedJojaMart.WATCH;
            valley.getChunkAt(AbandonedJojaMart.WATCH);
        } else if (GreenhouseRepair.isScene(scene)) {
            var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
            if (farm != null && com.stardew.craft.greenhouse.GreenhouseBuildings.findForFarm(valley, farm.getInstanceId()) == null) {
                sceneAnchor = farm.getGreenhousePos();
                for (int dz = 14; dz <= 21; dz++) {
                    BlockPos pos = sceneAnchor.offset(10, 1, dz);
                    valley.getChunkAt(pos);
                    if (safeFeet(valley, pos)) {
                        greenhouseWatch = pos;
                        break;
                    }
                }
            }
            if (greenhouseWatch == null) {
                GreenhouseRepair.finish(valley, CommunityCenterOwnership.key(player.getUUID()));
                continueSettlement(player, settlement, night.greenhouseScene());
                return;
            }
            watch = greenhouseWatch;
        } else if (DesertBusRepair.isScene(scene)) {
            watch = DesertBusRepair.WATCH;
            valley.getChunkAt(DesertBusRepair.BUS);
        } else if (MinecartRepair.isScene(scene)) {
            watch = MinecartRepair.WATCH;
            valley.getChunkAt(MinecartRepair.POWER_UNIT);
        } else if (QuarryBridge.isScene(scene)) {
            watch = BRIDGE_WATCH;
            valley.getChunkAt(BRIDGE_WATCH);
        } else if (com.stardew.craft.mining.MountainBoulder.isScene(scene)) {
            watch = BOULDER_WATCH;
            valley.getChunkAt(BOULDER_WATCH);
            valley.getChunkAt(BOULDER_WATCH.north(6));
        } else if (GOLD_EVENT.equals(scene)) {
            watch = GOLD_WATCH;
            valley.getChunkAt(GOLD_WATCH);
        } else {
            watch = WATCH;
            valley.getChunkAt(WillyDockService.MACHINE);
            valley.getChunkAt(WillyDockService.ANCHOR);
            if (!WillyDockRooms.site(valley)) {
                com.stardew.craft.StardewCraft.LOGGER.warn("Repair night: missing authored valley dock");
                returnToFarm(player);
                continueSettlement(player, settlement, EVENT);
                return;
            }
        }
        if (player.isSleeping()) player.stopSleepInBed(true, true);
        if (!dock) rememberReturn(player);
        else WillyDockRooms.forgetVisit(player);
        long token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        // Chunk watches during teleport must already see this viewer's construction facade.
        var trip = new Trip(token, player.server.getTickCount(), false, scene, watch, sceneAnchor, lens);
        trips.put(player.getUUID(), trip);
        ModTeleport.to(player, valley, watch, 180F, 0);
        probe(player, trip);
    }

    private static String nextScene(OvernightSettlementPayload.OvernightContext night) {
        if (night.treehouse()) return TREE_EVENT;
        if (night.goldenParrotBags() > 0) return GOLD_EVENT;
        if (night.boatRepair()) return EVENT;
        if (!night.boulderScene().isEmpty()) return night.boulderScene();
        if (!night.bridgeScene().isEmpty()) return night.bridgeScene();
        if (!night.minecartScene().isEmpty()) return night.minecartScene();
        if (!night.busScene().isEmpty()) return night.busScene();
        if (!night.greenhouseScene().isEmpty()) return night.greenhouseScene();
        if (night.abandonedStrike()) return AbandonedJojaMart.STRIKE;
        return night.cinemaScene();
    }

    public static boolean watchingCinemaBuild(ServerPlayer player) {
        var trip = trips.get(player.getUUID());
        return trip != null && FarmCinema.isBuildScene(trip.event());
    }

    public static boolean beforeJojaStrike(ServerPlayer player) {
        var trip = trips.get(player.getUUID());
        return trip != null && AbandonedJojaMart.STRIKE.equals(trip.event())
                && (!trip.playing() || player.server.getTickCount() - trip.since() < 121);
    }

    public static boolean watchingBridge(ServerPlayer player) {
        var trip = trips.get(player.getUUID());
        return trip != null && QuarryBridge.isScene(trip.event());
    }

    public static boolean watchingMountainWork(ServerPlayer player) {
        var trip = trips.get(player.getUUID());
        return trip != null && com.stardew.craft.mining.MountainBoulder.isScene(trip.event())
                && (!trip.playing() || player.server.getTickCount() - trip.since()
                        < com.stardew.craft.mining.MountainBoulder.OPEN_CHANNEL_TICK);
    }

    private static void probe(ServerPlayer player, Trip trip) {
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.NightStage(
                trip.token(), trip.watch(), trip.anchor() == null ? BlockPos.ZERO : trip.anchor()));
    }

    static void ready(ServerPlayer player, long token) {
        var trip = trips.get(player.getUUID());
        if (trip == null || trip.playing || trip.token != token) return;
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || !trip.watch().closerToCenterThan(player.position(), 3)) {
            finish(player, trip.event());
            return;
        }
        if (EVENT.equals(trip.event)) WillyDockView.sync(player, false);
        if (com.stardew.craft.mining.MountainBoulder.isScene(trip.event))
            com.stardew.craft.mining.MountainStreamView.refresh(player);
        if (trip.anchor() != null) {
            BlockPos anchor = trip.anchor();
            if (trip.lens() != null) {
                var lens = trip.lens();
                PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                        "witch_camera", lens.getX() + .5, lens.getY(), lens.getZ() + .5));
                PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                        WitchNight.EVENT, anchor.getX() + .5, anchor.getY() - 1.5, anchor.getZ() + .5));
            } else {
                PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                        GreenhouseRepair.ANCHOR, anchor.getX(), anchor.getY(), anchor.getZ()));
            }
        }
        if (!ServerCutsceneTracker.startEvent(player, trip.event())) {
            finish(player, trip.event());
            return;
        }
        if (FarmCinema.isBuildScene(trip.event()))
            com.stardew.craft.npc.runtime.NpcDialogueTopicService.onCinemaBuilt(player);
        if (QuarryBridge.isScene(trip.event()))
            com.stardew.craft.npc.runtime.NpcDialogueTopicService.onQuarryBridgeRepaired(player);
        ServerCutsceneTracker.markServerMovedPlayer(player);
        trips.put(player.getUUID(), new Trip(token, player.server.getTickCount(), true, trip.event, trip.watch, trip.anchor(), trip.lens()));
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (!waitingForWitch.isEmpty() && server.getTickCount() % 10 == 0) {
            for (var id : java.util.List.copyOf(waitingForWitch.keySet())) {
                int since = waitingForWitch.remove(id);
                var player = server.getPlayerList().getPlayer(id);
                if (player == null) continue;
                var pending = OvernightSettlementTracker.peekPendingSettlement(player);
                if (pending == null || pending.context().witchFarm() == null) continue;
                if (server.getTickCount() - since > 400) {
                    restoreReturn(player);
                    resume(player, pending);
                } else {
                    begin(player);
                    waitingForWitch.replace(id, since);
                }
            }
        }
        if (trips.isEmpty()) return;
        for (var id : java.util.List.copyOf(trips.keySet())) {
            var trip = trips.get(id);
            var player = server.getPlayerList().getPlayer(id);
            if (player == null) { trips.remove(id); WillyDockView.logout(id); continue; }
            int age = server.getTickCount() - trip.since;
            if (QuarryBridge.isScene(trip.event) && trip.playing)
                com.stardew.craft.communitycenter.quarry.QuarryBridgeView.layTimber(player, age);
            if (trip.playing() && com.stardew.craft.mining.MountainBoulder.isScene(trip.event())
                    && age == com.stardew.craft.mining.MountainBoulder.OPEN_CHANNEL_TICK)
                com.stardew.craft.mining.MountainStreamView.refresh(player);
            if (GreenhouseRepair.isScene(trip.event()) && trip.playing && age == GreenhouseRepair.INSTALL_TICK)
                GreenhouseRepair.finish(player.serverLevel(), CommunityCenterOwnership.key(player.getUUID()));
            if (TREE_EVENT.equals(trip.event) && trip.playing && age == 160) LeoMountainHouse.build(player.serverLevel());
            if (age > (trip.playing ? 1200 : 400)) {
                if (trip.playing) ServerCutsceneTracker.failActiveEvent(player, "repair night timed out");
                finish(player, trip.event());
            } else if (!trip.playing && age % 10 == 0) probe(player, trip);
        }
    }

    public static void finish(ServerPlayer player, String eventId) {
        var trip = trips.get(player.getUUID());
        if (trip == null || !trip.event().equals(eventId)) return;
        trips.remove(player.getUUID());
        if (GreenhouseRepair.isScene(trip.event())) GreenhouseRepair.finish(
                player.server.getLevel(ModDimensions.STARDEW_VALLEY), CommunityCenterOwnership.key(player.getUUID()));
        if (TREE_EVENT.equals(trip.event)) {
            var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
            if (valley != null) LeoMountainHouse.build(valley);
        }
        if (EVENT.equals(trip.event)) WillyDockView.clear(player);
        if (com.stardew.craft.mining.MountainBoulder.isScene(trip.event)) {
            com.stardew.craft.mining.MountainStreamView.refresh(player);
            com.stardew.craft.npc.runtime.NpcDialogueTopicService.onCommunityBoulderRemoved(player);
        }
        if (EVENT.equals(trip.event) || !restoreReturn(player)) returnToFarm(player);
        var pending = OvernightSettlementTracker.peekPendingSettlement(player);
        if (pending != null) continueSettlement(player, pending, eventId);
    }

    private static void continueSettlement(ServerPlayer player, OvernightSettlementPayload pending, String eventId) {
        var c = pending.context();
        String boulder = com.stardew.craft.mining.MountainBoulder.isScene(eventId) ? "" : c.boulderScene();
        String bridge = QuarryBridge.isScene(eventId) ? "" : c.bridgeScene();
        String minecart = MinecartRepair.isScene(eventId) ? "" : c.minecartScene();
        String bus = DesertBusRepair.isScene(eventId) ? "" : c.busScene();
        String greenhouse = GreenhouseRepair.isScene(eventId) ? "" : c.greenhouseScene();
        boolean strike = c.abandonedStrike() && !AbandonedJojaMart.STRIKE.equals(eventId);
        String cinema = FarmCinema.isBuildScene(eventId) ? "" : c.cinemaScene();
        if (!cinema.isEmpty() || strike || !boulder.isEmpty() || !bridge.isEmpty() || !minecart.isEmpty() || !bus.isEmpty() || !greenhouse.isEmpty()) {
            var next = new OvernightSettlementPayload(pending.shippedItems(), pending.levelUps(), pending.passOutType(),
                    pending.passOutMoneyLost(), pending.passOutLostItems(), new OvernightSettlementPayload.OvernightContext(
                    c.previousDay(), c.previousSeason(), c.previousYear(), c.newDay(), c.newSeason(), c.newYear(),
                    c.previousWeather(), false, false, 0, boulder, bridge, minecart, bus, greenhouse, strike, cinema));
            OvernightSettlementTracker.storePendingSettlement(player, next);
            begin(player);
        } else resume(player, pending);
    }

    // A farmhand may sleep on the island. Keep that player's return through a disconnect/replay.
    private static final String RETURN = "stardewcraft_leo_tree_night_return";

    private static void rememberReturn(ServerPlayer player) {
        if (player.getPersistentData().contains(RETURN)) return;
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("Dimension",player.level().dimension().location().toString());
        tag.putDouble("X",player.getX()); tag.putDouble("Y",player.getY()); tag.putDouble("Z",player.getZ());
        tag.putFloat("Yaw",player.getYRot()); tag.putFloat("Pitch",player.getXRot());
        player.getPersistentData().put(RETURN,tag);
    }

    private static boolean restoreReturn(ServerPlayer player) {
        if (!player.getPersistentData().contains(RETURN)) return false;
        var tag = player.getPersistentData().getCompound(RETURN);
        var id = net.minecraft.resources.ResourceLocation.tryParse(tag.getString("Dimension"));
        player.getPersistentData().remove(RETURN);
        if (id == null) return false;
        var level = player.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,id));
        double x=tag.getDouble("X"), y=tag.getDouble("Y"), z=tag.getDouble("Z");
        if (level == null || !level.getWorldBorder().isWithinBounds(BlockPos.containing(x,y,z))) return false;
        ModTeleport.to(player,level,x,y,z,tag.getFloat("Yaw"),tag.getFloat("Pitch"));
        return true;
    }

    private static void returnToFarm(ServerPlayer player) {
        var farm = WillyDockRooms.memberFarm(player);
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (farm != null && level != null) {
            var spawn = farm.getSpawnPoint();
            var bed = com.stardew.craft.player.PlayerDataManager.getPlayerData(player).getLastSleepPoint()
                    .filter(farm::contains).filter(p -> level.getBlockState(p).is(net.minecraft.tags.BlockTags.BEDS)
                            || level.getBlockState(p).getBlock() instanceof com.stardew.craft.block.decor.BedDecorBlock);
            for (var base : java.util.List.of(bed.orElse(spawn), spawn).stream().distinct().toList()) {
                level.getChunkAt(base);
                var safe = BlockPos.findClosestMatch(base, 4, 3, p -> farm.contains(p) && level.hasChunkAt(p)
                        && safeFeet(level, p));
                if (safe.isPresent()) {
                    ModTeleport.to(player, level, safe.get(), farm.getSpawnYaw(), 0);
                    player.fallDistance = 0;
                    player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    com.stardew.craft.StardewCraft.LOGGER.info("[Willy] Returned {} to farm floor at {}",
                            player.getGameProfile().getName(), safe.get());
                    return;
                }
            }
        }
        HudHintPayload.send(player, "stardewcraft.warp.farm.unavailable");
        com.stardew.craft.StardewCraft.LOGGER.warn("[Willy] No safe farm floor for {}; keeping player at the dock", player.getUUID());
    }

    static boolean safeFeet(net.minecraft.server.level.ServerLevel level, BlockPos feet) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                && level.getFluidState(feet).isEmpty() && level.getFluidState(feet.above()).isEmpty();
    }

    private static void resume(ServerPlayer player, OvernightSettlementPayload pending) {
        var c = pending.context();
        if (GreenhouseRepair.isScene(c.greenhouseScene())) GreenhouseRepair.finish(
                player.server.getLevel(ModDimensions.STARDEW_VALLEY), CommunityCenterOwnership.key(player.getUUID()));
        var remaining = new OvernightSettlementPayload(pending.shippedItems(), pending.levelUps(), pending.passOutType(),
                pending.passOutMoneyLost(), pending.passOutLostItems(), new OvernightSettlementPayload.OvernightContext(
                c.previousDay(), c.previousSeason(), c.previousYear(), c.newDay(), c.newSeason(), c.newYear(), c.previousWeather()));
        OvernightSettlementTracker.storePendingSettlement(player, remaining);
        PacketDistributor.sendToPlayer(player, new WillyDockNetwork.NightStage(0));
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { trips.clear(); waitingForWitch.clear(); }
}
