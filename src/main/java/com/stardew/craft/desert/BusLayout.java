package com.stardew.craft.desert;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Native bus coordinates are sixteenths. At both stops the nose faces west and the doors face south. */
public final class BusLayout {
    public static final BlockPos TOWN = new BlockPos(-60, 64, -65);
    public static final BlockPos DESERT = new BlockPos(-224, 64, -180);
    public static final int ORIGIN = 80;
    public static final int WIDTH_CENTER = 40;

    private BusLayout() {}

    public static Vec3 world(BlockPos stop, double x, double y, double z) {
        return new Vec3(stop.getX() + (x - ORIGIN) / 16, stop.getY() + y / 16,
                stop.getZ() + .5 + (z - WIDTH_CENTER) / 16);
    }

    public static Vec3 curb(BlockPos stop) {
        return world(stop, 35, 0, 82);
    }

    public static Vec3[] steps(BlockPos stop) {
        return new Vec3[]{curb(stop), world(stop, 35, 0, 67), world(stop, 35, 9, 58.5),
                world(stop, 35, 13, 53.5), world(stop, 35, 17, 48.5), world(stop, 35, 18, 32)};
    }
}
