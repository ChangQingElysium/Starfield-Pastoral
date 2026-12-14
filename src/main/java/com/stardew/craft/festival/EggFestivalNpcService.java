package com.stardew.craft.festival;

import static com.stardew.craft.npc.NpcIds.canonical;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.npc.runtime.NpcCentralMovementService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.actorMap;

public final class EggFestivalNpcService {
    private static final String OVERLAY_ID = "Town-EggFestival";
    private static final String MOVEMENT_OWNER = "egg_festival";
    private static final String ACTOR_TAG = "stardewcraft_egg_festival_actor";
    private static final int STATIC_VERIFY_TICKS = 100;
    private static final int SPAWN_RETRY_TICKS = 100;
    // spring13 mainEvent and mainEvent_y2 turns, fitted to the town overlay walkways.
    private static final List<Vec3> LEO_HUNT_FIRST = List.of(
            huntPoint(10, 7), huntPoint(10, 6), huntPoint(13, 6), huntPoint(13, 2),
            huntPoint(15, 2), huntPoint(15, 1), huntPoint(18, 1), huntPoint(18, 0),
            huntPoint(-1, 0), huntPoint(-1, -5), huntPoint(7, -5), huntPoint(7, -6));
    private static final List<Vec3> LEO_HUNT_SECOND = List.of(
            huntPoint(-1, 10), huntPoint(-1, 11), huntPoint(-2, 11), huntPoint(-3, 12),
            huntPoint(-3, 14), huntPoint(-6, 14), huntPoint(-6, 18), huntPoint(15, 18),
            huntPoint(15, 17), huntPoint(37, 17), huntPoint(37, 2), huntPoint(32, 2));
    private static final List<Vec3> SAM_HUNT_FIRST = List.of(
            huntPoint(13, 6), huntPoint(13, 2), huntPoint(15, 2), huntPoint(15, -2),
            huntPoint(22, -2), huntPoint(22, -6), huntPoint(35, -6), huntPoint(35, 6),
            huntPoint(35, -6), huntPoint(35, 6));
    private static final List<Vec3> SAM_HUNT_SECOND = List.of(
            // Cross the square in short straight reaches so road preference cannot pull Sam onto the ring road.
            huntPoint(4, 12), huntPoint(7, 12), huntPoint(10, 12), huntPoint(13, 12), huntPoint(16, 12),
            huntPoint(16, 18), huntPoint(3, 18), huntPoint(3, 13), huntPoint(0, 13), huntPoint(-3, 13),
            huntPoint(-6, 13), huntPoint(-6, 4), huntPoint(0, 4),
            huntPoint(0, 12), huntPoint(-4, 12));
    private static boolean includeKent;
    private static FestivalNpcActorRuntime createRuntime(boolean includeLeo, boolean evenYear) {
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            "Egg Festival",
            MOVEMENT_OWNER,
            ACTOR_TAG,
            "egg_festival_",
            null,
            STATIC_VERIFY_TICKS,
            SPAWN_RETRY_TICKS,
            FestivalNpcActorRuntime.DEFAULT_ROTATE_TICKS,
            false,
            createActors(includeLeo, evenYear)
        ), new FestivalNpcActorRuntime.Hooks() {
            @Override
            public boolean beforeTickActor(ServerLevel level,
                                           FestivalNpcActorRuntime.ActorDefinition definition,
                                           FestivalNpcActorRuntime.ActorRuntime actorRuntime,
                                           long now) {
                if ((huntStageActive || mainEventStageActive) && mainEventPoint(definition.npcId()) == null) {
                    despawnForHuntStage(level, definition.npcId());
                    return true;
                }
                return false;
            }

            @Override
            public boolean beforeMovement(ServerLevel level,
                                          FestivalNpcActorRuntime.ActorDefinition definition,
                                          StardewNpcEntity npc,
                                          FestivalNpcActorRuntime.ActorRuntime actorRuntime,
                                          long now) {
                if (huntStageActive) {
                    tickHuntStageActor(level, npc, definition, actorRuntime, now);
                    return true;
                }
                if (mainEventStageActive) {
                    tickMainEventStageActor(level, npc, definition, actorRuntime, now);
                    return true;
                }
                if (!definition.hasRoute() && definition.rotatingFacings().length == 0
                        && !npc.isFacingOverrideActive()
                        && !NpcInteractionService.isDialogueMovementLocked(definition.npcId())) {
                    keepAtInitialPoint(level, npc, definition, actorRuntime, now);
                    return true;
                }
                return false;
            }
        });
    }

    private static boolean evenYear;
    private static FestivalNpcActorRuntime actors = createRuntime(false, false);

    private static void selectRoster(ServerLevel level) {
        boolean includeLeo = level != null && LeoMainlandArrival.hasMovedIn(level);
        boolean nextEvenYear = StardewTimeManager.get().getCurrentYear() % 2 == 0;
        boolean nextKent = StardewTimeManager.get().getCurrentYear() > 1;
        if (includeLeo != leoAttends() || nextEvenYear != evenYear || includeKent != nextKent) {
            includeKent = nextKent;
            actors.restore(level);
            evenYear = nextEvenYear;
            actors = createRuntime(includeLeo, evenYear);
        }
    }

    static boolean leoAttends() {
        return actors.actorIds().contains("leo");
    }

    private static Vec3 huntPoint(int x, int z) {
        return new Vec3(x + .5, 64, z + .5);
    }

    private static boolean huntStageActive;
    private static boolean mainEventStageActive;

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("EggFestivalNpcService.actorRuntime", () -> {
            actors.clearRuntime();
        });
    }

    private EggFestivalNpcService() {
    }

    public static void tick(ServerLevel level, boolean activeRequested) {
        if (level == null) {
            return;
        }
        boolean debugActive = actors.isDebugRequested() && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        if ((activeRequested || debugActive) && !actors.isActorsActive()) {
            selectRoster(level);
        }
        actors.tick(level, activeRequested || debugActive,!mainEventStageActive && !huntStageActive);
    }

    public static void requestDebugStart(ServerLevel level) {
        huntStageActive = false;
        mainEventStageActive = false;
        selectRoster(level);
        actors.requestDebugStart(level);
        if (level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)) {
            tick(level, true);
        }
    }

    public static void restore(ServerLevel level) {
        huntStageActive = false;
        mainEventStageActive = false;
        actors.restore(level);
    }

    public static boolean controlsNpc(String npcId) {
        return actors.controlsNpc(npcId);
    }

    public static void setHuntStageActive(boolean active) {
        huntStageActive = active;
    }

    public static void startMainEventStage(ServerLevel level) {
        mainEventStageActive = true;
        huntStageActive = false;
        prepareMainEventActors(level);
    }

    public static void startAwardStage(ServerLevel level) {
        mainEventStageActive = true;
        huntStageActive = false;
        prepareMainEventActors(level);
    }

    public static void startHuntStage(ServerLevel level) {
        if (!mainEventStageActive) startMainEventStage(level);
        huntStageActive = true;
        // The actors already assembled during the intro blackout. Start their routes in place.
        for (var id : actors.actorIds()) {
            actors.runtime(id).setWaitUntilTick(0);
            NpcCentralMovementService.resetAuthoredMovementPlan(id, MOVEMENT_OWNER);
        }
    }

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return null;
        }
        if (!actors.isActorsActive() && !EggFestivalService.isParticipant(player)) {
            return null;
        }
        String canonicalId = canonical(npcId);
        if (!actors.actorIds().contains(canonicalId)) {
            return null;
        }
        return FestivalDialogueService.resolveDialogueKey(EggFestivalService.FESTIVAL_ID, canonicalId);
    }

    public static String debugStatus() {
        return "Egg Festival NPC actors: " + (actors.isActorsActive() ? "ACTIVE" : "INACTIVE")
            + ", debugRequested=" + actors.isDebugRequested()
            + ", tracked=" + actors.runtimes().size() + "/" + actors.actorIds().size();
    }

    public static String debugStatus(ServerLevel level) {
        StringBuilder message = new StringBuilder(debugStatus());
        if (level == null) {
            return message.toString();
        }
        for (FestivalNpcActorRuntime.ActorDefinition definition : actors.actors().values()) {
            FestivalNpcActorRuntime.ActorRuntime runtime = actors.existingRuntime(definition.npcId());
            StardewNpcEntity npc = NpcSpawnManager.getTrackedNpc(level, definition.npcId());
            NpcCentralMovementService.AuthoredDebugSnapshot movement = NpcCentralMovementService.getAuthoredDebugSnapshot(definition.npcId(), MOVEMENT_OWNER);
            message.append('\n').append(definition.npcId())
                .append(" pos=").append(npc == null ? "<missing>" : fmt(npc.position()))
                .append(" route=").append(definition.routeTargets().size())
                .append(" bound=").append(runtime == null ? -1 : runtime.boundEntityId())
                .append(" wait=").append(runtime == null ? 0 : Math.max(0L, runtime.waitUntilTick() - level.getGameTime()));
            if (movement != null) {
                message.append(" stage=").append(movement.stage)
                    .append(" step=").append(movement.pathIndex).append('/').append(movement.pathSize)
                    .append(" point=").append(movement.pointId)
                    .append(" target=").append(fmt(movement.target))
                    .append(" hasPath=").append(movement.hasPath)
                    .append(" navDone=").append(movement.navDone)
                    .append(" navTarget=").append(movement.navTarget)
                    .append(" reason=").append(movement.repathReason)
                    .append(" failures=").append(movement.navFailures);
            }
        }
        return message.toString();
    }

    private static String fmt(Vec3 position) {
        if (position == null) {
            return "<none>";
        }
        return String.format(Locale.ROOT, "(%.1f,%.1f,%.1f)", position.x, position.y, position.z);
    }

    private static void tickMainEventStageActor(ServerLevel level,
                                                StardewNpcEntity npc,
                                                FestivalNpcActorRuntime.ActorDefinition definition,
                                                FestivalNpcActorRuntime.ActorRuntime runtime,
                                                long now) {
        FestivalNpcActorRuntime.Waypoint point = mainEventPoint(definition.npcId());
        if (point == null) {
            keepAtInitialPoint(level, npc, definition, runtime, now);
            return;
        }
        keepAtPoint(level, npc, point, runtime, now);
    }

    private static void tickHuntStageActor(ServerLevel level,
                                           StardewNpcEntity npc,
                                           FestivalNpcActorRuntime.ActorDefinition definition,
                                           FestivalNpcActorRuntime.ActorRuntime runtime,
                                           long now) {
        if (!EggFestivalService.isInsideFestivalBounds(npc.position())) {
            placeAt(level, npc, mainEventPoint(definition.npcId()));
            NpcCentralMovementService.resetAuthoredMovementPlan(definition.npcId(), MOVEMENT_OWNER);
        }

        if ("sam".equals(definition.npcId())) {
            NpcCentralMovementService.tickAuthoredWalkRoute(level, npc, MOVEMENT_OWNER, "sam_egg_hunt",
                evenYear ? SAM_HUNT_SECOND : SAM_HUNT_FIRST, false);
            return;
        }
        if ("leo".equals(definition.npcId())) {
            List<Vec3> route = StardewTimeManager.get().getCurrentYear() % 2 == 0
                ? LEO_HUNT_SECOND : LEO_HUNT_FIRST;
            NpcCentralMovementService.tickAuthoredWalkRoute(level, npc, MOVEMENT_OWNER, "leo_egg_hunt", route, false);
            return;
        }

        var routes = evenYear ? EggFestivalLayout.EVEN_MAIN_ROUTES : EggFestivalLayout.ODD_MAIN_ROUTES;
        var steps = routes.get(definition.npcId());
        if (steps == null) {
            keepAtPoint(level, npc, mainEventPoint(definition.npcId()), runtime, now);
            return;
        }
        if (now < runtime.waitUntilTick()) {
            NpcCentralMovementService.stopAuthoredMovement(npc);
            return;
        }
        var destinations = (evenYear ? EVEN_HUNT_PATHS : ODD_HUNT_PATHS).get(definition.npcId());
        boolean loop = "gus".equals(definition.npcId()) || "haley".equals(definition.npcId());
        int index = NpcCentralMovementService.tickAuthoredWalkRoute(level, npc, MOVEMENT_OWNER,
            "egg_hunt_" + definition.npcId(), destinations, loop);
        if (index >= 0 && index < steps.size()) {
            var step = steps.get(index);
            applyYaw(npc, step.yaw());
            runtime.setWaitUntilTick(now + step.pauseTicks());
        }
    }

    private static final Map<String, List<Vec3>> ODD_HUNT_PATHS = destinations(EggFestivalLayout.ODD_MAIN_ROUTES);
    private static final Map<String, List<Vec3>> EVEN_HUNT_PATHS = destinations(EggFestivalLayout.EVEN_MAIN_ROUTES);

    private static Map<String, List<Vec3>> destinations(Map<String, List<FestivalNpcActorRuntime.Waypoint>> routes) {
        var paths = new LinkedHashMap<String, List<Vec3>>();
        routes.forEach((id, steps) -> paths.put(id, steps.stream().map(FestivalNpcActorRuntime.Waypoint::position).toList()));
        return paths;
    }

    private static void keepAtInitialPoint(ServerLevel level,
                                           StardewNpcEntity npc,
                                           FestivalNpcActorRuntime.ActorDefinition definition,
                                           FestivalNpcActorRuntime.ActorRuntime runtime,
                                           long now) {
        keepAtPoint(level, npc, definition.points().get(0), runtime, now);
    }

    private static void keepAtPoint(ServerLevel level,
                                    StardewNpcEntity npc,
                                    FestivalNpcActorRuntime.Waypoint point,
                                    FestivalNpcActorRuntime.ActorRuntime runtime,
                                    long now) {
        Vec3 target = point.position();
        if (npc.distanceToSqr(target.x, npc.getY(), target.z) > 0.09D) {
            if (NpcCentralMovementService.tickAuthoredWalkTarget(level, npc, MOVEMENT_OWNER, "station", target)) {
                NpcCentralMovementService.resetAuthoredMovementPlan(npc.getNpcId(), MOVEMENT_OWNER);
            }
            runtime.setLastStaticVerifyTick(now - STATIC_VERIFY_TICKS);
            return;
        }
        if (now - runtime.lastStaticVerifyTick() < STATIC_VERIFY_TICKS) return;
        runtime.setLastStaticVerifyTick(now);
        NpcCentralMovementService.stopAuthoredMovement(npc);
        NpcCentralMovementService.resetAuthoredMovementPlan(npc.getNpcId(), MOVEMENT_OWNER);
        applyYaw(npc, point.yaw());
    }

    private static void despawnForHuntStage(ServerLevel level, String npcId) {
        actors.runtime(npcId).setBoundEntityId(-1);
        NpcCentralMovementService.resetMovementPlan(npcId);
        NpcCentralMovementService.resetAuthoredMovementPlan(npcId, MOVEMENT_OWNER);
        NpcSpawnManager.temporarilyRemoveNpc(level, npcId);
    }

    private static void prepareMainEventActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        selectRoster(level);
        actors.setActorsActive(true);
        for (FestivalNpcActorRuntime.ActorDefinition definition : actors.actors().values()) {
            actors.runtime(definition.npcId()).setWaitUntilTick(0);
            NpcCentralMovementService.resetAuthoredMovementPlan(definition.npcId(), MOVEMENT_OWNER);
            if (mainEventPoint(definition.npcId()) == null) {
                despawnForHuntStage(level, definition.npcId());
                continue;
            }
            actors.setStation(level, definition.npcId(), mainEventPoint(definition.npcId()));
            NpcSpawnManager.resumeNpcSpawn(definition.npcId());
            StardewNpcEntity npc = NpcSpawnManager.getTrackedNpc(level, definition.npcId());
            if (npc == null) {
                NpcSpawnManager.forceSpawnNpc(definition.npcId());
            }
            FestivalNpcActorRuntime.Waypoint point = mainEventPoint(definition.npcId());
            if (npc != null && point != null) {
                placeAt(level, npc, point);
                npc.addTag(ACTOR_TAG);
                actors.runtime(definition.npcId()).setBoundEntityId(npc.getId());
            }
        }
    }

    private static FestivalNpcActorRuntime.Waypoint mainEventPoint(String npcId) {
        return EggFestivalLayout.actor(evenYear, npcId);
    }

    private static void placeAt(ServerLevel level, StardewNpcEntity npc, FestivalNpcActorRuntime.Waypoint point) {
        npc.getNavigation().stop();
        npc.moveTo(point.position().x, point.position().y, point.position().z, point.yaw(), 0.0F);
        NpcCentralMovementService.snapToSurface(level, npc);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.hasImpulse = false;
        applyYaw(npc, point.yaw());
        npc.setWalking(false);
    }

    private static void applyYaw(StardewNpcEntity npc, float yaw) {
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
    }

    private static Map<String, FestivalNpcActorRuntime.ActorDefinition> createActors(boolean includeLeo, boolean evenYear) {
        var starts = evenYear ? EggFestivalLayout.EVEN_SETUP : EggFestivalLayout.ODD_SETUP;
        var routes = evenYear ? EggFestivalLayout.EVEN_SETUP_ROUTES : EggFestivalLayout.ODD_SETUP_ROUTES;
        List<FestivalNpcActorRuntime.ActorDefinition> definitions = new ArrayList<>();
        starts.forEach((id, start) -> {
            if (("leo".equals(id) && !includeLeo) || ("kent".equals(id) && !includeKent)) return;
            var points = new ArrayList<FestivalNpcActorRuntime.Waypoint>();
            points.add("pierre".equals(id) ? EggFestivalStall.vendor(evenYear) : start);
            points.addAll(routes.getOrDefault(id, List.of()));
            definitions.add(FestivalNpcActorRuntime.ActorDefinition.create(id, points, true, 0));
        });
        return actorMap(definitions);
    }
}
