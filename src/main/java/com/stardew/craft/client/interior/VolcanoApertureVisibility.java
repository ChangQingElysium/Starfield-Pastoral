package com.stardew.craft.client.interior;

import com.stardew.craft.interior.door.DoorConnection;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A full opaque slice between the eye and all four corners proves the mouth is hidden.
 * Partial blocks and slivers of visible sky always keep the destination render alive. */
final class VolcanoApertureVisibility {
    private Vec3 eye;
    private Vec3 center;
    private long tick;
    private boolean hidden;

    boolean hidden(ClientLevel level, Vec3 camera, DoorConnection link, boolean entering) {
        var aperture = link.origin(entering);
        if (camera.equals(eye) && aperture.equals(center) && tick == level.getGameTime()) return hidden;
        eye = camera;
        center = aperture;
        tick = level.getGameTime();
        double dz = aperture.z - eye.z;
        int step = dz > 0 ? 1 : -1;
        var pos = new BlockPos.MutableBlockPos();
        // Only inspect complete intervening voxel slices, never the eye or the portal's own blocks.
        for (int z = Mth.floor(eye.z) + step; z != Mth.floor(aperture.z) && (z + .5 - eye.z) / dz < 1; z += step) {
            double t = (z + .5 - eye.z) / dz;
            double x = Mth.lerp(t, eye.x, aperture.x);
            double y = Mth.lerp(t, eye.y, aperture.y);
            double w = link.width() * .5 * t;
            double h = link.halfHeight() * t;
            if (covered(level, pos, z, Mth.floor(x-w), Mth.floor(x+w), Mth.floor(y-h), Mth.floor(y+h))) {
                hidden = true;
                return true;
            }
        }
        hidden = false;
        return false;
    }

    private static boolean covered(ClientLevel level, BlockPos.MutableBlockPos pos, int z,
                                   int left, int right, int bottom, int top) {
        for (int x = left; x <= right; x++) {
            for (int y = bottom; y <= top; y++) {
                pos.set(x, y, z);
                if (!level.getBlockState(pos).isSolidRender(level, pos)) return false;
            }
        }
        return true;
    }
}
