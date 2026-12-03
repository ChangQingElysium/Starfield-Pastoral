package com.stardew.craft.gingerisland;

import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.communitycenter.quarry.QuarryBridge;
import com.stardew.craft.minecart.MinecartRepair;
import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.desert.DesertBusRepair;
import com.stardew.craft.greenhouse.GreenhouseRepair;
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
    static final BlockPos GOLD_WATCH = new BlockPos(180,62,1810);
    public static final BlockPos BRIDGE_WATCH = new BlockPos(132,81,-117);
    static final BlockPos BOULDER_WATCH = new BlockPos(74,81,-142);
    static final BlockPos TREE_WATCH = new BlockPos(38,85,-148);
    public static boolean isNightScene(String id) { return AbandonedJojaMart.STRIKE.equals(id) || GreenhouseRepair.isScene(id) || DesertBusRepair.isScene(id) || MinecartRepair.isScene(id) || QuarryBridge.isScene(id) || EVENT.equals(id) || TREE_EVENT.equals(id) || GOLD_EVENT.equals(id) || com.stardew.craft.mining.MountainBoulder.isScene(id); }

    static final BlockPos WATCH = new BlockPos(63, 28, 135);
    private record Trip(long token, int since, boolean playing, String event, BlockPos watch, BlockPos greenhouse) {
    }
    private static final Map<UUID, Trip> trips = new HashMap<>();
    private WillyRepairNight() {}

    static void begin(ServerPlayer player) {
        if (trips.containsKey(player.getUUID())) return;
        var settlement = OvernightSettlementTracker.peekPendingSettlement(player);
        if (settlement == null || !settlement.context().hasNightScene()) return;
        var night = settlement.context();
        int day = (night.newYear()-1)*112 + night.newSeason()*28 + night.newDay();
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        boolean tree = night.treehouse();
        boolean gold = night.goldenParrotBags()>0;
        boolean boulder = !night.boulderScene().isEmpty() && !night.boatRepair() && !tree && !gold;
        boolean bridge = !night.bridgeScene().isEmpty() && !night.boatRepair() && !tree && !gold && !boulder;
        boolean minecart = !night.minecartScene().isEmpty() && !night.boatRepair() && !tree && !gold && !boulder && !bridge;
        boolean bus = !night.busScene().isEmpty() && !night.boatRepair() && !tree && !gold && !boulder && !bridge && !minecart;
        boolean greenhouse = !night.greenhouseScene().isEmpty() && !night.boatRepair()
                && !tree && !gold && !boulder && !bridge && !minecart && !bus;
        boolean strike = night.abandonedStrike() && !night.boatRepair() && !tree && !gold && !boulder
                && !bridge && !minecart && !bus && !greenhouse;
        boolean dock = !strike && !tree && !gold && !boulder && !bridge && !minecart && !bus && !greenhouse;
        BlockPos greenhouseAnchor = null;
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
        if (tree) {
            valley.getChunkAt(LeoMountainHouse.ROOM);
            valley.getChunkAt(LeoMountainHouse.DOOR);
            valley.getChunkAt(LeoMountainHouse.ROOM.offset(8,0,0));
            if (!LeoMountainHouse.prepare(valley)) {
                restoreReturn(player);
                continueSettlement(player, settlement, TREE_EVENT);
                return;
            }
        } else if (strike) {
            valley.getChunkAt(AbandonedJojaMart.WATCH);
        } else if (greenhouse) {
            var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
            if (farm != null && com.stardew.craft.greenhouse.GreenhouseBuildings.findForFarm(valley, farm.getInstanceId()) == null) {
                greenhouseAnchor = farm.getGreenhousePos();
                for (int dz = 14; dz <= 21; dz++) {
                    BlockPos pos = greenhouseAnchor.offset(10, 1, dz);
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
        } else if (bus) {
            valley.getChunkAt(DesertBusRepair.BUS);
        } else if (minecart) {
            valley.getChunkAt(MinecartRepair.POWER_UNIT);
        } else if (bridge) {
            valley.getChunkAt(BRIDGE_WATCH);
        } else if (boulder) {
            valley.getChunkAt(BOULDER_WATCH);
            valley.getChunkAt(BOULDER_WATCH.north(6));
        } else if (gold) {
            valley.getChunkAt(GOLD_WATCH);
        } else {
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
        var watch = strike ? AbandonedJojaMart.WATCH : greenhouse ? greenhouseWatch : bus ? DesertBusRepair.WATCH : minecart ? MinecartRepair.WATCH : bridge ? BRIDGE_WATCH : boulder ? BOULDER_WATCH : gold ? GOLD_WATCH : tree ? TREE_WATCH : WATCH;
        ModTeleport.to(player, valley, watch, 180F, 0);
        long token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        trips.put(player.getUUID(), new Trip(token, player.server.getTickCount(), false, strike ? AbandonedJojaMart.STRIKE : greenhouse ? night.greenhouseScene() : bus ? night.busScene() : minecart ? night.minecartScene() : bridge ? night.bridgeScene() : boulder ? night.boulderScene() : gold ? GOLD_EVENT : tree ? TREE_EVENT : EVENT, watch, greenhouseAnchor));
        probe(player, trips.get(player.getUUID()));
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
                trip.token(), trip.watch(), trip.greenhouse() == null ? BlockPos.ZERO : trip.greenhouse()));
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
        if (trip.greenhouse() != null) {
            BlockPos anchor = trip.greenhouse();
            PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                    GreenhouseRepair.ANCHOR, anchor.getX(), anchor.getY(), anchor.getZ()));
        }
        if (!ServerCutsceneTracker.startEvent(player, trip.event())) {
            finish(player, trip.event());
            return;
        }
        if (QuarryBridge.isScene(trip.event()))
            com.stardew.craft.npc.runtime.NpcDialogueTopicService.onQuarryBridgeRepaired(player);
        ServerCutsceneTracker.markServerMovedPlayer(player);
        trips.put(player.getUUID(), new Trip(token, player.server.getTickCount(), true, trip.event, trip.watch, trip.greenhouse()));
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (trips.isEmpty()) return;
        var server = event.getServer();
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
            if (trip.greenhouse() != null && trip.playing && age == GreenhouseRepair.INSTALL_TICK)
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
        if (trip.greenhouse() != null) GreenhouseRepair.finish(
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
        if (strike || !boulder.isEmpty() || !bridge.isEmpty() || !minecart.isEmpty() || !bus.isEmpty() || !greenhouse.isEmpty()) {
            var next = new OvernightSettlementPayload(pending.shippedItems(), pending.levelUps(), pending.passOutType(),
                    pending.passOutMoneyLost(), pending.passOutLostItems(), new OvernightSettlementPayload.OvernightContext(
                    c.previousDay(), c.previousSeason(), c.previousYear(), c.newDay(), c.newSeason(), c.newYear(),
                    c.previousWeather(), false, false, 0, boulder, bridge, minecart, bus, greenhouse, strike));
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
    @SubscribeEvent public static void stop(ServerStoppedEvent event) { trips.clear(); }
}
