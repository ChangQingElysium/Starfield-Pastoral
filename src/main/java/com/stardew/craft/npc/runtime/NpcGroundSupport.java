package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortLevels;
import static com.stardew.craft.npc.runtime.NpcCentralMovementService.*;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.interior.InteriorRegionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Standing-cell, clearance and ground-contact checks for walking residents.
 * Moved verbatim out of {@link NpcCentralMovementService} (docs/refactor-roadmap-2026-12.md, step 2c).
 */
final class NpcGroundSupport {
    private NpcGroundSupport() {
    }

    static boolean hasBodyClearanceAt(ServerLevel level, StardewNpcEntity npc, Vec3 target) {
        Vec3 delta = target.subtract(npc.position());
        return PortLevels.noBlockCollision(level, npc, npc.getBoundingBox().move(delta));
    }


    /** Recover only an embedded start, on a supported cell within the same room. */
    static Vec3 nearestClearStart(ServerLevel level, StardewNpcEntity npc) {
        String room = InteriorRegionRegistry.fixedInteriorIdAt(npc.blockPosition());
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos origin = npc.blockPosition();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            for (int y = -4; y <= 8; y++) {
                BlockPos supportPos = origin.offset(x, y, z);
                if (!level.hasChunkAt(supportPos)) continue;
                var shape = level.getBlockState(supportPos).getCollisionShape(level, supportPos,
                        net.minecraft.world.phys.shapes.CollisionContext.of(npc));
                if (shape.isEmpty()) continue;
                Vec3 candidate = new Vec3(supportPos.getX() + .5,
                        supportPos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), supportPos.getZ() + .5);
                double distance = candidate.distanceToSqr(npc.position());
                if (distance >= bestDistance || Math.abs(candidate.y - npc.getY()) > 8
                        || !room.equals(InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(candidate)))
                        || !hasUsableStandingCellAt(level, npc, candidate)) continue;
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }


    /**
     * Tests the authored standing cell itself. Obstacles between the actor and this
     * cell require a detour; they do not make the destination a furniture anchor.
     */
    static boolean hasUsableStandingCellAt(ServerLevel level, StardewNpcEntity npc, Vec3 target) {
        Vec3 delta = target.subtract(npc.position());
        AABB targetBody = npc.getBoundingBox().move(delta);
        if (!PortLevels.noBlockCollision(level, npc, targetBody)) return false;
        return !PortLevels.noBlockCollision(level, npc, targetBody.move(0.0D, -0.08D, 0.0D));
    }


    /** Snap a newly placed NPC to nearby collision support, including slabs and carpets. */
    public static void snapToSurface(ServerLevel level, net.minecraft.world.entity.Mob npc) {
        snapToNearbySupport(level, npc);
    }


    static boolean restoreGroundContact(ServerLevel level, net.minecraft.world.entity.Mob npc) {
        if (npc.onGround()) {
            return true;
        }
        if (npc.isPassenger() || npc.isInWaterOrBubble()) {
            return false;
        }
        double previousY = npc.getY();
        Vec3 velocity = npc.getDeltaMovement();
        boolean supported = snapToNearbySupport(level, npc);
        // When only the flag was stale, let the next physics tick observe downward
        // contact. Zeroing gravity here forever makes a stationary NPC airborne
        // during its own tick, even when its feet are exactly on the mat.
        if (supported && velocity.y < 0 && Math.abs(npc.getY() - previousY) < 1.0e-7)
            npc.setDeltaMovement(velocity);
        return supported;
    }


    static boolean snapToNearbySupport(ServerLevel level, net.minecraft.world.entity.Mob npc) {
        final double maxDrop = 0.75D;
        final double maxRise = 0.25D;
        double feetY = npc.getY();
        double localX;
        double localZ;
        double bestSurfaceY = Double.NEGATIVE_INFINITY;
        int blockX = net.minecraft.util.Mth.floor(npc.getX());
        int blockZ = net.minecraft.util.Mth.floor(npc.getZ());

        for (int blockY = net.minecraft.util.Mth.floor(feetY - maxDrop);
             blockY <= net.minecraft.util.Mth.floor(feetY + maxRise);
             blockY++) {
            BlockPos supportPos = new BlockPos(blockX, blockY, blockZ);
            if (!level.hasChunkAt(supportPos)) {
                continue;
            }
            BlockState state = level.getBlockState(supportPos);
            if (!state.getFluidState().isEmpty()) {
                continue;
            }
            localX = npc.getX() - blockX;
            localZ = npc.getZ() - blockZ;
            for (AABB shape : state.getCollisionShape(
                    level, supportPos, net.minecraft.world.phys.shapes.CollisionContext.of(npc)).toAabbs()) {
                double surfaceY = blockY + shape.maxY;
                if (surfaceY < feetY - maxDrop || surfaceY > feetY + maxRise
                        || localX < shape.minX || localX > shape.maxX
                        || localZ < shape.minZ || localZ > shape.maxZ) {
                    continue;
                }
                bestSurfaceY = Math.max(bestSurfaceY, surfaceY);
            }
        }

        if (!Double.isFinite(bestSurfaceY)) {
            return false;
        }
        AABB settledBody = npc.getBoundingBox().move(0.0D, bestSurfaceY - feetY, 0.0D).deflate(1.0E-7D);
        if (!PortLevels.noBlockCollision(level, npc, settledBody)) {
            return false;
        }
        npc.setPos(npc.getX(), bestSurfaceY, npc.getZ());
        npc.setOnGround(true);
        npc.fallDistance = 0.0F;
        Vec3 velocity = npc.getDeltaMovement();
        npc.setDeltaMovement(velocity.x, 0.0D, velocity.z);
        return true;
    }
}
