package com.stardew.craft.monster;

import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Floor collision for the three land enemies which share a volcano lava pool with the lurk. */
final class VolcanoShoreMovement {
    private BlockPos waypoint;
    private int retryAt;
    private BlockPos lastSurface;

    BlockPos pool(Mob mob) {
        var feet = BlockPos.containing(mob.getX(),mob.getY()-.1,mob.getZ());
        if (mob.level().getFluidState(feet).is(FluidTags.LAVA)) return feet;
        if (mob.level().getFluidState(mob.blockPosition()).is(FluidTags.LAVA)) return mob.blockPosition();
        if (lastSurface != null && feet.getY() >= lastSurface.getY() && feet.getY() <= lastSurface.getY()+2) {
            var under = new BlockPos(feet.getX(),lastSurface.getY(),feet.getZ());
            if (mob.level().getFluidState(under).is(FluidTags.LAVA)) return under;
        }
        lastSurface = null;
        waypoint = null;
        retryAt = 0;
        return null;
    }

    static boolean crossesLava(Mob mob, Vec3 delta) {
        int steps = (int)Math.ceil(delta.horizontalDistance() * 2);
        for (int i = 1; i <= steps; i++) {
            var at = BlockPos.containing(mob.getX()+delta.x*i/steps,mob.getY()+.05,mob.getZ()+delta.z*i/steps);
            for (int depth = 0; depth <= 2; depth++, at = at.below()) {
                if (mob.level().getFluidState(at).is(FluidTags.LAVA)) return true;
                if (!mob.level().getBlockState(at).getCollisionShape(mob.level(),at).isEmpty()) break;
            }
        }
        return false;
    }

    Vec3 swim(Mob mob, BlockPos fluid) {
        while (mob.level().getFluidState(fluid.above()).is(FluidTags.LAVA)) fluid = fluid.above();
        lastSurface = fluid;
        double surface = fluid.getY()+1;
        if (mob.getY() < surface-.02) return new Vec3(0, Math.min(.15,surface-mob.getY()), 0);
        if (waypoint == null || waypoint.getY()!=fluid.getY() || mob.tickCount>=retryAt
                || mob.position().multiply(1,0,1).distanceToSqr(waypoint.getX()+.5,0,waypoint.getZ()+.5)<.015) {
            if (waypoint == null && mob.tickCount<retryAt) return Vec3.ZERO;
            waypoint = nextStep(mob,fluid);
            retryAt = mob.tickCount + (waypoint == null ? 20 : 12);
        }
        if (waypoint == null) return Vec3.ZERO;
        double height = landingHeight(mob,waypoint);
        if (mob.getY() < height-.02) return new Vec3(0,Math.min(.18,height-mob.getY()),0);
        Vec3 direction = new Vec3(waypoint.getX()+.5-mob.getX(),0,waypoint.getZ()+.5-mob.getZ());
        return direction.scale(Math.min(1,.15/Math.max(.001,direction.length())));
    }

    private static double landingHeight(Mob mob, BlockPos pos) {
        var above = pos.above();
        var lip = mob.level().getBlockState(above).getCollisionShape(mob.level(),above);
        return above.getY() + (lip.isEmpty() ? 0 : lip.max(Direction.Axis.Y));
    }

    private static BlockPos nextStep(Mob mob, BlockPos start) {
        var first = new HashMap<BlockPos,BlockPos>();
        var pending = new ArrayDeque<BlockPos>();
        first.put(start,start);
        pending.add(start);
        while (!pending.isEmpty() && first.size() < 768) {
            var from = pending.removeFirst();
            for (var side : Direction.Plane.HORIZONTAL) {
                var p = from.relative(side);
                if (first.containsKey(p) || !mob.level().hasChunkAt(p)) continue;
                boolean water = mob.level().getFluidState(p).is(FluidTags.LAVA);
                if (!water && !mob.level().getBlockState(p).isFaceSturdy(mob.level(),p,Direction.UP)) continue;
                double y = landingHeight(mob,p);
                if (water && y > p.getY()+1 || !mob.level().noCollision(mob,mob.getBoundingBox()
                        .move(p.getX()+.5-mob.getX(),y-mob.getY(),p.getZ()+.5-mob.getZ()))) continue;
                var step = from.equals(start) ? p : first.get(from);
                if (!water) return step;
                first.put(p,step);
                pending.addLast(p);
            }
        }
        return null;
    }
}
