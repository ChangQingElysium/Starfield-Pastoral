package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortLevels;
import static com.stardew.craft.npc.runtime.NpcCentralMovementService.*;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Residents yielding to each other at a shared destination.
 * Moved verbatim out of {@link NpcCentralMovementService} (docs/refactor-roadmap-2026-12.md, step 2c).
 */
final class NpcCrowdYield {
    private NpcCrowdYield() {
    }

    /**
     * Break a stable doorway deadlock without teleporting either actor. The NPC that is
     * behind yields first; side-by-side ties use the stable NPC id so both actors never
     * make the same decision. The brief retreat gives the other body enough room to take
     * the shared node, after which normal A* planning resumes.
     */
    static boolean startCrowdYield(ServerLevel level,
                                           StardewNpcEntity npc,
                                           NpcRoutePlan plan,
                                           Vec3 routeTarget,
                                           long now) {
        Vec3 waypoint = nextPathNodeTarget(npc);
        if (waypoint == null) waypoint = routeTarget;
        Vec3 forward = new Vec3(waypoint.x - npc.getX(), 0.0D, waypoint.z - npc.getZ());
        if (forward.horizontalDistanceSqr() < 1.0E-4D) {
            forward = new Vec3(routeTarget.x - npc.getX(), 0.0D, routeTarget.z - npc.getZ());
        }
        if (forward.horizontalDistanceSqr() < 1.0E-4D) return false;
        forward = forward.normalize();

        List<StardewNpcEntity> nearby = level.getEntitiesOfClass(
                StardewNpcEntity.class,
                npc.getBoundingBox().inflate(1.15D, 0.5D, 1.15D),
                other -> other != npc && other.isAlive() && other.isPushable());
        StardewNpcEntity blocker = null;
        double nearestDistance = Double.MAX_VALUE;
        for (StardewNpcEntity other : nearby) {
            Vec3 relative = other.position().subtract(npc.position());
            double alongRoute = relative.x * forward.x + relative.z * forward.z;
            boolean sideBySide = Math.abs(alongRoute) <= 0.12D;
            boolean mustYield = alongRoute > 0.12D
                    || sideBySide && stableNpcOrder(npc).compareTo(stableNpcOrder(other)) > 0;
            double distance = relative.horizontalDistanceSqr();
            if (mustYield && distance < nearestDistance) {
                blocker = other;
                nearestDistance = distance;
            }
        }
        if (blocker == null) return false;

        Vec3 side = new Vec3(-forward.z, 0.0D, forward.x);
        Vec3 toBlocker = blocker.position().subtract(npc.position());
        double blockerSide = toBlocker.x * side.x + toBlocker.z * side.z;
        double awaySign = blockerSide >= 0.0D ? -1.0D : 1.0D;
        Vec3[] offsets = {
            forward.scale(-0.75D),
            forward.scale(-0.60D).add(side.scale(0.35D * awaySign)),
            forward.scale(-0.45D).add(side.scale(0.50D * awaySign))
        };
        for (Vec3 offset : offsets) {
            Vec3 candidate = npc.position().add(offset);
            if (!hasSupportedApproach(level, npc, candidate)
                    || !PortLevels.noBlockCollision(level, npc, npc.getBoundingBox()
                        .expandTowards(offset.x, 0.0D, offset.z).deflate(1.0E-7D))) {
                continue;
            }
            npc.getNavigation().stop();
            stopHorizontalMotionPreserveGravity(npc);
            plan.crowdYieldTarget = candidate;
            plan.crowdYieldUntil = now + 24L;
            plan.debugStage = "crowd_yield";
            plan.debugRepathReason = "nearby_npc_" + stableNpcOrder(blocker);
            plan.debugNextWaypoint = candidate;
            return true;
        }
        return false;
    }


    static String stableNpcOrder(StardewNpcEntity npc) {
        String id = npc.getNpcId();
        return id == null || id.isBlank() ? npc.getUUID().toString() : id;
    }


    static StardewNpcEntity destinationBlocker(ServerLevel level,
                                                        StardewNpcEntity npc,
                                                        Vec3 target) {
        Vec3 delta = target.subtract(npc.position());
        AABB targetBody = npc.getBoundingBox().move(delta).inflate(0.05D, 0.02D, 0.05D);
        return level.getEntitiesOfClass(
                        StardewNpcEntity.class,
                        targetBody,
                        other -> other != npc && other.isAlive() && other.isPushable())
                .stream()
                .min(java.util.Comparator.comparing(NpcCrowdYield::stableNpcOrder))
                .orElse(null);
    }
}
