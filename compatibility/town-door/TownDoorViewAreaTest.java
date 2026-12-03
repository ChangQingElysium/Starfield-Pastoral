package com.stardew.craft.client.interior;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TownDoorViewAreaTest {
    @Test void croppedFrustumPreservesScreenPixelsAndDepthAtOddFramebufferSizes() {
        int width = 2419, height = 1339;
        Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70),
                (float) width / height, .05f, 512);
        Vec3 center = new Vec3(2, .3, -12);
        var area = TownDoorViewArea.project(center, 2, new Matrix4f(), projection, width, height);
        assertTrue(area.width() * area.height() < width * height / 3);
        Matrix4f cropped = area.projection(projection);
        for (float x : new float[]{1, 2, 3}) for (float y : new float[]{-.7f, .3f, 1.3f}) {
            var before = projection.transform(new Vector4f(x, y, -12, 1));
            var after = cropped.transform(new Vector4f(x, y, -12, 1));
            float px = (before.x / before.w + 1) * width / 2;
            float py = (before.y / before.w + 1) * height / 2;
            assertEquals(px, area.x() + (after.x / after.w + 1) * area.width() / 2, .001f);
            assertEquals(py, area.y() + (after.y / after.w + 1) * area.height() / 2, .001f);
            assertEquals(before.z / before.w, after.z / after.w, 1e-6f);
            assertTrue(px >= area.x() && px < area.x() + area.width());
            assertTrue(py >= area.y() && py < area.y() + area.height());
        }
    }

    @Test void crossingTheCameraPlaneKeepsTheOriginalProjection() {
        Matrix4f projection = new Matrix4f().perspective(1.2f, 1.7f, .05f, 128);
        for (double z : new double[]{-.01, 0, .01}) {
            var area = TownDoorViewArea.project(new Vec3(0, 0, z), 2,
                    new Matrix4f(), projection, 853, 481);
            assertEquals(TownDoorViewArea.full(853, 481), area);
            assertEquals(projection, area.projection(projection));
        }
    }
}
