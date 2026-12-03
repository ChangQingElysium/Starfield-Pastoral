package com.stardew.craft.gingerisland;

import com.stardew.craft.block.crop.StardewCropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Stage the two local actors and camera together. No live player, crop or block is moved. */
record GourmandFieldScene(Vec3 frog, Vec3 farmer, Vec3 eye, Vec3 focus) {
    static GourmandFieldScene find(ServerLevel level, BlockPos crop) {
        var center = Vec3.atBottomCenterOf(crop);
        var focus = center.add(0, .85, 0);
        for (var front : new Direction[]{Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.NORTH}) {
            var right = front.getCounterClockWise();
            for (int distance = 2; distance <= 4; distance++) {
                for (int side : new int[]{1, -1}) {
                    var wing = crop.relative(right, -distance * side);
                    var frog = feet(level, wing.relative(front,-1), 2);
                    if (frog == null) frog = feet(level,wing,2);
                    if (frog == null) frog = feet(level,wing.relative(front),2);
                    if (frog == null) continue;
                    var farmer = feet(level, crop.relative(right, distance * side), .6);
                    if (farmer == null) continue;
                    // Pull back for wider actor spacing. Try a higher view if a foreground object blocks the lens.
                    for (double height : new double[]{2.75, 4.2}) {
                        var eye = center.add(front.getStepX() * (distance + 3.8), height, front.getStepZ() * (distance + 3.8));
                        var lens = AABB.ofSize(eye,.6,.6,.6);
                        if (!clear(level,lens) || level.containsAnyLiquid(lens)) continue;
                        if (visible(level, eye, center.add(0,.34,0), crop)
                                && visible(level,eye,frog.add(0,1.4,0),null)
                                && visible(level,eye,farmer.add(0,1.45,0),null))
                            return new GourmandFieldScene(frog,farmer,eye,focus);
                    }
                }
            }
        }
        return null;
    }

    private static Vec3 feet(ServerLevel level, BlockPos pos, double width) {
        Vec3 center = Vec3.atBottomCenterOf(pos);
        var surface = level.getBlockState(pos.below()).getCollisionShape(level,pos.below());
        if (surface.isEmpty()) return null;
        center = center.add(0,surface.max(Direction.Axis.Y)-1,0);
        double half = width / 2;
        var body = new AABB(center.x-half, center.y+.002, center.z-half,
                center.x+half,center.y+2,center.z+half);
        if (!clear(level,body) || level.containsAnyLiquid(body)) return null;
        for (var p : BlockPos.betweenClosed(BlockPos.containing(body.minX+.001,body.minY+.08,body.minZ+.001),
                BlockPos.containing(body.maxX-.001,body.maxY-.001,body.maxZ-.001))) {
            if (level.getBlockState(p).getBlock() instanceof StardewCropBlock) return null;
        }
        for (double x : new double[]{body.minX+.08,body.maxX-.08}) {
            for (double z : new double[]{body.minZ+.08,body.maxZ-.08}) {
                if (!level.getBlockCollisions(null,new AABB(x-.025,center.y-.13,z-.025,x+.025,center.y,z+.025))
                        .iterator().hasNext()) return null;
            }
        }
        return center;
    }

    private static boolean clear(ServerLevel level, AABB box) {
        return level.getWorldBorder().isWithinBounds(box)
                && level.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                && level.noCollision(box);
    }

    private static boolean visible(ServerLevel level, Vec3 eye, Vec3 at, BlockPos allowed) {
        var hit = level.clip(new com.stardew.craft.port.PortClipContext(eye,at,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(allowed);
    }
}
