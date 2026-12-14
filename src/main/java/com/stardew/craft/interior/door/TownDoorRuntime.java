package com.stardew.craft.interior.door;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.communitycenter.CinemaAdmission;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.event.InteriorPortalInteractionEvents;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.interior.CrossDimensionTeleporter;
import com.stardew.craft.festival.nightmarket.NightMarketMermaidService;
import com.stardew.craft.festival.nightmarket.NightMarketSubmarineService;
import com.stardew.craft.interior.PamHouse;
import com.stardew.craft.interior.door.TownDoorDefinitions.Definition;
import com.stardew.craft.interior.door.TownDoorDefinitions.LegacyArea;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.ShopHoursService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import com.stardew.craft.block.decor.JojaEntryBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.stardew.craft.gingerisland.VolcanoPassages;
import com.stardew.craft.gingerisland.SoutheastBeachPassage;
import com.stardew.craft.gingerisland.ProfessorCave;
import com.stardew.craft.gingerisland.FieldOffice;
import com.stardew.craft.gingerisland.QiWalnutRoom;

/** Runtime for paired doors and their per-player cabin views. The door blocks own the lifetime. */
public final class TownDoorRuntime {
    private static final double SYNC_RANGE = 32.0;
    private static final double KEEP_OPEN_RANGE = 16.0;
    private static final net.minecraft.server.level.TicketType<BlockPos> CABIN_VIEW =
            net.minecraft.server.level.TicketType.create("stardewcraft_cabin_threshold", BlockPos::compareTo, 30);
    private static final int NPC_HOLD_OPEN_TICKS = 40;
    private static final int QUIET_BLOCK_UPDATE = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Door transitions must reach both the client block map and the neighboring shape cache. */
    private static final int DOOR_BLOCK_UPDATE = Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<ServerLevel, TownDoorRuntime> LEVELS = ServerScopedState.track("TownDoorRuntime.LEVELS", new IdentityHashMap<>());

    private final Map<Integer, PairState> pairs = new LinkedHashMap<>();
    private final Map<UUID, TownDoorNetwork.State> sentStates = new HashMap<>();
    private static final Definition TREEHOUSE = TownDoorDefinitions.ALL.stream()
            .filter(d -> d.name().equals("leo_treehouse")).findFirst().orElseThrow();
    /** Town doors on the authored island; every farm instance has its own translated pair. */
    private static final List<Definition> ISLAND_DOORS = TownDoorDefinitions.ALL.stream()
            .filter(d -> d.name().equals("leo_treehouse") || d.name().equals("island_farmhouse")
                    || d.name().equals("qi_walnut_room")).toList();
    private record IslandDoor(BlockPos site, int id) {}
    private final Map<IslandDoor,PairState> islandDoors = new HashMap<>();
    private record CinemaExit(CinemaAdmission venue, TownDoorNetwork.Cross crossing, Vec3 waitingPosition) {}
    private final Map<UUID, CinemaExit> cinemaExits = new HashMap<>();
    private final Map<UUID, Integer> sequences = new HashMap<>();

    private TownDoorRuntime(ServerLevel level) {
        if (level.dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION) return;
        for (Definition definition : TownDoorDefinitions.ALL) {
            if (level.dimension() != ModDimensions.STARDEW_VALLEY && !definition.name().equals("leo_treehouse")) continue;
            pairs.put(definition.id(), new PairState(definition));
        }
    }

