package com.stardew.craft.npc.runtime;

import com.stardew.craft.server.ServerScopedState;
import static com.stardew.craft.npc.runtime.NpcCentralMovementService.*;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Cutscene and activity walks along authored targets, with their own plans and debug snapshots.
 * Moved verbatim out of {@link NpcCentralMovementService} (docs/refactor-roadmap-2026-12.md, step 2c).
 */
final class NpcAuthoredWalks {
    private NpcAuthoredWalks() {
    }

    static final Map<String, NpcRoutePlan> AUTHORED_PLANS = ServerScopedState.track("NpcAuthoredWalks.AUTHORED_PLANS", new HashMap<>());
    static final Map<String, AuthoredDebugSnapshot> AUTHORED_DEBUG_SNAPSHOTS = ServerScopedState.track("NpcAuthoredWalks.AUTHORED_DEBUG_SNAPSHOTS", new HashMap<>());
    static final Map<String, AuthoredSignature> AUTHORED_SIGNATURES = ServerScopedState.track("NpcAuthoredWalks.AUTHORED_SIGNATURES", new HashMap<>());

    public static void resetAuthoredMovementPlan(String npcId, String owner) {
        String key = authoredPlanKey(npcId, owner);
        if (key.isBlank()) {
            return;
        }
        disposePlan(AUTHORED_PLANS.remove(key));
        AUTHORED_DEBUG_SNAPSHOTS.remove(key);
    }


    public static AuthoredDebugSnapshot getAuthoredDebugSnapshot(String npcId, String owner) {
        String key = authoredPlanKey(npcId, owner);
        return key.isBlank() ? null : AUTHORED_DEBUG_SNAPSHOTS.get(key);
    }


    public static boolean tickAuthoredWalkTarget(ServerLevel level,
                                                StardewNpcEntity npc,
                                                String owner,
                                                String pointId,
                                                Vec3 target) {
        if (level == null || npc == null || target == null) {
            return false;
        }
        ensureServerContext(level);
        if (NpcInteractionService.isDialogueMovementLocked(npc.getNpcId()) || npc.isFacingOverrideActive()
                || npc.isNativeActivityMovementLocked()) {
            stopAuthoredMovement(npc);
            return false;
        }
        if (NpcExecutionCoordinator.claim(npc,"authored:"+owner,50,2)<0) return false;
        String key = authoredPlanKey(npc.getNpcId(), owner);
        if (key.isBlank()) {
            return false;
        }

        long now = level.getGameTime();
        String signature = key + "#" + pointId + "#"
            + String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f", target.x, target.y, target.z);
        NpcRoutePlan plan = AUTHORED_PLANS.get(key);
        boolean needsNewPlan = plan == null
            || !signature.equals(plan.signature)
            || !npc.getUUID().equals(plan.boundEntityUuid);
        if (needsNewPlan) {
            if (plan != null) {
                closeOpenedDoors(level, npc, plan, true);
                npc.getNavigation().stop();
                stopHorizontalMotionPreserveGravity(npc);
            }
            plan = new NpcRoutePlan(signature, npc.getUUID(), List.of(NpcRoutePlanner.NpcRouteStep.walk(pointId, target)), now);
            plan.progressCheckX = npc.getX();
            plan.progressCheckZ = npc.getZ();
            AUTHORED_PLANS.put(key, plan);
        }

        executePlanTick(level, npc, plan);
        updateAuthoredDebugSnapshot(key, npc, plan, now);
        return plan.currentStepIndex >= plan.steps.size();
    }


    public static int tickAuthoredWalkRoute(ServerLevel level,
                                           StardewNpcEntity npc,
                                           String owner,
                                           String routeId,
                                           List<Vec3> targets,
                                           boolean loop) {
        if (level == null || npc == null || targets == null || targets.isEmpty()) {
            return -1;
        }
        ensureServerContext(level);
        if (NpcInteractionService.isDialogueMovementLocked(npc.getNpcId()) || npc.isFacingOverrideActive()
                || npc.isNativeActivityMovementLocked()) {
            stopAuthoredMovement(npc);
            return -1;
        }
        if (NpcExecutionCoordinator.claim(npc,"authored:"+owner,50,2)<0) return -1;
        String key = authoredPlanKey(npc.getNpcId(), owner);
        if (key.isBlank()) {
            return -1;
        }

        long now = level.getGameTime();
        String signature = authoredRouteSignature(key, routeId, targets, loop);
        NpcRoutePlan plan = AUTHORED_PLANS.get(key);
        boolean needsNewPlan = plan == null
            || !signature.equals(plan.signature)
            || !npc.getUUID().equals(plan.boundEntityUuid);
        if (needsNewPlan) {
            if (plan != null) {
                closeOpenedDoors(level, npc, plan, true);
                npc.getNavigation().stop();
                stopHorizontalMotionPreserveGravity(npc);
            }
            List<NpcRoutePlanner.NpcRouteStep> steps = new ArrayList<>();
            String pointPrefix = routeId == null || routeId.isBlank() ? "authored" : routeId.trim();
            for (int i = 0; i < targets.size(); i++) {
                steps.add(NpcRoutePlanner.NpcRouteStep.walk(pointPrefix + "_" + i, targets.get(i)));
            }
            plan = new NpcRoutePlan(signature, npc.getUUID(), steps, now);
            plan.tightStepArrival = true;
            plan.progressCheckX = npc.getX();
            plan.progressCheckZ = npc.getZ();
            AUTHORED_PLANS.put(key, plan);
        }

        if (plan.currentStepIndex >= plan.steps.size()) {
            if (!loop) {
                return -1;
            }
            restartAuthoredRoutePlan(level, npc, plan, now);
        }

        int previousStepIndex = plan.currentStepIndex;
        executePlanTick(level, npc, plan);
        int reachedStepIndex = plan.currentStepIndex > previousStepIndex ? previousStepIndex : -1;
        if (loop && plan.currentStepIndex >= plan.steps.size()) {
            restartAuthoredRoutePlan(level, npc, plan, now);
        }
        updateAuthoredDebugSnapshot(key, npc, plan, now);
        return reachedStepIndex;
    }


