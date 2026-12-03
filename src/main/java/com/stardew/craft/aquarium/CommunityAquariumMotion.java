package com.stardew.craft.aquarium;

import net.minecraft.world.phys.AABB;
import java.util.List;

/** Authored tank coordinates. Clearance includes the rotated body and fixed rocks/plants. */
public final class CommunityAquariumMotion {
    private static final List<AABB> FIXED = List.of(
            new AABB(68,8,18,76,21,25), new AABB(8,8,19,20,14,26), new AABB(8,14,21,16,18,26),
            new AABB(79,8,8,83,11,12), new AABB(31,8,8,35,10,12), new AABB(9,8,10,12,10,13),
            new AABB(81,8,22.8,87,19,23.2), new AABB(52,8,11.8,65,18,12.2), new AABB(58.8,8,9,59.2,17,16),
            new AABB(28,8,19.8,34,17,20.2), new AABB(30.8,8,18,31.2,16,23), new AABB(16,24,23,21,32,28));
    private CommunityAquariumMotion() {}
    public static boolean clear(AABB body) {
        return body.minX >= 6 && body.maxX <= 90 && body.minY >= 8 && body.maxY <= 28
                && body.minZ >= 5 && body.maxZ <= 27 && FIXED.stream().noneMatch(body::intersects);
    }
    public static AquariumMotion.Pose sample(String movement, int slot, long seed, double seconds, double width, double height, double depth) {
        boolean ground = slot >= 5;
        double phase = Math.floorMod(seed + slot * 719L, 6283) / 1000.0;
        double t = seconds * .16 + phase;
        float yaw = ground ? 0 : (float) (90 - 90 * Math.tanh(Math.sin(t) * 4));
        double a = Math.toRadians(yaw);
        double hx = (Math.abs(Math.cos(a)) * width + Math.abs(Math.sin(a)) * depth) / 2;
        double hz = (Math.abs(Math.sin(a)) * width + Math.abs(Math.cos(a)) * depth) / 2;
        double hy = height / 2;
        double x = ground ? new double[]{23,40,48,71,85}[slot - 5] : 48 + Math.cos(t) * (38 - hx);
        double z = ground ? new double[]{13.5,18,20,12.5,17}[slot - 5] : 15 + Math.sin(t * .7) * (7 - hz);
        double y = ground ? 8 + hy : 25;
        if (ground && movement.equals("frog")) {
            double hop = (seconds + phase) % 8;
            if (hop < .8) y += 1.8 * Math.sin(hop / .8 * Math.PI);
        }
        AABB body = new AABB(x-hx,y-hy,z-hz,x+hx,y+hy,z+hz);
        if (!clear(body)) {
            // Small deterministic search is only needed for floor creatures close to built-in decorations.
            double distance = Double.POSITIVE_INFINITY, bestX = x, bestZ = z;
            for (int cx = 11; cx <= 85; cx += 2) for (int cz = 10; cz <= 22; cz += 2) {
                AABB candidate = new AABB(cx-hx,y-hy,cz-hz,cx+hx,y+hy,cz+hz);
                double d = (cx-x)*(cx-x)+(cz-z)*(cz-z);
                if (d < distance && clear(candidate)) { distance=d; bestX=cx; bestZ=cz; }
            }
            x=bestX; z=bestZ;
        }
        return new AquariumMotion.Pose(x,y,z,yaw,0);
    }
}
