package com.stardew.craft.interior.door;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

/** Two fixed upright apertures in the same level. No entity or ticking block entity. */
public record DoorConnection(Vec3 outside, Vec3 inside, double width,
                             int outsideSign, int insideSign, double height, boolean eastWest, int turns) {
    public DoorConnection(Vec3 outside, Vec3 inside, double width, int outsideSign, int insideSign, double height, boolean eastWest) {
        this(outside, inside, width, outsideSign, insideSign, height, eastWest, 0);
    }
    public DoorConnection(Vec3 outside, Vec3 inside, double width, int outsideSign, int insideSign, double height) {
        this(outside, inside, width, outsideSign, insideSign, height, false);
    }

    public Vec3 halfSpan() {
        return halfSpan(true);
    }

    public boolean xNormal(boolean entering) {
        return entering || (turns & 1) == 0 ? eastWest : !eastWest;
    }

    public Vec3 halfSpan(boolean entering) {
        return xNormal(entering) ? new Vec3(0, 0, width * .5) : new Vec3(width * .5, 0, 0);
    }

    public double lateralOffset(Vec3 point, Vec3 center, boolean entering) {
        return xNormal(entering) ? point.z - center.z : point.x - center.x;
    }

    public DoorConnection(Vec3 outside, Vec3 inside, double width, int outsideSign, int insideSign) {
        this(outside, inside, width, outsideSign, insideSign, 2);
    }
    public double halfHeight() { return height * .5; }

    public DoorConnection {
        if (outside == null || inside == null || !finite(outside) || !finite(inside)
                || !Double.isFinite(width) || width <= 0 || !Double.isFinite(height) || height <= 0) {
            throw new IllegalArgumentException("Door apertures must be finite and have positive width");
        }
        if (turns < 0 || turns > 3) throw new IllegalArgumentException("Invalid door rotation");
        if ((outsideSign != -1 && outsideSign != 1)
                || (insideSign != -1 && insideSign != 1)) {
            throw new IllegalArgumentException("Door directions must be -1 or 1");
        }
    }

    public Vec3 origin(boolean entering) { return entering ? outside : inside; }
    public Vec3 destination(boolean entering) { return entering ? inside : outside; }
    public float yawChange(boolean entering) {
        int steps = turns == 3 ? -1 : turns;
        return 90f * (entering ? steps : -steps);
    }

    public Vec3 rotate(Vec3 v, boolean entering) {
        return switch (entering ? turns : (4 - turns) % 4) {
            case 1 -> new Vec3(-v.z, v.y, v.x);
            case 2 -> new Vec3(-v.x, v.y, -v.z);
            case 3 -> new Vec3(v.z, v.y, -v.x);
            default -> v;
        };
    }

    public Vec3 mapPoint(Vec3 source, boolean entering) {
        return destination(entering).add(rotate(source.subtract(origin(entering)), entering));
    }

    /** Preserve jumping/falling height, while lifting a body approaching below the threshold floor. */
    public Vec3 movementDestinationBase(Vec3 source, boolean entering) {
        Vec3 point = mapPoint(source, entering);
        return new Vec3(point.x, Math.max(destination(entering).y - halfHeight(), point.y), point.z);
    }

    public void movePlayer(net.minecraft.world.entity.player.Player player, Vec3 destination, boolean entering) {
        var before = player.position();
        var lastTick = rotate(new Vec3(player.xo, player.yo, player.zo).subtract(before), entering).add(destination);
        var lastFrame = rotate(new Vec3(player.xOld, player.yOld, player.zOld).subtract(before), entering).add(destination);
        player.setPos(destination);
        player.xo = lastTick.x; player.yo = lastTick.y; player.zo = lastTick.z;
        player.xOld = lastFrame.x; player.yOld = lastFrame.y; player.zOld = lastFrame.z;
        if (turns != 0) {
            float yaw = yawChange(entering);
            player.setYRot(player.getYRot() + yaw);
            player.yRotO += yaw;
            player.yHeadRot += yaw; player.yHeadRotO += yaw;
            player.yBodyRot += yaw; player.yBodyRotO += yaw;
            player.setDeltaMovement(rotate(player.getDeltaMovement(), entering));
        }
    }

    /** Finds the first clear threshold height, accounting for carpet and other thin floor shapes. */
    @Nullable
    public Vec3 movementDestination(Level level, Entity entity, Vec3 source, boolean entering) {
        return movementDestination(level, entity, source, entering, false);
    }

    @Nullable
    public Vec3 movementDestination(Level level, Entity entity, Vec3 source, boolean entering, boolean requireFloor) {
        Vec3 base = movementDestinationBase(source, entering);
        AABB baseBox = entity.getBoundingBox().move(base.subtract(entity.position()));
        // noCollision may inspect neighboring chunks. Never predict into unloaded data or load
        // destination terrain synchronously on the server while processing a movement packet.
        if (!loaded(level, baseBox.expandTowards(0, .75, 0))) return null;
        for (int step = 0; step <= 12; step++) {
            double offset = step / 16.0;
            AABB target = baseBox.move(0, offset, 0);
            if (!level.noCollision(entity, target)) continue;
            // Measure from the threshold, so jumping does not enlarge the permitted drop.
            double drop = target.minY - (destination(entering).y - halfHeight()) + 1.01;
            if (!requireFloor || landingDrop(level, entity, target, drop) > -drop) return base.add(0, offset, 0);
        }
        return null;
    }

    boolean beyondInteriorFloor(Level level, Entity entity) {
        Vec3 feet = entity.position();
        double depth = -distance(feet, false);
        double height = feet.y - (inside.y - halfHeight());
        if (depth < .5 || depth > 2.5 || height < -3 || height > 1.5
                || Math.abs(lateralOffset(feet, inside, false)) > width * .5 + .5) return false;
        double drop = Math.max(.125, height + 1.01);
        return landingDrop(level, entity, entity.getBoundingBox(), drop) <= -drop;
    }

    @Nullable
    Vec3 safePositionBefore(Level level, Entity entity, boolean entering) {
        Vec3 threshold = origin(entering).subtract(0, halfHeight(), 0);
        Vec3 backwards = direction(entering).reverse();
        Vec3 sideways = halfSpan(entering).normalize().scale(.75);
        for (double setback = .8; setback <= 2.8; setback += .5) {
            Vec3 center = threshold.add(backwards.scale(setback)).add(0, .75, 0);
            for (int lateral : new int[]{0, -1, 1}) {
                Vec3 start = center.add(sideways.scale(lateral));
                AABB body = entity.getBoundingBox().move(start.subtract(entity.position()));
                double drop = landingDrop(level, entity, body, 1.76);
                if (drop > -1.76 && level.noCollision(entity, body.move(0, drop, 0))) return start.add(0, drop, 0);
            }
        }
        return null;
    }

    private static double landingDrop(Level level, Entity entity, AABB body, double drop) {
        AABB path = body.expandTowards(0, -drop, 0);
        if (!loaded(level, path)) return -drop;
        return Shapes.collide(Direction.Axis.Y, body, level.getBlockCollisions(entity, path), -drop);
    }

    private static boolean loaded(Level level, AABB box) {
        return level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ));
    }

    public Vec3 direction(boolean entering) {
        int sign = entering ? outsideSign : insideSign;
        return xNormal(entering) ? new Vec3(sign, 0, 0) : new Vec3(0, 0, sign);
    }

    public double distance(Vec3 point, boolean entering) {
        Vec3 center = origin(entering);
        return -(xNormal(entering) ? point.x - center.x : point.z - center.z) * (entering ? outsideSign : insideSign);
    }

    public boolean crosses(Vec3 beforeFeet, Vec3 afterFeet, double bodyWidth, double bodyHeight, boolean entering) {
        if (!finite(beforeFeet) || !finite(afterFeet)) return false;
        double before = distance(beforeFeet, entering);
        double after = distance(afterFeet, entering);
        if (before <= 0 || after > 0 || before - after > 1.5) return false;
        Vec3 atPlane = beforeFeet.lerp(afterFeet, before / (before - after));
        Vec3 center = origin(entering);
        return Math.abs(lateralOffset(atPlane, center, entering)) + bodyWidth * .5 <= width * .5 + 1e-6
                && atPlane.y >= center.y - halfHeight() - .625
                && atPlane.y + bodyHeight <= center.y + halfHeight() + .625;
    }

    public static boolean finite(Vec3 pos) {
        return Double.isFinite(pos.x) && Double.isFinite(pos.y) && Double.isFinite(pos.z);
    }
}
