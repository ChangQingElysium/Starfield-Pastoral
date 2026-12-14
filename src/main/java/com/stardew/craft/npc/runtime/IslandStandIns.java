package com.stardew.craft.npc.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.gingerisland.HutFirstParrot;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import com.stardew.craft.gingerisland.LeoIslandHeartEvents;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.gingerisland.ResortVisitors;
import com.stardew.craft.gingerisland.WillyDockLanding;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Villagers on the island copies of farms that do not own the valley's island.
 *
 * <p>Each villager has one real actor, which follows the valley's island. Every other farm's island copy gets a
 * stand-in body per villager while someone is there: it shares the villager's id, so friendship, gifts, talk limits
 * and dialogue stay the villager's own, but it follows that farm's own day (resort roster, Leo's home and absences)
 * at the copy's offset. Stand-ins are never saved; they are rebuilt from the schedule when a farm's copy is visited.
 */
@EventBusSubscriber(modid = "stardewcraft")
public final class IslandStandIns {
    public static final String TAG = "stardewcraft_island_stand_in";
    private static final double ARRIVED_SQR = .36;
    private static final double TELEPORT_SQR = 64 * 64;
    private static final int STUCK_TICKS = 100;

    private record Key(BlockPos site, String npcId) {}

    private static final class Actor {
        UUID entity;
        UUID farm;
        NpcRuntimeState state;
        String signature = "";
        NpcScheduleRuntimeService.TargetPoint target;
        Vec3 navTarget;
        Vec3 lastPos = Vec3.ZERO;
        int still;
        boolean leaving;
    }

    private static final Map<Key, Actor> ACTORS = ServerScopedState.track("IslandStandIns.ACTORS", new HashMap<>());
    private static final Map<UUID, Key> BODIES = ServerScopedState.track("IslandStandIns.BODIES", new HashMap<>());
    /** Visitors already gone home today, so a returning player does not see them again. */
    private static final Map<Key, Integer> DEPARTED = ServerScopedState.track("IslandStandIns.DEPARTED", new HashMap<>());
    /** The stand-in each player last addressed, for dialogue that reads the villager's current stop. */
    private static final Map<UUID, UUID> SPEAKERS = ServerScopedState.track("IslandStandIns.SPEAKERS", new HashMap<>());

    private IslandStandIns() {}

    public static boolean owns(StardewNpcEntity npc) {
        return BODIES.containsKey(npc.getUUID());
    }

    /** The detached schedule stop a stand-in is following, or null. */
    public static NpcRuntimeState state(StardewNpcEntity npc) {
        var actor = actor(npc);
        return actor == null || actor.leaving ? null : actor.state;
    }

    /** The stand-in's current stop on its own island copy. */
    public static NpcScheduleRuntimeService.TargetPoint target(StardewNpcEntity npc) {
        var actor = actor(npc);
        return actor == null || actor.leaving ? null : actor.target;
    }

    /** The farm whose island copy this stand-in is on. */
    public static FarmInstance farm(StardewNpcEntity npc) {
        var actor = actor(npc);
        return actor == null || npc.getServer() == null ? null
                : FarmInstanceRegistry.get(npc.getServer()).getFarmByInstanceId(actor.farm);
    }

    public static void noteSpeaker(Player player, StardewNpcEntity npc) {
        if (npc.isIslandStandIn()) SPEAKERS.put(player.getUUID(), npc.getUUID());
        else SPEAKERS.remove(player.getUUID());
    }

    /** The schedule state dialogue should read for {@code npcId}: the stand-in's when the player is talking to one. */
    static NpcRuntimeState runtimeState(ServerPlayer player, String npcId) {
        var body = SPEAKERS.get(player.getUUID());
        if (body != null && player.serverLevel().getEntity(body) instanceof StardewNpcEntity npc && npc.isAlive()
                && npc.getNpcId().equals(npcId)) return state(npc);
        return NpcRuntimeDataManager.get(player.serverLevel()).states().get(npcId);
    }

    /** The stand-in of {@code npcId} on the island copy containing {@code pos}, if one is there. */
    public static StardewNpcEntity at(ServerLevel level, BlockPos pos, String npcId) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return null;
        var actor = ACTORS.get(new Key(IslandInstanceSlots.translation(level, pos), npcId));
        return actor != null && level.getEntity(actor.entity) instanceof StardewNpcEntity npc && npc.isAlive() ? npc : null;
    }

    private static Actor actor(StardewNpcEntity npc) {
        var key = BODIES.get(npc.getUUID());
        return key == null ? null : ACTORS.get(key);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != IslandInstanceSlots.DIMENSION) return;
        if (level.getGameTime() % 20 == 0) plan(level);
        if (level.getGameTime() % 5 == 0) for (var entry : java.util.List.copyOf(ACTORS.entrySet())) steer(level, entry.getKey(), entry.getValue());
    }

    private static int clock() {
        int minutes = StardewTimeManager.get().getCurrentTime();
        return minutes / 60 * 100 + minutes % 60;
    }

    private static void plan(ServerLevel level) {
        var server = level.getServer();
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley == null) return;
        var slots = IslandInstanceSlots.get(server);
        Map<BlockPos, UUID> sites = new HashMap<>();
        var paused = new HashSet<BlockPos>();
        for (var player : level.players()) {
            var site = IslandInstanceSlots.translation(level, player.blockPosition());
            slots.owner(player.blockPosition()).ifPresent(farm -> sites.put(site, farm));
            // Scenes stage their own actors on the copy.
            if (com.stardew.craft.cutscene.server.ServerCutsceneTracker.isActive(player.getUUID())) paused.add(site);
        }
        int clock = clock();
        int day = StardewTimeManager.get().getAbsoluteDay();
        DEPARTED.values().removeIf(left -> left != day);
        var wanted = new HashSet<Key>();
        var registry = FarmInstanceRegistry.get(server);
        for (var entry : sites.entrySet()) {
            var site = entry.getKey();
            if (paused.contains(site)) continue;
            var farmId = entry.getValue();
            var host = registry.getFarmByInstanceId(farmId);
            if (host == null) continue;
            var cast = new LinkedHashSet<>(ResortVisitors.roster(valley, host));
            boolean movedIn = LeoMainlandArrival.hasMovedIn(valley, farmId);
            if (HutFirstParrot.leoLivesOnIsland(valley, farmId) && !LeoIslandHeartEvents.awayToday(valley, farmId)
                    && (movedIn || !LeoMainlandArrival.hasDeparted(valley, farmId))) cast.add("leo");
            else cast.remove("leo");
            for (var npcId : cast) {
                var key = new Key(site, npcId);
                if (DEPARTED.containsKey(key)) continue;
                var actor = ACTORS.get(key);
                var body = actor == null ? null : level.getEntity(actor.entity) instanceof StardewNpcEntity npc && npc.isAlive() ? npc : null;
                boolean dressed = body == null && startsDressed(valley, npcId, clock, host);
                var state = NpcScheduleRuntimeService.islandStandInState(valley, npcId, clock, body, host, movedIn, dressed);
                if (state == null && body == null) continue;
                if (actor == null) {
                    actor = new Actor();
                    ACTORS.put(key, actor);
                }
                actor.farm = farmId;
                actor.leaving = state == null;
                if (state != null) {
                    String signature = state.activeScheduleKey() + "|" + state.locationName() + "|" + state.tileX() + "," + state.tileY()
                            + "|" + state.namedPointId();
                    if (!signature.equals(actor.signature) || actor.target == null) {
                        var authored = NpcScheduleRuntimeService.resolveWorldTarget(valley, state, null);
                        actor.target = authored == null ? null : new NpcScheduleRuntimeService.TargetPoint(
                                authored.position().add(Vec3.atLowerCornerOf(site)), authored.useGroundHeight(), authored.indoorTarget());
                        actor.signature = signature;
                    }
                    actor.state = state;
                }
                if (actor.target == null && !actor.leaving) continue;
                wanted.add(key);
                if (body == null) spawn(level, key, actor, state, clock, dressed);
            }
        }
        for (var entry : java.util.List.copyOf(ACTORS.entrySet())) {
            if (wanted.contains(entry.getKey())) continue;
            ACTORS.remove(entry.getKey());
            remove(level, entry.getValue());
        }
    }

    private static Vec3 dock(BlockPos site) {
        return Vec3.atBottomCenterOf(WillyDockLanding.FEET.offset(site));
    }

    private static boolean startsDressed(ServerLevel valley, String npcId, int clock, FarmInstance host) {
        var guest = ResortGuest.of(npcId);
        return guest != null && clock >= 1200 && clock < 1730
                && !guest.changingPoint(valley, ResortVisitors.roster(valley, host), npcId, host).isEmpty();
    }

    private static void spawn(ServerLevel level, Key key, Actor actor, NpcRuntimeState state, int clock, boolean dressed) {
        if (actor.leaving) return;
        var npc = new StardewNpcEntity(ModEntities.STARDEW_NPC.get(), level);
        npc.setNpcId(key.npcId());
        npc.addTag(TAG);
        // A visitor seen within the hour of the boat arriving walks up from the dock.
        int arrived = state.scheduleCheckpoint() / 100 * 60 + state.scheduleCheckpoint() % 100;
        int now = clock / 100 * 60 + clock % 100;
        boolean fromDock = !"leo".equals(key.npcId()) && state.scheduleNodeIndex() == 0 && now - arrived < 60;
        var start = fromDock ? dock(key.site()) : actor.target.position();
        // Bodies exist only where the copy is being watched; an unloaded stop is filled in once it loads.
        if (!level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(start))) return;
        npc.moveTo(start.x, start.y, start.z, facingYaw(state.facing()), 0);
        npc.setBeachAttire(dressed);
        BODIES.put(npc.getUUID(), key);
        actor.entity = npc.getUUID();
        actor.lastPos = start;
        actor.still = 0;
        actor.navTarget = null;
        if (!level.addFreshEntity(npc)) {
            BODIES.remove(npc.getUUID());
            actor.entity = null;
        }
    }

    private static void remove(ServerLevel level, Actor actor) {
        if (actor.entity == null) return;
        BODIES.remove(actor.entity);
        if (level.getEntity(actor.entity) instanceof StardewNpcEntity npc) npc.discard();
    }

    private static float facingYaw(int facing) {
        return switch (facing) { case 0 -> 180; case 1 -> 270; case 3 -> 90; default -> 0; };
    }

    private static void steer(ServerLevel level, Key key, Actor actor) {
        if (actor.entity == null || !(level.getEntity(actor.entity) instanceof StardewNpcEntity npc) || !npc.isAlive()) {
            // Unloaded or removed: the next plan spawns a fresh body at the current stop.
            if (actor.entity != null) BODIES.remove(actor.entity);
            ACTORS.remove(key);
            return;
        }
        var target = actor.leaving ? dock(key.site()) : actor.target == null ? null : actor.target.position();
        if (target == null) return;
        if (npc.isNativeActivityMovementLocked() || npc.isFacingOverrideActive() || npc.isAttentionActive()
                || NpcInteractionService.isDialogueMovementLocked(npc.getNpcId())) {
            npc.getNavigation().stop();
            actor.still = 0;
            return;
        }
        double distance = npc.position().distanceToSqr(target);
        if (distance < ARRIVED_SQR) {
            npc.getNavigation().stop();
            npc.setWalking(false);
            actor.navTarget = null;
            actor.still = 0;
            if (actor.leaving) {
                DEPARTED.put(key, StardewTimeManager.get().getAbsoluteDay());
                ACTORS.remove(key);
                remove(level, actor);
            } else if (actor.state != null && NpcActivityCatalogLookup.none(npc.getNpcId(), actor.state.routeBehaviorToken())) {
                float yaw = facingYaw(actor.state.facing());
                npc.setYRot(yaw); npc.setYBodyRot(yaw); npc.setYHeadRot(yaw);
            }
            return;
        }
        boolean moved = npc.position().distanceToSqr(actor.lastPos) > .0025;
        actor.lastPos = npc.position();
        actor.still = moved ? 0 : actor.still + 5;
        if (distance > TELEPORT_SQR || actor.still >= STUCK_TICKS) {
            // Too far to walk on screen, or the copy has no walkable way: go the way the source warps.
            npc.getNavigation().stop();
            npc.teleportTo(target.x, target.y, target.z);
            actor.navTarget = null;
            actor.still = 0;
            return;
        }
        if (!target.equals(actor.navTarget) || npc.getNavigation().isDone()) {
            actor.navTarget = target;
            if (!npc.getNavigation().moveTo(target.x, target.y, target.z, 1.0)) actor.still = STUCK_TICKS;
        }
        npc.setWalking(true);
    }

    /** Whether a stop has no scheduled pose, so the stand-in simply faces the authored direction. */
    private static final class NpcActivityCatalogLookup {
        static boolean none(String npcId, String behavior) {
            return behavior == null || behavior.isBlank()
                    || com.stardew.craft.npc.data.NpcActivityCatalog.find(npcId, behavior) == null;
        }
    }
}