    static String authoredRouteSignature(String key, String routeId, List<Vec3> targets, boolean loop) {
        AuthoredSignature last = AUTHORED_SIGNATURES.get(key);
        if (last != null && last.loop() == loop && java.util.Objects.equals(last.routeId(), routeId)
                && last.targets().equals(targets)) {
            return last.signature();
        }
        String signature = formatAuthoredRouteSignature(key, routeId, targets, loop);
        AUTHORED_SIGNATURES.put(key, new AuthoredSignature(routeId, loop, List.copyOf(targets), signature));
        return signature;
    }


    static String formatAuthoredRouteSignature(String key, String routeId, List<Vec3> targets, boolean loop) {
        StringBuilder signature = new StringBuilder(key)
            .append('#')
            .append(routeId == null ? "" : routeId.trim())
            .append("#loop=")
            .append(loop);
        for (Vec3 target : targets) {
            signature.append('#').append(String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f", target.x, target.y, target.z));
        }
        return signature.toString();
    }


    static void restartAuthoredRoutePlan(ServerLevel level, StardewNpcEntity npc, NpcRoutePlan plan, long now) {
        closeOpenedDoors(level, npc, plan, true);
        npc.getNavigation().stop();
        stopHorizontalMotionPreserveGravity(npc);
        plan.currentStepIndex = 0;
        plan.stagedPath = null;
        plan.consecutiveNavFailures = 0;
        plan.lastProgressTick = now;
        plan.stuckCheckCount = 0;
        plan.progressCheckTick = now;
        plan.progressCheckX = npc.getX();
        plan.progressCheckZ = npc.getZ();
        plan.lastRepathTick = now - NpcNavigationPolicy.current().retryTicks();
        plan.debugStage = "loop_restart";
    }


    static void updateAuthoredDebugSnapshot(String key, StardewNpcEntity npc, NpcRoutePlan plan, long now) {
        if (key == null || key.isBlank() || npc == null || plan == null) {
            return;
        }
        boolean hasPath = npc.getNavigation().getPath() != null;
        boolean navDone = npc.getNavigation().isDone();
        BlockPos navTarget = npc.getNavigation().getTargetPos();
        AuthoredDebugSnapshot snapshot = AUTHORED_DEBUG_SNAPSHOTS.computeIfAbsent(key, ignored -> new AuthoredDebugSnapshot());
        snapshot.stage = plan.debugStage;
        snapshot.pointId = plan.debugPointId;
        snapshot.pathSize = plan.steps.size();
        snapshot.pathIndex = Math.min(plan.currentStepIndex, plan.steps.size());
        snapshot.target = plan.debugTarget;
        snapshot.nextWaypoint = plan.debugNextWaypoint;
        snapshot.repathReason = plan.debugRepathReason;
        snapshot.navFailures = plan.consecutiveNavFailures;
        snapshot.hasPath = hasPath;
        snapshot.navDone = navDone;
        snapshot.navTarget = navTarget == null ? "<none>" : navTarget.toShortString();
        snapshot.position = npc.position();
        snapshot.lastTick = now;
    }


    public static void stopAuthoredMovement(StardewNpcEntity npc) {
        if (npc == null) {
            return;
        }
        npc.getNavigation().stop();
        stopHorizontalMotionPreserveGravity(npc);
    }


    static String authoredPlanKey(String npcId, String owner) {
        String npcKey = NpcRoutePlanner.canonicalNpcId(npcId);
        if (npcKey.isBlank() || owner == null || owner.isBlank()) {
            return "";
        }
        return npcKey + ":" + owner.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