    public static void register(IEventBus bus) {
        bus.addListener(TownDoorNetwork::register);
        MinecraftForge.EVENT_BUS.addListener(TownDoorRuntime::tick);
        MinecraftForge.EVENT_BUS.addListener(TownDoorRuntime::interact);
        MinecraftForge.EVENT_BUS.addListener(TownDoorRuntime::unload);
        MinecraftForge.EVENT_BUS.addListener(CabinDoorViews::chunkSent);
        MinecraftForge.EVENT_BUS.addListener(AbandonedJojaMart::chunkSent);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> LEVELS.values().forEach(runtime -> {
            if (event.getEntity() instanceof ServerPlayer player) CabinDoorViews.clear(player);
            runtime.sentStates.remove(event.getEntity().getUUID());
            runtime.sequences.remove(event.getEntity().getUUID());
            runtime.cinemaExits.remove(event.getEntity().getUUID());
        }));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                CabinDoorViews.clear(player);
                LEVELS.values().forEach(runtime -> runtime.cinemaExits.remove(player.getUUID()));
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) com.stardew.craft.client.interior.TownDoorClient.register(bus);
        StardewCraft.LOGGER.info("[TOWN-DOOR] {} native doorway pairs enabled; no portal entity or external engine",
                TownDoorDefinitions.ALL.size());
    }

    private static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !VolcanoPassages.portalWorld(level) && level.dimension() != Level.OVERWORLD) return;
        TownDoorRuntime runtime = LEVELS.computeIfAbsent(level, TownDoorRuntime::new);
        if (level.dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION) {
            runtime.tickIslandDoors(level);
        } else {
            runtime.updatePamHouse(level);
            if (level.dimension() == ModDimensions.STARDEW_VALLEY && level.getGameTime() % 5 == 0)
                runtime.updateFarmhouses(level);
        }
        for (PairState pair : runtime.pairs.values()) {
            runtime.tickPair(level, pair);
            if (TownDoorDefinitions.isFarmhouse(pair.definition.id())) keepPlayersOnInteriorFloor(level, pair.connection);
        }
        if (level.getGameTime() % 5 == 0) runtime.sync(level);
    }

    private void updateFarmhouses(ServerLevel level) {
        var active = new java.util.HashSet<Integer>();
        for (var player : level.players()) {
            for (var definition : nearbyHouses(player)) {
                active.add(definition.id());
                trackHouse(level, definition);
                if (TownDoorDefinitions.usesRemoteView(definition.id())) {
                    var outside = definition.outsideDoors().get(0);
                    var inside = definition.insideDoors().get(0);
                    var opposite = outside.closerToCenterThan(player.position(), SYNC_RANGE) ? inside : outside;
                    if (!com.stardew.craft.interior.door.CabinDoorViews.contains(player, new net.minecraft.world.level.ChunkPos(opposite)))
                        level.getChunkSource().addRegionTicket(CABIN_VIEW, new net.minecraft.world.level.ChunkPos(opposite), 1, opposite);
                }
            }
        }
        pairs.entrySet().removeIf(entry -> {
            if (!TownDoorDefinitions.isFarmDoor(entry.getKey()) || active.contains(entry.getKey())) return false;
            var pair = entry.getValue();
            if (pair.open && chunksLoaded(level, pair.definition)) setOpen(level, pair, false);
            return true;
        });
    }

    private static List<Definition> nearbyHouses(ServerPlayer player) {
        var houses = new ArrayList<>(com.stardew.craft.farm.CabinRoom.nearby(player));
        houses.addAll(com.stardew.craft.farm.SlimeHutchRoom.nearby(player));
        var main = com.stardew.craft.farm.FarmhouseInterior.doorway(player);
        if (main != null) houses.add(main);
        var greenhouse = com.stardew.craft.greenhouse.GreenhouseBuildings.doorway(player);
        if (greenhouse != null) houses.add(greenhouse);
        return houses;
    }

    private void trackHouse(ServerLevel level, Definition definition) {
        var old = pairs.get(definition.id());
        if (old != null && old.definition.equals(definition)) return;
        var pair = new PairState(definition);
        if (old != null) {
            if (old.open && chunksLoaded(level, old.definition) && validDoors(level, old.definition)) setOpen(level, old, false);
            pair.revision = old.revision + 1;
        }
        pairs.put(definition.id(), pair);
    }

    private void tickIslandDoors(ServerLevel level) {
        var active = new java.util.HashSet<IslandDoor>();
        for (var player : level.players()) {
            var offset = com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, player.blockPosition());
            var here = player.position().subtract(Vec3.atLowerCornerOf(offset));
            for (var door : ISLAND_DOORS) {
                var mouth = door.authoredConnection();
                if (Math.min(here.distanceToSqr(mouth.inside()), here.distanceToSqr(mouth.outside())) > SYNC_RANGE * SYNC_RANGE) continue;
                var key = new IslandDoor(offset, door.id());
                if (active.add(key)) tickPair(level, islandPair(key, door));
            }
        }
        islandDoors.entrySet().removeIf(entry -> {
            if (active.contains(entry.getKey())) return false;
            var pair = entry.getValue();
            if (pair.open && chunksLoaded(level,pair.definition)) setOpen(level,pair,false);
            return true;
        });
    }

    private PairState islandPair(IslandDoor key, Definition authored) {
        return islandDoors.computeIfAbsent(key, k -> new PairState(authored.translated(k.site())));
    }

    private static Definition islandDoorAt(BlockPos authored) {
        for (var door : ISLAND_DOORS) if (door.containsDoor(authored)) return door;
        return null;
    }

    private java.util.Collection<PairState> playerPairs(ServerPlayer player) {
        if (player.level().dimension() != com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION) return pairs.values();
        var offset = com.stardew.craft.gingerisland.IslandInstanceSlots.translation(player.level(),player.blockPosition());
        var here = new java.util.ArrayList<PairState>();
        islandDoors.forEach((key, pair) -> { if (key.site().equals(offset)) here.add(pair); });
        return here;
    }

    private void updatePamHouse(ServerLevel level) {
        var definition = TownDoorDefinitions.PAM_HOUSE;
        var current = pairs.get(definition.id());
        if (current == null || current.definition == definition) return;
        PamHouse.installIfReady(level);
        if (!PamHouse.installed(level)) return;
        if (current.prepared && current.open) setOpen(level, current, false);
        var replacement = new PairState(definition);
        replacement.revision = current.revision + 1;
        pairs.put(definition.id(), replacement);
    }

    private void tickPair(ServerLevel level, PairState pair) {
        if (pair.definition.id() == TownDoorDefinitions.NIGHT_MARKET_SUBMARINE) {
            boolean ready = chunksLoaded(level,pair.definition) && NightMarketSubmarineService.installed(level)
                    && com.stardew.craft.festival.FestivalService.isPassiveVenuePresent(level,"NightMarket");
            boolean open = ready && NightMarketSubmarineService.docked(level);
            if (ready != pair.prepared || open != pair.open) pair.revision++;
            pair.prepared = ready;
            pair.open = open;
            if (ready) NightMarketSubmarineService.updateHatches(level,open);
            return;
        }
        boolean playerNearby = level.players().stream().anyMatch(player -> nearby(player, pair.connection, SYNC_RANGE));
        boolean npcHoldingOpen = pair.npcHoldOpenUntil >= level.getGameTime();
        if (!playerNearby && !npcHoldingOpen) {
            if (pair.prepared && pair.open) setOpen(level, pair, false);
            return;
        }
        if (!chunksLoaded(level, pair.definition)) {
            if (pair.prepared) {
                pair.prepared = false;
                pair.revision++;
            }
            return;
        }
        if (!pair.prepared) {
            pair.prepared = prepareDoorway(level, pair.definition);
            if (pair.prepared) {
                pair.connection = connection(level, pair.definition);
                pair.open = allDoorsOpen(level, pair.definition);
                pair.revision++;
            }
        }
        if (!pair.prepared) return;
        if (!validDoors(level, pair.definition)) {
            pair.prepared = false;
            pair.revision++;
            return;
        }
        if (TownDoorDefinitions.isFarmhouse(pair.definition.id())) updateFarmhousePower(level, pair);
        if (pair.definition.name().equals("leo_treehouse") && !pair.open
                && level.players().stream().anyMatch(player -> nearby(player, pair.connection, 4)
                        && canTraverse(player, pair, true))) setOpen(level, pair, true);
        if (pair.open && QiWalnutRoom.ENTER.equals(pair.definition.enterTarget())
                && QiWalnutRoom.closedReason(level, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors())) != null) setOpen(level, pair, false);
        if (pair.open && !npcHoldingOpen
                && level.players().stream().noneMatch(player -> nearby(player, pair.connection, KEEP_OPEN_RANGE))) {
            setOpen(level, pair, false);
        }
        if (pair.pendingClose) setOpen(level, pair, false);
        // The pair state is authoritative. Repair a missed half-door or a missed side instead
        // of deriving a new pair state from one lower half. A client can otherwise remain stale
        // forever because the server sees the two lower blocks as already open.
        else if (!allDoorHalvesMatch(level, pair.definition, pair.open)) setOpen(level, pair, pair.open);
        DoorConnection current = connection(level, pair.definition);
        if (!pair.connection.equals(current)) {
            pair.connection = current;
            pair.revision++;
        }
    }

    private void updateFarmhousePower(ServerLevel level, PairState pair) {
        BlockPos outside = com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors());
        BlockPos inside = com.stardew.craft.port.PortJava.getFirst(pair.definition.insideDoors());
        boolean outsidePowered = doorPowered(level, outside);
        boolean insidePowered = doorPowered(level, inside);
        long now = level.getGameTime();
        if (outsidePowered || insidePowered) {
            // Only admit a signal on a side a nearby player is allowed to open.
            boolean allowed = level.players().stream().anyMatch(player ->
                    outsidePowered && outside.closerToCenterThan(player.position(), KEEP_OPEN_RANGE)
                            && authorizeOpen(player, pair, true, false)
                    || insidePowered && inside.closerToCenterThan(player.position(), KEEP_OPEN_RANGE)
                            && authorizeOpen(player, pair, false, false));
            if (allowed) {
                pair.powerHoldUntil = now + 6;
                if (!pair.open || pair.pendingClose) {
                    setOpen(level, pair, true);
                    sync(level);
                }
                return;
            }
        }
        if (pair.powerHoldUntil != Long.MIN_VALUE && now >= pair.powerHoldUntil
                && now > pair.npcHoldOpenUntil) {
            pair.powerHoldUntil = Long.MIN_VALUE;
            setOpen(level, pair, false);
            sync(level);
        }
    }

    private static boolean doorPowered(ServerLevel level, BlockPos lower) {
        return level.hasNeighborSignal(lower) || level.hasNeighborSignal(lower.above());
    }

    private static boolean chunksLoaded(ServerLevel level, Definition definition) {
        for (BlockPos pos : concat(definition.outsideDoors(), definition.insideDoors())) {
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
        }
        return true;
    }

    private static boolean nearby(ServerPlayer player, DoorConnection connection, double range) {
        double rangeSqr = range * range;
        return player.position().distanceToSqr(connection.outside()) < rangeSqr
                || player.position().distanceToSqr(connection.inside()) < rangeSqr;
    }

    private static boolean closedStorefront(ServerPlayer player, PairState pair) {
        return pair.definition.name().equals("joja_mart")
                && (CommunityCenterOwnership.hasReopened(player) || AbandonedJojaMart.canEnter(player));
    }

    private static boolean nearbyStoreInterior(ServerPlayer p, PairState pair) {
        return p.position().distanceToSqr(pair.connection.inside()) < p.position().distanceToSqr(pair.connection.outside());
    }

    private void sync(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            List<TownDoorNetwork.DoorState> visible = new ArrayList<>();
            boolean ruins = false;
            if (level.dimension() == ModDimensions.STARDEW_VALLEY && nearby(player, AbandonedJojaMart.DOOR, SYNC_RANGE)) {
                ruins = AbandonedJojaMart.prepareView(player);
                boolean leavingRuins = AbandonedJojaMart.canReturn(player);
                AbandonedJojaMart.updateBlocks(player, ruins);
                if (ruins || leavingRuins) {
                    boolean movable = canCrossMouth(player);
                    visible.add(new TownDoorNetwork.DoorState(AbandonedJojaMart.PORTAL, 1, true,
                            movable && ruins, movable, AbandonedJojaMart.DOOR));
                }
            }
            for (var venue : CinemaAdmission.values()) {
                if (!nearby(player, venue.door, SYNC_RANGE)) continue;
                boolean enter = venue.canEnter(player), unlatched = venue.returnDoorOpen(player);
                boolean exit = unlatched && venue.inside(player);
                visible.add(new TownDoorNetwork.DoorState(venue.portal, 1, enter || unlatched,
                        enter && canCrossMouth(player), exit && canCrossMouth(player), venue.door));
            }
            for (PairState pair : playerPairs(player)) {
                if (!pair.prepared || !nearby(player, pair.connection, SYNC_RANGE)) continue;
                if (!nearbyStoreInterior(player, pair) && closedStorefront(player, pair)) continue;
                boolean sharesTerrain = pair.open || TownDoorDefinitions.usesRemoteView(pair.definition.id());
                visible.add(new TownDoorNetwork.DoorState(pair.definition.id(), pair.revision, pair.open,
                        sharesTerrain && canTraverse(player, pair, true),
                        sharesTerrain && canTraverse(player, pair, false), pair.connection));
            }
            for (int id=VolcanoPassages.SOUTH_PORTAL_ID; VolcanoPassages.portalWorld(level) && id<=FieldOffice.PORTAL_ID; id++) {
                var mouth=passagePortal(player,id,true);
                if (mouth==null) continue;
                boolean traverse = canCrossMouth(player);
                visible.add(new TownDoorNetwork.DoorState(id, 1, true, traverse, traverse, mouth));
            }
            if (level.dimension() == ModDimensions.STARDEW_VALLEY) CabinDoorViews.update(player,visible);
            TownDoorNetwork.State state = new TownDoorNetwork.State(visible);
            TownDoorNetwork.State previous = sentStates.get(player.getUUID());
            if (visible.isEmpty() && previous == null) continue;
            if (!state.equals(previous)) PacketDistributor.sendToPlayer(player, state);
            if (visible.isEmpty()) sentStates.remove(player.getUUID());
            else sentStates.put(player.getUUID(), state);
        }
    }

    private static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION) {
            var offset = com.stardew.craft.gingerisland.IslandInstanceSlots.translation(event.getLevel(), event.getPos());
            var door = islandDoorAt(event.getPos().subtract(offset));
            if (door == null || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof DoorBlock)) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            // The treehouse opens by proximity; the farmhouse and Qi's room open on use, as on the authored island.
            if (door == TREEHOUSE || !(event.getEntity() instanceof ServerPlayer player)
                    || ServerCutsceneTracker.isActive(player.getUUID())) return;
            var level = player.serverLevel();
            TownDoorRuntime runtime = LEVELS.computeIfAbsent(level, TownDoorRuntime::new);
            PairState pair = runtime.islandPair(new IslandDoor(offset, door.id()), door);
            if (!runtime.ensurePrepared(level, pair)) return;
            boolean entering = pair.definition.isOutsideDoor(event.getPos());
            if (entering && QiWalnutRoom.ENTER.equals(pair.definition.enterTarget())
                    && ShopHoursService.blockClosedPortal(player, pair.definition.enterTarget())) return;
            if (!pair.open && !authorizeOpen(player, pair, entering, true)) return;
            if (pair.open && pair.powerHoldUntil > level.getGameTime()) return;
            runtime.setOpen(level, pair, !pair.open);
            runtime.sync(level);
            return;
        }
        Definition definition = findDoor(event.getPos());
        if (definition == null && event.getEntity() instanceof ServerPlayer player
                && event.getLevel().dimension() == ModDimensions.STARDEW_VALLEY
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof DoorBlock) {
            for (var home : nearbyHouses(player)) {
                if (!home.containsDoor(event.getPos())) continue;
                definition = home;
                LEVELS.computeIfAbsent(player.serverLevel(), TownDoorRuntime::new).trackHouse(player.serverLevel(), home);
                break;
            }
        }
        if (event.getLevel().dimension() != ModDimensions.STARDEW_VALLEY && !(definition != null
                && definition.name().equals("leo_treehouse") && event.getLevel().dimension() == Level.OVERWORLD)) return;
        var block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (definition == null || !(block instanceof DoorBlock || block instanceof JojaEntryBlock)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TownDoorRuntime runtime = LEVELS.computeIfAbsent(player.serverLevel(), TownDoorRuntime::new);
        PairState pair = runtime.pairs.get(definition.id());
        if (pair == null || ServerCutsceneTracker.isActive(player.getUUID())) return;
        if (!pair.definition.containsDoor(event.getPos())) {
            if (pair.definition == TownDoorDefinitions.PAM_HOUSE) {
                InteriorPortalInteractionEvents.leaveFormerPamTrailer(player);
            }
            return;
        }
        if (!runtime.ensurePrepared(player.serverLevel(), pair) || definition.name().equals("leo_treehouse")) return;
        boolean entering = definition.isOutsideDoor(event.getPos());
        if (entering && (QiWalnutRoom.ENTER.equals(definition.enterTarget()) || "adventurer_guild".equals(definition.name()))
                && ShopHoursService.blockClosedPortal(player, definition.enterTarget())) return;
        if ((!pair.open || TownDoorDefinitions.isFarmDoor(pair.definition.id()))
                && !authorizeOpen(player, pair, entering, true)) return;
        if (pair.open && pair.powerHoldUntil > player.serverLevel().getGameTime()) return;
        runtime.setOpen(player.serverLevel(), pair, !pair.open);
        runtime.sync(player.serverLevel());
    }

    /** Converts a surviving legacy trigger interaction into opening its authored door. */
    public static void handleLegacyInteraction(ServerPlayer player, String targetId) {
        String normalized = targetId.startsWith("sdv_portal_target:")
                ? targetId.substring("sdv_portal_target:".length()) : targetId;
        Definition definition = TownDoorDefinitions.ALL.stream()
                .filter(pair -> pair.enterTarget().equals(normalized) || pair.exitTarget().equals(normalized))
                .findFirst().orElse(null);
        if (normalized.equals("greenhouse_enter") || normalized.equals("greenhouse_exit")) {
            definition = com.stardew.craft.greenhouse.GreenhouseBuildings.doorway(player);
            if (definition == null) return;
            var leaf = normalized.equals("greenhouse_enter") ? definition.outsideDoors() : definition.insideDoors();
            if (!com.stardew.craft.port.PortJava.getFirst(leaf).closerToCenterThan(player.position(), 6)) return;
            LEVELS.computeIfAbsent(player.serverLevel(), TownDoorRuntime::new).trackHouse(player.serverLevel(), definition);
        }
        if (definition == null) return;
        TownDoorRuntime runtime = LEVELS.computeIfAbsent(player.serverLevel(), TownDoorRuntime::new);
        PairState pair = runtime.pairs.get(definition.id());
        boolean entering = definition.enterTarget().equals(normalized);
        if (!entering && pair != null && pair.definition == TownDoorDefinitions.PAM_HOUSE
                && PamHouse.inFormerInterior(player.blockPosition())) {
            InteriorPortalInteractionEvents.leaveFormerPamTrailer(player);
            return;
        }
        if (pair != null && runtime.ensurePrepared(player.serverLevel(), pair) && authorizeOpen(player, pair, entering, true)) {
            runtime.setOpen(player.serverLevel(), pair, true);
            runtime.sync(player.serverLevel());
        }
    }

    /** Lets an NPC schedule use a native town door without entering the player traversal protocol. */
    public static boolean openForNpc(ServerLevel level, BlockPos doorPos) {
        if (!VolcanoPassages.portalWorld(level)) return false;
        TownDoorRuntime runtime = LEVELS.computeIfAbsent(level, TownDoorRuntime::new);
        PairState pair;
        if (level.dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION) {
            var offset = com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level,doorPos);
            var door = islandDoorAt(doorPos.subtract(offset));
            if (door == null) return false;
            pair = runtime.islandPair(new IslandDoor(offset, door.id()), door);
        } else pair = runtime.nearbyDoor(doorPos);
        if (pair == null) return false;
        if (!runtime.ensurePrepared(level, pair)) return false;
        pair.npcHoldOpenUntil = Math.max(pair.npcHoldOpenUntil,
                level.getGameTime() + NPC_HOLD_OPEN_TICKS);
        if (!pair.open || !allDoorsOpen(level, pair.definition)) {
            runtime.setOpen(level, pair, true);
            runtime.sync(level);
        }
        return pair.open;
    }

    private boolean ensurePrepared(ServerLevel level, PairState pair) {
        // The submarine aperture is driven by the voyage, never by a use action or an NPC.
        if (pair.definition.id() == TownDoorDefinitions.NIGHT_MARKET_SUBMARINE) return false;
        if (!pair.prepared && chunksLoaded(level, pair.definition)) {
            pair.prepared = prepareDoorway(level, pair.definition);
            if (pair.prepared) {
                pair.connection = connection(level, pair.definition);
                pair.open = allDoorsOpen(level, pair.definition);
                pair.revision++;
            }
        }
        return pair.prepared;
    }

    private static boolean canTraverse(ServerPlayer player, PairState pair, boolean entering) {
        if (entering && closedStorefront(player, pair)) return false;
        if (!player.isAlive() || ServerCutsceneTracker.isActive(player.getUUID())
                || player.isPassenger() || player.isVehicle()) return false;
        if (ActiveFestivalHandlers.isParticipant(player)) return false;
        if (pair.definition.id() == TownDoorDefinitions.MERMAID_BOAT) return NightMarketMermaidService.canCross(player, entering, false);
        if (pair.definition.id() == TownDoorDefinitions.NIGHT_MARKET_SUBMARINE) return NightMarketSubmarineService.canCross(player, entering, false);
        if (entering && TownDoorDefinitions.isHutch(pair.definition.id()))
            return com.stardew.craft.farm.SlimeHutchRoom.canEnter(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
        if (entering && TownDoorDefinitions.isGreenhouse(pair.definition.id()))
            return com.stardew.craft.greenhouse.GreenhouseBuildings.canEnter(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
        if (entering && TownDoorDefinitions.isCabin(pair.definition.id())) return mayEnterCabin(player, pair);
        if (entering && TownDoorDefinitions.isFarmhouse(pair.definition.id()))
            return com.stardew.craft.farm.FarmhouseInterior.canEnter(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()))
                    && !com.stardew.craft.farm.FarmhouseInterior.walkIntoOldShell(player,com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
        if (entering) {
            return ShopHoursService.closedPortalReason(player, pair.definition.enterTarget()) == null;
        }
        if ("museum_exit".equals(pair.definition.exitTarget())) {
            return !com.stardew.craft.museum.MuseumDonationData.get(player.serverLevel())
                    .isDonationModeActive(player.getUUID());
        }
        if ("wizard_tower_exit".equals(pair.definition.exitTarget())) {
            var farm = com.stardew.craft.farm.FarmInstanceRegistry.get().getFarmForPlayer(player.getUUID());
            return (farm == null || farm.isInitialized()) && !wizardReturnsToOverworld(player);
        }
        return true;
    }

    private static boolean mayEnterCabin(ServerPlayer player, PairState pair) {
        var outside = com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors());
        var farm = com.stardew.craft.farm.FarmhouseInterior.farmAt(player.serverLevel(), outside);
        if (farm == null || !player.isAlive() || player.isPassenger() || player.isVehicle()) return false;
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.peek(player.server);
        if (buildings == null) return false;
        var id = buildings.occupying(player.level().dimension().location(), outside);
        var room = id == null ? null : buildings.cabinRoom(id);
        return room != null && room.slot() == -1-pair.definition.id() && !buildings.hiddenForMove(id)
                && buildings.transfer(id) == null && com.stardew.craft.farm.FarmPermissionManager.get().canVisit(farm.getOwnerUUID(), player.getUUID());
    }

    private static boolean authorizeOpen(ServerPlayer player, PairState pair, boolean entering, boolean notify) {
        if (entering && closedStorefront(player, pair)) return false;
        if (ActiveFestivalHandlers.isParticipant(player)) return false;
        if (pair.definition.id() == TownDoorDefinitions.MERMAID_BOAT) return NightMarketMermaidService.canCross(player, entering, notify);
        if (pair.definition.id() == TownDoorDefinitions.NIGHT_MARKET_SUBMARINE) return NightMarketSubmarineService.canCross(player, entering, notify);
        if (entering && TownDoorDefinitions.isHutch(pair.definition.id()))
            return com.stardew.craft.farm.SlimeHutchRoom.canEnter(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
        if (entering && TownDoorDefinitions.isGreenhouse(pair.definition.id()))
            return com.stardew.craft.greenhouse.GreenhouseBuildings.canEnter(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
        if (entering && TownDoorDefinitions.isCabin(pair.definition.id())) return mayEnterCabin(player, pair);
        if (entering && TownDoorDefinitions.isFarmhouse(pair.definition.id()))
            return player.isAlive() && !player.isPassenger() && !player.isVehicle()
                    && com.stardew.craft.farm.FarmhouseInterior.canEnter(player,com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
        if (entering) {
            if ("mayor_house_enter".equals(pair.definition.enterTarget())) {
                if (player.getPersistentData().getBoolean("stardewcraft_auction_enter_house_once")) {
                    player.getPersistentData().remove("stardewcraft_auction_enter_house_once");
                } else if (com.stardew.craft.auction.AuctionService.tryOpenAuctionEntryChoice(player)) {
                    return false;
                }
            }
            return notify ? !ShopHoursService.blockClosedPortal(player, pair.definition.enterTarget())
                    : ShopHoursService.closedPortalReason(player, pair.definition.enterTarget()) == null;
        }
        if ("museum_exit".equals(pair.definition.exitTarget())
                && com.stardew.craft.museum.MuseumDonationData.get(player.serverLevel())
                .isDonationModeActive(player.getUUID())) {
            if (notify) PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload(
                            "gunther", "stardewcraft.npc.gunther.donation_exit_blocked", 0));
            return false;
        }
        if ("wizard_tower_exit".equals(pair.definition.exitTarget())) {
            var farm = com.stardew.craft.farm.FarmInstanceRegistry.get().getFarmForPlayer(player.getUUID());
            if (farm != null && !farm.isInitialized()) return false;
            if (wizardReturnsToOverworld(player)) {
                if (notify) CrossDimensionTeleporter.wizardInteriorToOverworld(player);
                return false;
            }
        }
        return true;
    }

    private static boolean wizardReturnsToOverworld(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        return !data.isWizardQuestComplete() && Level.OVERWORLD.equals(data.getWizardSourceDimension());
    }

    private static DoorConnection passagePortal(ServerPlayer player, int id, boolean prepareNearby) {
        if (player.level().dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION)
            return VolcanoPassages.passagePortal(player, id, prepareNearby);
        if (id == FieldOffice.PORTAL_ID) return FieldOffice.portal(player);
        if (id == ProfessorCave.PORTAL_ID) return ProfessorCave.portal(player, prepareNearby);
        return id == SoutheastBeachPassage.COVE_PORTAL_ID ? SoutheastBeachPassage.covePortal(player)
                : VolcanoPassages.passagePortal(player, id, prepareNearby);
    }

    private static boolean canCrossMouth(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle()
                && !ServerCutsceneTracker.isActive(player.getUUID());
    }

    public static void cross(ServerPlayer player, TownDoorNetwork.Cross request) {
        TownDoorRuntime runtime = LEVELS.get(player.serverLevel());
        PairState pair = runtime == null ? null : runtime.playerPairs(player).stream()
                .filter(row -> row.definition.id() == request.doorId()).findFirst().orElse(null);
        boolean accepted = pair != null && pair.prepared && pair.open
                && request.revision() == pair.revision
                && request.sequence() > runtime.sequences.getOrDefault(player.getUUID(), 0)
                && canTraverse(player, pair, request.entering())
                && validateAndMove(player, pair.connection, request);
        if (runtime != null && request.doorId() >= VolcanoPassages.SOUTH_PORTAL_ID && request.doorId()<=FieldOffice.PORTAL_ID
                && request.sequence() > runtime.sequences.getOrDefault(player.getUUID(), 0)
                && request.revision() == 1 && canCrossMouth(player)) {
            var link = passagePortal(player,request.doorId(),false);
            accepted = link != null && validateAndMove(player, link, request);
        }
        if (runtime != null && request.doorId() == AbandonedJojaMart.PORTAL && request.revision() == 1
                && request.sequence() > runtime.sequences.getOrDefault(player.getUUID(), 0)
                && canCrossMouth(player) && nearby(player, AbandonedJojaMart.DOOR, 5)
                && (request.entering() ? AbandonedJojaMart.prepareView(player) : AbandonedJojaMart.canReturn(player))) {
            accepted = validateAndMove(player, AbandonedJojaMart.DOOR, request);
            if (accepted) {
                if (request.entering()) InteriorPortalInteractionEvents.markInteriorEnter(player);
                else InteriorPortalInteractionEvents.clearInteriorState(player);
                player.getPersistentData().putLong("stardewcraft_last_portal_tick", player.level().getGameTime());
            }
        }
        boolean askToLeave = false;
        var venue = CinemaAdmission.forPortal(request.doorId());
        if (runtime != null && venue != null && request.revision() == 1 && canCrossMouth(player)
                && request.sequence() > runtime.sequences.getOrDefault(player.getUUID(), 0)
                && (request.entering() ? venue.canEnter(player) : venue.inside(player) && venue.returnDoorOpen(player))) {
            if (!request.entering() && venue.needsExitQuestion(player)) {
                if (validApproach(player, venue.door, request)) {
                    // Stop on the lobby side so staying leaves a fresh, walkable threshold.
                    var door = venue.door;
                    Vec3 source = request.before();
                    double setback = Math.max(0, .55 - door.distance(source, false));
                    Vec3 wait = source.subtract(door.direction(false).scale(setback));
                    if (!player.level().noCollision(player, player.getBoundingBox().move(wait.subtract(player.position())))) wait = player.position();
                    player.setPos(wait);
                    player.setDeltaMovement(Vec3.ZERO);
                    askToLeave = true;
                    runtime.cinemaExits.put(player.getUUID(), new CinemaExit(venue, request, wait));
                }
            } else {
                accepted = validateAndMove(player, venue.door, request);
                if (accepted) venue.crossed(player, request.entering());
            }
        }
        if (runtime != null) runtime.sequences.merge(player.getUUID(), request.sequence(), Math::max);
        PacketDistributor.sendToPlayer(player, new TownDoorNetwork.Ack(request.sequence(), accepted));
        if (accepted) {
            if (pair != null) afterCross(player, pair, request.entering());
            if (request.needsPositionSync()) {
                if (player.connection instanceof DoorMovementQueue queue) queue.stardewcraft$discardDoorMoves();
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            } else if (player.connection instanceof DoorMovementQueue queue) queue.stardewcraft$flushDoorMoves();
        } else {
            boolean returned = pair != null && TownDoorDefinitions.isFarmhouse(pair.definition.id())
                    && canCrossMouth(player) && nearThreshold(player, pair.connection, request.entering())
                    && returnToFloor(player, pair.connection, request.entering());
            if (!returned) {
                if (player.connection instanceof DoorMovementQueue queue) queue.stardewcraft$discardDoorMoves();
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            }
            if (askToLeave)
                PacketDistributor.sendToPlayer(player, new TownDoorNetwork.CinemaExitQuestion(request.sequence()));
        }
    }

    static void answerCinemaExit(ServerPlayer player, TownDoorNetwork.CinemaExitAnswer answer) {
        var runtime = LEVELS.get(player.serverLevel());
        if (runtime == null) return;
        var pending = runtime.cinemaExits.get(player.getUUID());
        if (pending == null || answer.sequence() != pending.crossing.sequence()) return;
        runtime.cinemaExits.remove(player.getUUID());
        if (!answer.leave() || runtime.sequences.getOrDefault(player.getUUID(), 0) != answer.sequence()
                || !canCrossMouth(player) || !pending.venue.inside(player) || !pending.venue.hasVisit(player)
                || player.distanceToSqr(pending.waitingPosition) > 1.5 * 1.5) return;
        if (moveThrough(player, pending.venue.door, pending.crossing)) {
            pending.venue.crossed(player, false);
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        }
    }

    private static void afterCross(ServerPlayer player, PairState pair, boolean entering) {
        if (pair.definition.id() == TownDoorDefinitions.NIGHT_MARKET_SUBMARINE) {
            NightMarketSubmarineService.crossed(player, entering);
            return;
        }
        if (pair.definition.id() == TownDoorDefinitions.MERMAID_BOAT) {
            NightMarketMermaidService.crossed(player, entering);
            return;
        }
        if (entering) {
            if (pair.definition.name().equals("leo_treehouse"))
                com.stardew.craft.gingerisland.HutFirstParrot.prepare(player.serverLevel(), com.stardew.craft.gingerisland.IslandInstanceSlots.translation(player.level(),player.blockPosition()));
            InteriorPortalInteractionEvents.markInteriorEnter(player);
            if (TownDoorDefinitions.isGreenhouse(pair.definition.id()))
                com.stardew.craft.manager.FertilizerManager.get(player.serverLevel()).syncAllFertilizersToPlayer(player);
            if (TownDoorDefinitions.isFarmhouse(pair.definition.id()))
                com.stardew.craft.cutscene.server.FarmArrivalScene.crossedFarmhouseEntry(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.insideDoors()));
            if (TownDoorDefinitions.isFarmhouse(pair.definition.id()) && !TownDoorDefinitions.isCabin(pair.definition.id()))
                com.stardew.craft.farm.GrandpaEvaluation.enterHouse(player);
            com.stardew.craft.npc.runtime.TownVisitGreetings.onEnter(player, pair.definition.name());
            if (pair.definition.name().equals("marnie_ranch")) {
                com.stardew.craft.npc.runtime.MarnieRanchGreeting.onEnter(player);
            } else if (pair.definition.name().equals("adventurer_guild")) {
                com.stardew.craft.shop.MarlonService.onGuildEntry(player);
            } else if (pair.definition.name().equals("saloon")) {
                com.stardew.craft.shop.SaloonService.onEnter(player);
            }
            if ("wizard_tower_enter".equals(pair.definition.enterTarget())) {
                PlayerDataManager.getPlayerData(player).setWizardSourceDimension(ModDimensions.STARDEW_VALLEY);
                com.stardew.craft.interior.WizardQuestHandler.completeMeetWizardQuest(player);
            }
        } else {
            if (TownDoorDefinitions.isFarmhouse(pair.definition.id()))
                com.stardew.craft.cutscene.server.FarmArrivalScene.crossedFarmhouseExit(player, com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors()));
            InteriorPortalInteractionEvents.clearInteriorState(player);
        }
        player.getPersistentData().putLong("stardewcraft_last_portal_tick", player.level().getGameTime());
    }

    /** Server derives the destination and validates the real body before moving anything. */
    static boolean validateAndMove(ServerPlayer player, DoorConnection link, TownDoorNetwork.Cross request) {
        return validApproach(player, link, request) && moveThrough(player, link, request);
    }

    private static boolean validApproach(ServerPlayer player, DoorConnection link, TownDoorNetwork.Cross request) {
        return !(player.connection instanceof DoorMovementQueue queue && queue.stardewcraft$awaitingDoorCorrection())
                && DoorConnection.finite(request.after()) && DoorConnection.finite(request.before())
                && player.position().distanceToSqr(request.after()) <= 1.5 * 1.5
                && player.position().distanceToSqr(request.before()) <= 1.5 * 1.5
                && link.crosses(request.before(), request.after(), player.getBbWidth(), player.getBbHeight(), request.entering());
    }

    private static boolean moveThrough(ServerPlayer player, DoorConnection link, TownDoorNetwork.Cross request) {
        Vec3 destination = link.movementDestination(player.serverLevel(), player, request.after(), request.entering(),
                TownDoorDefinitions.isFarmhouse(request.doorId()));
        if (destination == null) return false;
        AABB target = player.getBoundingBox().move(destination.subtract(player.position()));
        if (!player.serverLevel().hasChunkAt(BlockPos.containing(destination))
                || !player.level().noCollision(player, target)) return false;
        link.movePlayer(player, destination, request.entering());
        player.connection.resetPosition();
        // Reverse the extra watch before vanilla moves the local view. Both watched ends
        // should survive the crossing, including an immediate turn back toward the doorway.
        if (TownDoorDefinitions.usesRemoteView(request.doorId())) {
            var runtime = LEVELS.get(player.serverLevel());
            if (runtime != null) runtime.sync(player.serverLevel());
        }
        player.serverLevel().getChunkSource().move(player);
        return true;
    }

    private static boolean nearThreshold(ServerPlayer player, DoorConnection link, boolean entering) {
        Vec3 center = link.origin(entering);
        Vec3 feet = player.position();
        return Math.abs(link.distance(feet, entering)) <= 2
                && Math.abs(link.lateralOffset(feet, center, entering)) <= link.width() * .5 + .5
                && Math.abs(feet.y - (center.y - link.halfHeight())) <= 2;
    }

    private static void keepPlayersOnInteriorFloor(ServerLevel level, DoorConnection link) {
        // The physical door can already be open even if the crossing packet was never sent.
        for (ServerPlayer player : level.players()) {
            if (canCrossMouth(player) && !player.getAbilities().flying && link.beyondInteriorFloor(level, player))
                returnToFloor(player, link, false);
        }
    }

    private static boolean returnToFloor(ServerPlayer player, DoorConnection link, boolean entering) {
        Vec3 safe = link.safePositionBefore(player.serverLevel(), player, entering);
        if (safe == null && !entering) {
            // A damaged room can have no walkable floor left near its exit.
            safe = link.safePositionBefore(player.serverLevel(), player, true);
            if (safe != null) InteriorPortalInteractionEvents.clearInteriorState(player);
        }
        if (safe == null) return false;
        if (player.connection instanceof DoorMovementQueue queue) queue.stardewcraft$discardDoorMoves();
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.connection.teleport(safe.x, safe.y, safe.z, player.getYRot(), player.getXRot());
        return true;
    }

    public static boolean isEarlyDestination(ServerPlayer player, Vec3 target) {
        TownDoorRuntime runtime = LEVELS.get(player.serverLevel());
        if (runtime == null || !DoorConnection.finite(target) || target.distanceToSqr(player.position()) < 64) return false;
        for (var venue : CinemaAdmission.values()) {
            if (!canCrossMouth(player) || !nearby(player, venue.door, 3)) continue;
            boolean entering = !venue.inside(player);
            if ((entering ? venue.canEnter(player) : venue.inside(player) && venue.returnDoorOpen(player))
                    && Math.abs(venue.door.distance(player.position(), entering)) < .75
                    && target.distanceToSqr(venue.door.movementDestinationBase(player.position(), entering)) < 2.25) return true;
        }
        if (canCrossMouth(player) && nearby(player, AbandonedJojaMart.DOOR, 3)) {
            for (boolean entering : new boolean[]{true, false}) {
                var mouth = AbandonedJojaMart.DOOR;
                if (Math.abs(mouth.distance(player.position(), entering)) < .75
                        && target.distanceToSqr(mouth.movementDestinationBase(player.position(), entering)) < 2.25
                        && (entering ? AbandonedJojaMart.prepareView(player) : AbandonedJojaMart.canReturn(player))) return true;
            }
        }
        for (int id=VolcanoPassages.SOUTH_PORTAL_ID; canCrossMouth(player) && id<=FieldOffice.PORTAL_ID; id++) {
            var mouth=passagePortal(player,id,false);
            if (mouth==null) continue;
            for (boolean entering : new boolean[]{true, false}) {
                if (Math.abs(mouth.distance(player.position(), entering)) < .75
                        && target.distanceToSqr(mouth.movementDestinationBase(player.position(), entering)) < 2.25) return true;
            }
        }
        for (PairState pair : runtime.playerPairs(player)) {
            if (!pair.prepared || !pair.open) continue;
            for (int side = 0; side < 2; side++) {
                boolean entering = side == 0;
                Vec3 expected = pair.connection.movementDestinationBase(player.position(), entering);
                if (canTraverse(player, pair, entering)
                        && Math.abs(pair.connection.distance(player.position(), entering)) < .75
                        && target.distanceToSqr(expected) < 2.25) return true;
            }
        }
        return false;
    }

    private static boolean prepareDoorway(ServerLevel level, Definition definition) {
        if (definition.id() == TownDoorDefinitions.MERMAID_BOAT && !NightMarketMermaidService.prepareDoor(level)) return false;
        if (definition.name().equals("island_farmhouse")
                && !com.stardew.craft.gingerisland.IslandFarmhouse.doorwayReady(level,
                        com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, com.stardew.craft.port.PortJava.getFirst(definition.outsideDoors())))) return false;
        if (definition.name().equals("witch_hut") && !prepareWitchHutDoor(level, definition)) return false;
        removeLegacy(level, definition.outsideLegacy());
        removeLegacy(level, definition.insideLegacy());
        if (!validDoors(level, definition)) return false;
        boolean open = allDoorsOpen(level, definition);
        if (TownDoorDefinitions.isGreenhouse(definition.id())) {
            var outer = definition.outsideDoors().get(0);
            var state = level.getBlockState(outer);
            var hinge = state.getValue(DoorBlock.HINGE);
            normalizeSingleDoor(level, outer, state.getValue(DoorBlock.FACING), hinge, open);
            normalizeSingleDoor(level, definition.insideDoors().get(0), Direction.WEST, hinge, open);
        } else if (TownDoorDefinitions.isCabin(definition.id()) || TownDoorDefinitions.isHutch(definition.id())) {
            var outer = definition.outsideDoors().get(0);
            var leaf = level.getBlockState(outer);
            var facing = leaf.getValue(DoorBlock.FACING);
            var hinge = leaf.getValue(DoorBlock.HINGE);
            normalizeSingleDoor(level, outer, facing, hinge, open);
            var insideHinge = facing == definition.buildingFacing() ? (hinge == DoorHingeSide.LEFT ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT) : hinge;
            normalizeSingleDoor(level, definition.insideDoors().get(0), Direction.NORTH, insideHinge, open);
        } else if (definition.name().equals("main_farmhouse_west")) {
            var outer=com.stardew.craft.port.PortJava.getFirst(definition.outsideDoors());
            var hinge=level.getBlockState(outer).getValue(DoorBlock.HINGE);
            normalizeSingleDoor(level,outer,Direction.WEST,hinge,open);
            normalizeSingleDoor(level,com.stardew.craft.port.PortJava.getFirst(definition.insideDoors()),Direction.WEST,hinge,open);
        } else if (definition.outsideDoors().size() == 1 && definition.insideDoors().size() == 1) {
            BlockPos outsidePos = com.stardew.craft.port.PortJava.getFirst(definition.outsideDoors());
            BlockPos insidePos = com.stardew.craft.port.PortJava.getFirst(definition.insideDoors());
            BlockState outsideState = level.getBlockState(outsidePos);
            Direction outsideFacing = doorFacing(level, definition.outsideDoors());
            Direction insideFacing = doorFacing(level, definition.insideDoors());
            Direction leafSide = openLeafSide(outsideFacing, outsideState.getValue(DoorBlock.HINGE));
            normalizeSingleDoor(level, outsidePos, outsideFacing,
                    outsideState.getValue(DoorBlock.HINGE), open);
            normalizeSingleDoor(level, insidePos, insideFacing,
                    hingeForOpenLeafSide(insideFacing, leafSide), open);
        } else {
            normalizeDoorRow(level, definition.outsideDoors(), open);
            normalizeDoorRow(level, definition.insideDoors(), open);
        }
        return true;
    }

    /** The original hut has a mangrove front door outside, but only a gate in front of the interior jambs. */
    private static boolean prepareWitchHutDoor(ServerLevel level, Definition definition) {
        BlockPos inside = com.stardew.craft.port.PortJava.getFirst(definition.insideDoors());
        BlockPos outside = com.stardew.craft.port.PortJava.getFirst(definition.outsideDoors());
        BlockState entrance = level.getBlockState(outside);
        if (!(entrance.getBlock() instanceof DoorBlock)
                || !level.getBlockState(outside.above()).is(entrance.getBlock())) return false;
        if (!(level.getBlockState(inside).getBlock() instanceof DoorBlock)) {
            // Only convert the authored, oak-framed opening in a fresh map or an old trigger-based save.
            if (!level.getBlockState(inside.north()).is(Blocks.SPRUCE_FENCE_GATE)
                    || !level.getBlockState(inside.east()).is(ModBlocks.OAK_LOG.get())
                    || !level.getBlockState(inside.west()).is(ModBlocks.OAK_LOG.get())) return false;
            for (BlockPos pos : List.of(inside, inside.above())) {
                if (!level.isEmptyBlock(pos) && !isTrigger(level, pos, definition.exitTarget())) return false;
            }
            BlockState leaf = entrance.setValue(DoorBlock.OPEN, false).setValue(DoorBlock.POWERED, false);
            level.setBlock(inside, leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), QUIET_BLOCK_UPDATE);
            level.setBlock(inside.above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), QUIET_BLOCK_UPDATE);
        }
        if (!validDoors(level, definition)) return false;
        if (level.getBlockState(inside.north()).is(Blocks.SPRUCE_FENCE_GATE))
            level.removeBlock(inside.north(), false);
        return true;
    }

    private static void removeLegacy(ServerLevel level, LegacyArea area) {
        for (int dx = 0; dx < area.xSize(); dx++) {
            for (int dz = 0; dz < area.zSize(); dz++) {
                for (int dy = 0; dy < area.height(); dy++) {
                    BlockPos pos = area.base().offset(dx, dy, dz);
                    if (isTrigger(level, pos, area.targetId())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    private static boolean isTrigger(ServerLevel level, BlockPos pos, String target) {
        return level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity trigger && target.equals(trigger.getTargetId());
    }

    private static boolean validDoors(ServerLevel level, Definition definition) {
        return validDoorRow(level, definition.outsideDoors()) && validDoorRow(level, definition.insideDoors());
    }

    private static boolean validDoorRow(ServerLevel level, List<BlockPos> row) {
        var root = com.stardew.craft.port.PortJava.getFirst(row);
        var main = level.getBlockState(root);
        if (main.getBlock() instanceof JojaEntryBlock) {
            if (row.size() != 2) return false;
            for (int cell = 0; cell < 4; cell++) {
                var pos = row.get(cell % 2).above(cell / 2);
                var state = level.getBlockState(pos);
                if (!state.is(main.getBlock()) || state.getValue(JojaEntryBlock.CELL) != cell
                        || state.getValue(JojaEntryBlock.FACING) != main.getValue(JojaEntryBlock.FACING)
                        || !JojaEntryBlock.rootOf(pos, state).equals(root)) return false;
            }
            return true;
        }
        for (var pos : row) {
            var lower = level.getBlockState(pos);
            var upper = level.getBlockState(pos.above());
            if (!(lower.getBlock() instanceof DoorBlock) || !upper.is(lower.getBlock())
                    || lower.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER
                    || upper.getValue(DoorBlock.HALF) != DoubleBlockHalf.UPPER) return false;
        }
        return true;
    }

    private static boolean allDoorsOpen(ServerLevel level, Definition definition) {
        return allDoorHalvesMatch(level, definition, true);
    }

    private static boolean allDoorHalvesMatch(ServerLevel level, Definition definition, boolean open) {
        boolean manualOnly = !TownDoorDefinitions.isFarmhouse(definition.id());
        return doorRowMatches(level, definition.outsideDoors(), open, manualOnly)
                && doorRowMatches(level, definition.insideDoors(), open, manualOnly);
    }

    private static boolean doorRowMatches(ServerLevel level, List<BlockPos> doors, boolean open, boolean manualOnly) {
        for (BlockPos pos : doors) {
            BlockState lower = level.getBlockState(pos);
            BlockState upper = level.getBlockState(pos.above());
            if (!(lower.getBlock() instanceof DoorBlock || lower.getBlock() instanceof JojaEntryBlock)
                    || !upper.is(lower.getBlock()) || lower.getValue(DoorBlock.OPEN) != open
                    || upper.getValue(DoorBlock.OPEN) != open
                    || manualOnly && (lower.getValue(DoorBlock.POWERED) || upper.getValue(DoorBlock.POWERED))) return false;
        }
        return true;
    }

    private static void normalizeDoorRow(ServerLevel level, List<BlockPos> doors, boolean open) {
        Direction facing = doorFacing(level, doors);
        for (int index = 0; index < doors.size(); index++) {
            BlockPos lowerPos = doors.get(index);
            DoorHingeSide hinge = doors.size() == 1
                    ? level.getBlockState(lowerPos).getValue(DoorBlock.HINGE)
                    : doubleDoorHinge(facing, index, doors.size());
            normalizeSingleDoor(level, lowerPos, facing, hinge, open);
        }
    }

    private static Direction doorFacing(ServerLevel level, List<BlockPos> doors) {
        return doors.stream()
                .map(level::getBlockState)
                .filter(state -> state.getBlock() instanceof DoorBlock)
                .map(state -> state.getValue(DoorBlock.FACING))
                .filter(direction -> direction.getAxis() == Direction.Axis.Z)
                .findFirst()
                .orElse(Direction.SOUTH);
    }

    private static void normalizeSingleDoor(ServerLevel level, BlockPos lowerPos,
                                            Direction facing, DoorHingeSide hinge, boolean open) {
        normalizeDoorHalf(level, lowerPos, DoubleBlockHalf.LOWER, facing, hinge, open);
        normalizeDoorHalf(level, lowerPos.above(), DoubleBlockHalf.UPPER, facing, hinge, open);
    }

    private static Direction openLeafSide(Direction facing, DoorHingeSide hinge) {
        if (facing == Direction.NORTH) {
            return hinge == DoorHingeSide.RIGHT ? Direction.EAST : Direction.WEST;
        }
        return hinge == DoorHingeSide.RIGHT ? Direction.WEST : Direction.EAST;
    }

    private static DoorHingeSide hingeForOpenLeafSide(Direction facing, Direction leafSide) {
        boolean rightHinge = facing == Direction.NORTH
                ? leafSide == Direction.EAST
                : leafSide == Direction.WEST;
        return rightHinge ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
    }

    private static DoorHingeSide doubleDoorHinge(Direction facing, int index, int count) {
        boolean leftLeaf = index < count / 2;
        // Match the authored double-door convention so the two leaves open toward opposite jambs.
        return leftLeaf == (facing == Direction.NORTH) ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
    }

    private static void normalizeDoorHalf(ServerLevel level, BlockPos pos, DoubleBlockHalf half,
                                          Direction facing, DoorHingeSide hinge, boolean open) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock)) return;
        BlockState normalized = state.setValue(DoorBlock.HALF, half)
                .setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HINGE, hinge)
                .setValue(DoorBlock.OPEN, open);
        if (normalized != state) level.setBlock(pos, normalized, QUIET_BLOCK_UPDATE);
    }

    private void setOpen(ServerLevel level, PairState pair, boolean requested) {
        pair.pendingClose = !requested && (occupied(level, pair.connection, true)
                || occupied(level, pair.connection, false));
        boolean next = requested || pair.pendingClose;
        boolean synchronizedBefore = allDoorHalvesMatch(level, pair.definition, next);
        boolean changed = next != pair.open || !synchronizedBefore;
        var outside = com.stardew.craft.port.PortJava.getFirst(pair.definition.outsideDoors());
        var outer = level.getBlockState(outside);
        if (outer.getBlock() instanceof JojaEntryBlock entry && outer.getValue(JojaEntryBlock.OPEN) != next
                && !entry.setOpen(level, outside, next, null)) {
            pair.pendingClose = !requested;
            return;
        }
        if (changed) pair.revision++;
        pair.open = next;
        boolean manualOnly = !TownDoorDefinitions.isFarmhouse(pair.definition.id());
        setDoorRowOpen(level, pair.definition.outsideDoors(), next, changed, manualOnly);
        setDoorRowOpen(level, pair.definition.insideDoors(), next, changed, manualOnly);
        if (pair.prepared) {
            if (validDoors(level, pair.definition)) pair.connection = connection(level, pair.definition);
            else pair.prepared = false;
        }
    }

    private static void setDoorRowOpen(ServerLevel level, List<BlockPos> doors, boolean open, boolean forceResend, boolean manualOnly) {
        BlockPos soundPos = doors.stream()
                .filter(pos -> level.getBlockState(pos).getBlock() instanceof DoorBlock)
                .filter(pos -> level.getBlockState(pos).getValue(DoorBlock.OPEN) != open)
                .findFirst().orElse(null);
        if (soundPos != null) {
            BlockState state = level.getBlockState(soundPos);
            // The client-side interaction is cancelled, so the opener did not already hear a
            // local vanilla sound. A null source makes the server send this transition to everyone.
            ((DoorBlock) state.getBlock()).setOpen(null, level, state, soundPos, open);
        }
        for (BlockPos lowerPos : doors) {
            setDoorHalfOpen(level, lowerPos, open, forceResend, manualOnly);
            setDoorHalfOpen(level, lowerPos.above(), open, forceResend, manualOnly);
        }
    }

    private static void setDoorHalfOpen(ServerLevel level, BlockPos pos, boolean open, boolean forceResend, boolean manualOnly) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock || state.getBlock() instanceof JojaEntryBlock)) return;
        BlockState updated = state.setValue(DoorBlock.OPEN, open);
        if (manualOnly) updated = updated.setValue(DoorBlock.POWERED, false);
        if (updated != state) {
            level.setBlock(pos, updated, DOOR_BLOCK_UPDATE);
        } else if (forceResend) {
            // A missed ClientboundBlockUpdatePacket is otherwise never repaired: setBlock would
            // see no server-side change and send nothing. Re-broadcast the authoritative state
            // when a transition/repair touches this half.
            level.sendBlockUpdated(pos, state, state, DOOR_BLOCK_UPDATE);
        }
    }

    private static boolean occupied(ServerLevel level, DoorConnection connection, boolean entering) {
        var plane = connection.origin(entering);
        double dx = connection.xNormal(entering) ? .65 : connection.width() * .5;
        double dz = connection.xNormal(entering) ? connection.width() * .5 : .65;
        return !level.getEntitiesOfClass(LivingEntity.class,
                new AABB(plane.x - dx, plane.y - 1, plane.z - dz,
                        plane.x + dx, plane.y + 1, plane.z + dz)).isEmpty();
    }

    static DoorConnection connection(Level level, Definition definition) {
        if (TownDoorDefinitions.usesRemoteView(definition.id())) {
            var base = definition.authoredConnection();
            var outside = base.eastWest() ? westOpening(level, definition.outsideDoors().get(0)) : opening(level, definition.outsideDoors());
            var inside = TownDoorDefinitions.isGreenhouse(definition.id()) ? westOpening(level, definition.insideDoors().get(0)) : opening(level, definition.insideDoors());
            return new DoorConnection(outside.center(),inside.center(),Math.min(outside.width(),inside.width()),
                    base.outsideSign(),base.insideSign(),2,base.eastWest(),base.turns());
        }
        if (definition.name().equals("main_farmhouse_west")) {
            var outside=westOpening(level,com.stardew.craft.port.PortJava.getFirst(definition.outsideDoors()));
            var inside=westOpening(level,com.stardew.craft.port.PortJava.getFirst(definition.insideDoors()));
            return new DoorConnection(outside.center(),inside.center(),Math.min(outside.width(),inside.width()),1,-1,2,true);
        }
        Opening outside = opening(level, definition.outsideDoors());
        Opening inside = opening(level, definition.insideDoors());
        double width = Math.min(outside.width(), inside.width());
        return new DoorConnection(outside.center(), inside.center(), width, -1, 1);
    }

    private static Opening westOpening(Level level, BlockPos pos) {
        var shape=level.getBlockState(pos).setValue(DoorBlock.OPEN,true).getCollisionShape(level,pos).bounds();
        double lo=shape.maxZ<=.5 ? shape.maxZ : 0;
        double hi=shape.minZ>=.5 ? shape.minZ : 1;
        return new Opening(new Vec3(pos.getX()+.5,pos.getY()+1,pos.getZ()+(lo+hi)*.5),hi-lo);
    }

    private static Opening opening(Level level, List<BlockPos> doors) {
        BlockPos first = doors.get(0);
        BlockPos last = com.stardew.craft.port.PortJava.getLast(doors);
        if (level.getBlockState(first).getBlock() instanceof JojaEntryBlock) {
            // The open panels occupy six pixels at each jamb; center the portal in the clear span.
            return new Opening(new Vec3(first.getX() + 1, first.getY() + 1, first.getZ() + .5), 20.0 / 16.0);
        }
        if (doors.size() > 1) {
            double centerX = (first.getX() + last.getX() + 1) * .5;
            return new Opening(new Vec3(centerX, first.getY() + 1, first.getZ() + .5), doors.size() - 6.0 / 16.0);
        }
        BlockState state = level.getBlockState(first);
        var leaf = state.setValue(DoorBlock.OPEN, true).getCollisionShape(level, first).bounds();
        double left = leaf.maxX <= .5 ? leaf.maxX : 0;
        double right = leaf.minX >= .5 ? leaf.minX : 1;
        return new Opening(new Vec3(first.getX() + (left + right) * .5,
                first.getY() + 1, first.getZ() + .5), right - left);
    }

    private static Definition findDoor(BlockPos pos) {
        if (TownDoorDefinitions.PAM_HOUSE.containsDoor(pos)) return TownDoorDefinitions.PAM_HOUSE;
        return TownDoorDefinitions.ALL.stream().filter(pair -> pair.containsDoor(pos)).findFirst().orElse(null);
    }

    private PairState nearbyDoor(BlockPos pos) {
        PairState nearest = null;
        int nearestDistance = 5;
        for (PairState pair : pairs.values()) {
            for (BlockPos door : pair.definition.outsideDoors()) {
                int distance = nearbyDoorDistanceSqr(door, pos);
                if (distance < nearestDistance) {
                    nearest = pair;
                    nearestDistance = distance;
                }
            }
            for (BlockPos door : pair.definition.insideDoors()) {
                int distance = nearbyDoorDistanceSqr(door, pos);
                if (distance < nearestDistance) {
                    nearest = pair;
                    nearestDistance = distance;
                }
            }
        }
        return nearest;
    }

    private static int nearbyDoorDistanceSqr(BlockPos door, BlockPos pos) {
        return Math.abs(door.getY() - pos.getY()) <= 1
                ? horizontalDistanceSqr(door, pos) : Integer.MAX_VALUE;
    }

    private static int horizontalDistanceSqr(BlockPos first, BlockPos second) {
        int dx = first.getX() - second.getX();
        int dz = first.getZ() - second.getZ();
        return dx * dx + dz * dz;
    }

    private static List<BlockPos> concat(List<BlockPos> first, List<BlockPos> second) {
        List<BlockPos> result = new ArrayList<>(first.size() + second.size());
        result.addAll(first);
        result.addAll(second);
        return result;
    }

    private static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    private record Opening(Vec3 center, double width) {}

    private static final class PairState {
        private final Definition definition;
        private DoorConnection connection;
        private boolean prepared;
        private boolean open;
        private boolean pendingClose;
        private long powerHoldUntil = Long.MIN_VALUE;
        private long npcHoldOpenUntil = Long.MIN_VALUE;
        private int revision = 1;

        private PairState(Definition definition) {
            this.definition = definition;
            this.connection = definition.authoredConnection();
        }
    }
}
