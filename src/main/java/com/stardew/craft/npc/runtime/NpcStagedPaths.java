package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcCentralMovementService.*;
import static com.stardew.craft.npc.runtime.NpcGroundSupport.hasUsableStandingCellAt;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.NpcPathNavigation;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.interior.InteriorRegionRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Long walks resolved as staged partial paths that continue from each reachable endpoint.
 * Moved verbatim out of {@link NpcCentralMovementService} (docs/refactor-roadmap-2026-12.md, step 2c).
 */
final class NpcStagedPaths {
    private NpcStagedPaths() {
    }

    /** Long outdoor routes are validated in small, separately budgeted A* segments. */
    static final int MAX_STAGED_CONTINUATION_SEGMENTS = 6;

    static boolean followReachableEndpoint(StardewNpcEntity npc, NpcRoutePlan plan,
                                                    net.minecraft.world.level.pathfinder.Path path,
                                                    Vec3 target, double speed) {
        if (!plan.allowNearestReachableFinal || path == null || path.getNodeCount() == 0
                || !(npc.level() instanceof ServerLevel level)) return false;
        Vec3 endpoint = path.getEntityPosAtNode(npc, path.getNodeCount() - 1);
        String expected = InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(target));
        if (!expected.equals(InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(endpoint)))
                || !expected.equals(InteriorRegionRegistry.fixedInteriorIdAt(npc.blockPosition()))) return false;
        // A stair landing must be reached on its own floor. A partial path to
        // the floor above or below cannot stand in for an authored indoor bend.
        var step = plan.steps.get(plan.currentStepIndex);
        if (!expected.isBlank() && step.passThrough && !BlockPos.containing(target).equals(BlockPos.containing(endpoint))) {
            npc.getNavigation().stop();
            return false;
        }
        // Preserve the actual floor height (slabs/stairs), rather than rounding it up.
        var support = level.getBlockState(BlockPos.containing(endpoint).below())
                .getCollisionShape(level, BlockPos.containing(endpoint).below());
        if (!support.isEmpty()) endpoint = new Vec3(endpoint.x,
                BlockPos.containing(endpoint).getY() - 1 + support.max(net.minecraft.core.Direction.Axis.Y), endpoint.z);
        int next = plan.currentStepIndex + 1;
        boolean portalApproach = next < plan.steps.size()
                && plan.steps.get(next).mode == NpcRoutePlanner.RouteStepMode.WARP;
        boolean reachesPortal = endpoint.subtract(target).horizontalDistanceSqr()
                <= PORTAL_APPROACH_RADIUS * PORTAL_APPROACH_RADIUS && Math.abs(target.y - endpoint.y) <= 2.0D;
        boolean mustReachStep = portalApproach || step.passThrough;
        boolean reachedStepArea = portalApproach ? reachesPortal
                : BlockPos.containing(target).equals(BlockPos.containing(endpoint));
        if (mustReachStep && !reachedStepArea && !usefulPartialSegment(npc.position(), endpoint, target, expected)) {
            npc.getNavigation().stop();
            return false;
        }
        if (!hasUsableStandingCellAt(level, npc, endpoint)) return false;
        npc.getNavigation().stop();
        List<net.minecraft.world.level.pathfinder.Node> endpointNodes = new ArrayList<>();
        appendPathNodes(endpointNodes, path);
        boolean started = npc.getNavigation().moveTo(new net.minecraft.world.level.pathfinder.Path(
                endpointNodes, BlockPos.containing(endpoint), true), speed);
        if (started) {
            if (!mustReachStep) {
                plan.fallbackEndpoint = endpoint;
                plan.fallbackStep = plan.currentStepIndex;
            }
            // An entrance or approach waypoint advances only after the actor reaches it.
            plan.debugRepathReason = mustReachStep ? "verified_approach_segment" : "verified_nearest_endpoint";
        }
        return started;
    }


    static boolean beginStagedPartialPath(
            ServerLevel level, StardewNpcEntity npc, NpcRoutePlan plan,
            net.minecraft.world.level.pathfinder.Path first, Vec3 target) {
        if (first == null || first.getEndNode() == null || first.getNodeCount() == 0) return false;
        List<net.minecraft.world.level.pathfinder.Node> nodes = new ArrayList<>();
        appendPathNodes(nodes, first);
        Vec3 endpoint = first.getEntityPosAtNode(npc, first.getNodeCount() - 1);
        String region = InteriorRegionRegistry.fixedInteriorIdAt(npc.blockPosition());
        String targetRegion = InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(target));
        if (!region.equals(targetRegion)
                || !usefulPartialSegment(npc.position(), endpoint, target, region)) {
            return false;
        }
        plan.stagedPath = new StagedPath(nodes, endpoint, target, region);
        return true;
    }


    /**
     * Extend at most one A* segment per call. The global navigation budget therefore
     * also bounds staged route verification: a single NPC can no longer hide four
     * searches inside one server tick. Custom road-aware search gets the first chance;
     * vanilla is tried on a later tick only when the custom evaluator cannot progress.
     */
    static net.minecraft.world.level.pathfinder.Path continueStagedPartialPath(
            ServerLevel level, StardewNpcEntity npc, NpcRoutePlan plan, Vec3 target) {
        StagedPath staged = plan.stagedPath;
        if (staged == null || staged.target.distanceToSqr(target) > 1.0E-6D) {
            plan.stagedPath = null;
            return null;
        }
        BlockPos endpointPos = BlockPos.containing(staged.endpoint);
        if (staged.continuationSegments >= MAX_STAGED_CONTINUATION_SEGMENTS
                || !staged.tryVanilla && !staged.visitedEndpoints.add(endpointPos)) {
            retainReachableStagedPath(plan, staged);
            return null;
        }

        StardewNpcEntity probe = new StardewNpcEntity(ModEntities.STARDEW_NPC.get(), level);
        probe.setNpcId(npc.getNpcId());
        probe.setPos(staged.endpoint.x, staged.endpoint.y, staged.endpoint.z);
        probe.setOnGround(true);
        probe.refreshDimensions();
        net.minecraft.world.level.pathfinder.Path continuation;
        try {
            continuation = probe.getNavigation() instanceof NpcPathNavigation navigation
                    ? staged.tryVanilla
                        ? navigation.createVanillaDiagnosticPath(BlockPos.containing(target))
                        : navigation.createNpcDiagnosticPath(BlockPos.containing(target))
                    : null;
            if (!validContinuationSeam(continuation, endpointPos)) {
                return deferVanillaOrFail(plan, staged);
            }
            Vec3 nextEndpoint = continuation.getEntityPosAtNode(probe, continuation.getNodeCount() - 1);
            if (!continuation.canReach()
                    && !usefulPartialSegment(staged.endpoint, nextEndpoint, target, staged.region)) {
                return deferVanillaOrFail(plan, staged);
            }
            appendPathNodes(staged.nodes, continuation);
            if (continuation.canReach()) {
                plan.stagedPath = null;
                return new net.minecraft.world.level.pathfinder.Path(
                        staged.nodes, BlockPos.containing(target), true);
            }
            staged.endpoint = nextEndpoint;
            staged.continuationSegments++;
            staged.tryVanilla = false;
            return null;
        } finally {
            probe.discard();
        }
    }


    static net.minecraft.world.level.pathfinder.Path deferVanillaOrFail(
            NpcRoutePlan plan, StagedPath staged) {
        if (!staged.tryVanilla) {
            staged.tryVanilla = true;
        } else {
            retainReachableStagedPath(plan, staged);
        }
        return null;
    }


    static void retainReachableStagedPath(NpcRoutePlan plan, StagedPath staged) {
        plan.failedStagedPath = new net.minecraft.world.level.pathfinder.Path(
                new ArrayList<>(staged.nodes), BlockPos.containing(staged.endpoint), false);
        plan.stagedPath = null;
    }


    static boolean validContinuationSeam(net.minecraft.world.level.pathfinder.Path continuation,
                                                  BlockPos endpointPos) {
        if (continuation == null || continuation.getEndNode() == null || continuation.getNodeCount() == 0) {
            return false;
        }
        BlockPos seam = continuation.getNodePos(0);
        return Math.abs(seam.getX() - endpointPos.getX()) <= 1
                && Math.abs(seam.getY() - endpointPos.getY()) <= 1
                && Math.abs(seam.getZ() - endpointPos.getZ()) <= 1;
    }


    static boolean usefulPartialSegment(Vec3 start, Vec3 endpoint, Vec3 target, String region) {
        return start.subtract(endpoint).horizontalDistanceSqr() >= 16.0D
                && start.subtract(target).horizontalDistance()
                    - endpoint.subtract(target).horizontalDistance() >= 4.0D
                && region.equals(InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(endpoint)));
    }


    static void appendPathNodes(List<net.minecraft.world.level.pathfinder.Node> output,
                                        net.minecraft.world.level.pathfinder.Path path) {
        for (int index = 0; index < path.getNodeCount(); index++) {
            var node = path.getNode(index);
            if (!output.isEmpty()) {
                var last = output.get(output.size() - 1);
                if (last.x == node.x && last.y == node.y && last.z == node.z) continue;
            }
            output.add(node);
        }
    }
}
