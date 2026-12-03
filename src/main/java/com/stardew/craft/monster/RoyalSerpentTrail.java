package com.stardew.craft.monster;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Samples the route already swept by the head, so links follow corners in three dimensions. */
public final class RoyalSerpentTrail {
    public static final int MAX_SEGMENTS = 18;
    private static final int MAX_POINTS = 512;
    private static final double SPACING = 1.0;
    private static final double MIN_STEP = .04;
    private static final double MAX_STEP = 2.0;
    private static final double PACK_SCALE = 128;
    private final ArrayDeque<Vec3> path = new ArrayDeque<>();

    public static int rollSegments(RandomSource random) {
        int segments = random.nextInt(3, 7);
        if (random.nextDouble() < .1) return random.nextInt(5, 10);
        return random.nextDouble() < .01 ? segments * 3 : segments;
    }

    public void advance(Vec3 head) {
        Vec3 latest = path.peekFirst();
        if (latest != null) {
            double moved = latest.distanceToSqr(head);
            if (moved < MIN_STEP * MIN_STEP) return;
            if (moved > MAX_STEP * MAX_STEP) path.clear();
        }
        path.addFirst(head);
        if (path.size() > MAX_POINTS) path.removeLast();
    }

    /** Each link extends from the spawn point once the head has traveled far enough. */
    public List<Vec3> segments(Vec3 head, int count) {
        int limit = com.stardew.craft.port.PortJava.clamp(count, 0, MAX_SEGMENTS);
        if (limit == 0) return List.of();
        var result = new ArrayList<Vec3>(limit);
        Vec3 from = head;
        double passed = 0;
        double target = SPACING;
        for (Vec3 point : path) {
            double distance = from.distanceTo(point);
            if (distance == 0) continue;
            double end = passed + distance;
            while (target <= end && result.size() < limit) {
                result.add(from.lerp(point, (target - passed) / distance));
                target += SPACING;
            }
            if (result.size() == limit) break;
            passed = end;
            from = point;
        }
        return result;
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLongArray("Path", pack(path));
        return tag;
    }

    public void load(CompoundTag tag) {
        path.clear();
        for (Vec3 point : unpack(tag.getLongArray("Path"), MAX_POINTS)) path.addLast(point);
    }

    public static long[] pack(Collection<Vec3> points) {
        var packed = new long[points.size() * 3];
        int index = 0;
        for (Vec3 point : points) {
            packed[index++] = Math.round(point.x * PACK_SCALE);
            packed[index++] = Math.round(point.y * PACK_SCALE);
            packed[index++] = Math.round(point.z * PACK_SCALE);
        }
        return packed;
    }

    public static List<Vec3> unpack(long[] packed, int limit) {
        int size = com.stardew.craft.port.PortJava.clamp(limit, 0, packed.length / 3);
        var points = new ArrayList<Vec3>(size);
        for (int i = 0; i < size; i++) {
            int index = i * 3;
            points.add(new Vec3(packed[index] / PACK_SCALE, packed[index + 1] / PACK_SCALE,
                    packed[index + 2] / PACK_SCALE));
        }
        return points;
    }

    /** Body packets carry one world-space anchor and one packed local offset per remaining link. */
    public static long[] packRelative(List<Vec3> points) {
        if (points.isEmpty()) return new long[0];
        var packed = new long[points.size() + 2];
        Vec3 anchor = com.stardew.craft.port.PortJava.getFirst(points);
        packed[0] = Math.round(anchor.x * PACK_SCALE);
        packed[1] = Math.round(anchor.y * PACK_SCALE);
        packed[2] = Math.round(anchor.z * PACK_SCALE);
        for (int index = 1; index < points.size(); index++) {
            Vec3 offset = points.get(index);
            long x = Math.round(offset.x * PACK_SCALE) - packed[0];
            long y = Math.round(offset.y * PACK_SCALE) - packed[1];
            long z = Math.round(offset.z * PACK_SCALE) - packed[2];
            packed[index + 2] = (x & 0xffff) << 32 | (y & 0xffff) << 16 | (z & 0xffff);
        }
        return packed;
    }

    public static List<Vec3> unpackRelative(long[] packed) {
        if (packed.length < 3) return List.of();
        int count = Math.min(packed.length - 2, MAX_SEGMENTS);
        var points = new ArrayList<Vec3>(count);
        for (int index = 0; index < count; index++) {
            long offset = index == 0 ? 0 : packed[index + 2];
            points.add(new Vec3((packed[0] + (short)(offset >> 32)) / PACK_SCALE,
                    (packed[1] + (short)(offset >> 16)) / PACK_SCALE, (packed[2] + (short)offset) / PACK_SCALE));
        }
        return points;
    }
}
