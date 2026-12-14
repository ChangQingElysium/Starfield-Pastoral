package com.stardew.craft.client.interior;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import javax.annotation.Nullable;

/** Native-pixel, symmetric sub-frustum. Many packs project with only the diagonal and last column. */
record TownDoorViewArea(int x, int y, int width, int height, int screenWidth, int screenHeight) {
    private static final int MARGIN = 32;

    static TownDoorViewArea full(int width, int height) {
        return centered(0, 0, width, height);
    }

    private static TownDoorViewArea centered(int x, int y, int width, int height) {
        return new TownDoorViewArea(x, y, width - 2 * x, height - 2 * y, width, height);
    }

    @Nullable
    static TownDoorViewArea project(Vec3 center, double doorWidth, Matrix4f view, Matrix4f projection,
                                    int width, int height) {
        return project(center, new Vec3(doorWidth * .5, 0, 0), 1, view, projection, width, height);
    }

    /** Null only when the entire quad lies beyond a common screen edge or behind the eye. */
    @Nullable
    static TownDoorViewArea project(Vec3 center, Vec3 halfSpan, double halfHeight, Matrix4f view,
                                    Matrix4f projection, int width, int height) {
        Matrix4f transform = new Matrix4f(projection).mul(view);
        Vector4f point = new Vector4f();
        float extentX = 0, extentY = 0;
        int outside = 31;
        boolean near = false;
        for (int side = -1; side <= 1; side += 2) for (int top = -1; top <= 1; top += 2) {
            transform.transform(point.set((float) (center.x + side * halfSpan.x),
                    (float) (center.y + top * halfHeight), (float) (center.z + side * halfSpan.z), 1));
            if (!point.isFinite()) return full(width, height);
            // Some packs disable vanilla frustum culling. Test in homogeneous coordinates
            // before dividing, including portals straddling the camera during a crossing.
            outside &= (point.x < -point.w ? 1 : 0) | (point.x > point.w ? 2 : 0)
                    | (point.y < -point.w ? 4 : 0) | (point.y > point.w ? 8 : 0)
                    | (point.w < 0 ? 16 : 0);
            if (point.w <= .1f || point.z < -point.w) {
                near = true;
                continue;
            }
            extentX = Math.max(extentX, Math.abs(point.x / point.w));
            extentY = Math.max(extentY, Math.abs(point.y / point.w));
        }
        if (outside != 0) return null;
        if (near) return full(width, height);
        return centered(inset(width, extentX), inset(height, extentY), width, height);
    }

    private static int inset(int size, float extent) {
        // Keep the center pixel aligned even on odd framebuffers. Leave room for
        // downsampled post-processing without a percentage floor on large screens.
        int step = Math.max(32, size / 32);
        int available = Math.min((size - 256) / 2, (int) ((1 - extent) * size * .5f) - MARGIN);
        return Math.max(0, available / step) * step;
    }

    Matrix4f projection(Matrix4f original) {
        // An off-axis translation here would be ignored by diagonal-only vertex shaders,
        // displacing their geometry relative to the composite and the depth clip plane.
        return new Matrix4f().scaling((float) screenWidth / width, (float) screenHeight / height, 1).mul(original);
    }

    /** Keep the current Iris history targets during head bob and brief reversals of camera motion. */
    static final class History {
        private TownDoorViewArea current;
        private int pendingX, pendingY;
        private int smallerFrames;

        TownDoorViewArea current() {
            return current;
        }

        TownDoorViewArea fit(TownDoorViewArea needed) {
            if (current == null || current.screenWidth != needed.screenWidth || current.screenHeight != needed.screenHeight) {
                current = needed;
            } else if (needed.x < current.x || needed.y < current.y) {
                // Grow immediately without also shrinking the other axis.
                current = centered(Math.min(current.x, needed.x), Math.min(current.y, needed.y),
                        needed.screenWidth, needed.screenHeight);
            } else if (!current.equals(needed)) {
                // Size for the whole recent movement, even if bobbing crosses a tile
                // boundary. Waiting for identical rectangles can strand a full-size target.
                pendingX = smallerFrames == 0 ? needed.x : Math.min(pendingX, needed.x);
                pendingY = smallerFrames == 0 ? needed.y : Math.min(pendingY, needed.y);
                if (++smallerFrames < 60) return current;
                current = centered(pendingX, pendingY, needed.screenWidth, needed.screenHeight);
            }
            smallerFrames = 0;
            return current;
        }
    }
}
