package com.stardew.craft.fishing;

import net.minecraft.world.phys.Vec3;

/** The release beat and the floating end of the line, in the angler's look space. */
public final class FishingCastPose {
    public static final int RELEASE_TICKS = 7;
    public static final double RELEASE_TIME = RELEASE_TICKS / 20.0;
    public static final double FORWARD = .90;
    public static final double SIDE = .06;
    public static final double HEIGHT = -.045;
    public static final double FLOAT_HEIGHT = .14;

    private FishingCastPose() {}

    public static Vec3 release(Vec3 eye, float pitch, float yaw, boolean left) {
        var forward = Vec3.directionFromRotation(pitch, yaw);
        var right = Vec3.directionFromRotation(0, yaw + 90);
        return eye.add(forward.scale(FORWARD)).add(right.scale(left ? -SIDE : SIDE))
                .add(right.cross(forward).scale(HEIGHT));
    }
}
