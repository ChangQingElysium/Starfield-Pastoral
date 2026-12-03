package com.stardew.craft.client.interior;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Pixel-aligned sub-frustum: keep native pixel density without shading a whole second screen. */
record TownDoorViewArea(int x, int y, int width, int height, int screenWidth, int screenHeight) {
    private static final int TILE = 128;
    private static final int MARGIN = 32;

    static TownDoorViewArea full(int width, int height) {
        return new TownDoorViewArea(0, 0, width, height, width, height);
    }

    static TownDoorViewArea project(Vec3 center, double doorWidth, Matrix4f view, Matrix4f projection,
                                    int width, int height) {
        return project(center, new Vec3(doorWidth * .5, 0, 0), 1, view, projection, width, height);
    }

    static TownDoorViewArea project(Vec3 center, Vec3 halfSpan, double halfHeight, Matrix4f view,
                                    Matrix4f projection, int width, int height) {
        Matrix4f transform = new Matrix4f(projection).mul(view);
        float minX = width, minY = height, maxX = 0, maxY = 0;
        for (int side = -1; side <= 1; side += 2) for (int top = -1; top <= 1; top += 2) {
            Vector4f point = transform.transform(new Vector4f((float) (center.x + side * halfSpan.x),
                    (float) (center.y + top * halfHeight), (float) (center.z + side * halfSpan.z), 1));
            // Near-plane crossings need the original frustum; do not divide by a tiny/negative W.
            if (!point.isFinite() || point.w <= .1f || point.z < -point.w) return full(width, height);
            float px = (point.x / point.w + 1) * .5f * width;
            float py = (point.y / point.w + 1) * .5f * height;
            minX = Math.min(minX, px); maxX = Math.max(maxX, px);
            minY = Math.min(minY, py); maxY = Math.max(maxY, py);
        }
        int left = Math.max(0, (int) Math.floor((minX - MARGIN) / TILE) * TILE);
        int bottom = Math.max(0, (int) Math.floor((minY - MARGIN) / TILE) * TILE);
        int right = Math.min(width, (int) Math.ceil((maxX + MARGIN) / TILE) * TILE);
        int upper = Math.min(height, (int) Math.ceil((maxY + MARGIN) / TILE) * TILE);
        if (right <= left || upper <= bottom) return full(width, height);
        return new TownDoorViewArea(left, bottom, right - left, upper - bottom, width, height);
    }

    Matrix4f projection(Matrix4f original) {
        // Only X/Y change. NDC depth and the world-space camera remain identical.
        return new Matrix4f().m00((float) screenWidth / width).m11((float) screenHeight / height)
                .m30((float) (screenWidth - 2 * x - width) / width)
                .m31((float) (screenHeight - 2 * y - height) / height).mul(original);
    }
}
