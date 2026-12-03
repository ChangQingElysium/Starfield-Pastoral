package com.stardew.craft.gingerisland;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Footpath from the south-shore landing to the plane of the existing treehouse door. */
public final class LeoTreehouseTrail {
    public static final double JUMP_SECONDS = 1.16;
    public static final double START_SECONDS = .2;
    private static final double START_STRIDE = 3.8 / 16;
    private static final Vec3[] PATH = {
            new Vec3(198.6,60,1881.9), new Vec3(200.15,60,1880.75),
            new Vec3(200.68,60.5,1880.38), new Vec3(201.12,60.5,1880.05),
            new Vec3(201.68,61,1879.76), new Vec3(204.5,61,1879.3),
            new Vec3(205.64,61,1878.6), new Vec3(206.13,61.5,1878.29),
            new Vec3(207.02,61.5,1877.75), new Vec3(207.2,62,1877.3),
            new Vec3(207.8,62,1875.1), new Vec3(208.02,62,1874.81),
            new Vec3(208.38,62.5,1874.28), new Vec3(208.75,62.5,1873.78),
            new Vec3(209.12,63,1873.28), new Vec3(209.6,63,1872.6),
            new Vec3(209.6,63,1869.3), new Vec3(211.6,63,1867.7),
            new Vec3(215.5,63,1866.5), new Vec3(217.4,63,1864.3),
            new Vec3(220.5,63,1861.5), new Vec3(220.5,63,1857.6),
            new Vec3(224.7,63,1857.5), new Vec3(226.5,63,1854.7),
            // Both stair flights face north. Begin lifting the leading foot before each riser.
            new Vec3(226.5,63,1851.80), new Vec3(226.5,71,1843.80),
            new Vec3(226.5,71,1838.80), new Vec3(226.5,75,1834.80),
            new Vec3(226.5,75,1827.6), new Vec3(226.5,75.125,1827.30),
            new Vec3(LeoTreehouseDoor.OUTSIDE.getX()+.5,75.125,LeoTreehouseDoor.OUTSIDE.getZ()+.5)
    };
    private static final double[] DISTANCES = new double[PATH.length];
    static {
        for (int i=1; i<PATH.length; i++)
            DISTANCES[i] = DISTANCES[i-1] + PATH[i-1].distanceTo(PATH[i]);
    }
    public static final double LENGTH = DISTANCES[DISTANCES.length-1];
    public static final double STRIDE = 1.25;
    private static final double SPEED = STRIDE / .4;
    public static final int END_TICK = (int)Math.ceil(20*(JUMP_SECONDS+START_SECONDS+(LENGTH-START_STRIDE)/SPEED));

    private LeoTreehouseTrail() {}

    public static double distance(double seconds) {
        double run = Math.max(0,seconds-JUMP_SECONDS);
        if (run < START_SECONDS) {
            double u = run / START_SECONDS;
            return (2.4*u+1.4)*u*u/16;
        }
        return Math.min(LENGTH,START_STRIDE+(run-START_SECONDS)*SPEED);
    }

    public static Vec3 at(double distance) {
        if (distance <= 0) return PATH[0];
        for (int i=1; i<PATH.length; i++) {
            if (distance <= DISTANCES[i])
                return PATH[i-1].lerp(PATH[i],(distance-DISTANCES[i-1])/(DISTANCES[i]-DISTANCES[i-1]));
        }
        return PATH[PATH.length-1];
    }

    public static float facing(double distance) {
        Vec3 forward = at(distance+.45).subtract(at(distance-.45));
        return (float)Math.toDegrees(Math.atan2(-forward.x,-forward.z));
    }

    public static Vec3 jump(double seconds) {
        return SouthShoreLeo.PEEK.lerp(PATH[0], Mth.clamp((seconds-.16)/.84,0,1));
    }
}
