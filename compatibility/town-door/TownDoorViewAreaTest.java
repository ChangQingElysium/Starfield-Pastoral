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
        for (double z : new double[]{-.01, 0}) {
            var area = TownDoorViewArea.project(new Vec3(0, 0, z), 2,
                    new Matrix4f(), projection, 853, 481);
            assertEquals(TownDoorViewArea.full(853, 481), area);
            assertEquals(projection, area.projection(projection));
        }
    }

    @Test void diagonalOnlyAndFullMatrixPacksAgreeAcrossTheScreen() {
        for (int width : new int[]{1920, 2419}) {
            int height = width == 1920 ? 1080 : 1339;
            var projection = new Matrix4f().perspective(1.2f, (float) width / height, .05f, 512);
            for (int x = -9; x <= 9; x++) for (int y = -5; y <= 5; y++) {
                var center = new Vec3(x, y, -8);
                var area = TownDoorViewArea.project(center, 2, new Matrix4f(), projection, width, height);
                assertNotNull(area);
                var crop = area.projection(projection);
                // Common pack fast path omits the off-axis terms of the projection.
                var clip = new Vector4f(crop.m00() * x, crop.m11() * y,
                        -8 * crop.m22() + crop.m32(), -8 * crop.m23());
                assertTrue(clip.equals(crop.transform(new Vector4f(x, y, -8, 1)), 1e-5f));
                var outer = projection.transform(new Vector4f(x, y, -8, 1));
                assertEquals((outer.x / outer.w + 1) * width / 2,
                        area.x() + (clip.x / clip.w + 1) * area.width() / 2, .001f);
                assertEquals((outer.y / outer.w + 1) * height / 2,
                        area.y() + (clip.y / clip.w + 1) * area.height() / 2, .001f);
            }
        }
    }

    @Test void uncullableShaderFrustumStillSkipsInvisibleDoorsAndKeepsCrossings() {
        var projection = new Matrix4f().perspective(1.2f, 1.7f, .05f, 128);
        for (Vec3 center : new Vec3[]{new Vec3(0, 0, .01), new Vec3(8, 0, -4),
                new Vec3(-8, 0, -4), new Vec3(0, 6, -4), new Vec3(0, -6, -4)}) {
            assertNull(TownDoorViewArea.project(center, 2, new Matrix4f(), projection, 853, 481));
        }
        assertEquals(TownDoorViewArea.full(853, 481), TownDoorViewArea.project(
                new Vec3(.1, 0, -.25), new Vec3(0, 0, 1), 1, new Matrix4f(), projection, 853, 481));
    }

    @Test void unstableCropDoesNotReallocateOrLosePixelsAndSettledViewShrinks() {
        var history = new TownDoorViewArea.History();
        var small = new TownDoorViewArea(640, 384, 640, 312, 1920, 1080);
        var wide = new TownDoorViewArea(512, 384, 896, 312, 1920, 1080);
        assertEquals(small, history.fit(small));
        for (int frame = 0; frame < 600; frame++) {
            assertEquals(wide, history.fit(frame % 2 == 0 ? wide : small));
        }
        for (int frame = 0; frame < 60; frame++) history.fit(small);
        assertEquals(small, history.current());
        assertEquals(TownDoorViewArea.full(1920, 1080), history.fit(TownDoorViewArea.full(1920, 1080)));
        for (int frame = 0; frame < 60; frame++) history.fit(frame % 2 == 0 ? wide : small);
        assertEquals(wide, history.current());
        assertEquals(TownDoorViewArea.full(853, 481), history.fit(TownDoorViewArea.full(853, 481)));
    }

    @Test void walkingAcrossATileBoundaryDoesNotKeepRebuildingHistoryBuffers() {
        var history = new TownDoorViewArea.History();
        var projection = new Matrix4f().perspective(1.2f, 1920f / 1080, .05f, 512);
        int resizes = 0;
        for (int i = 0; i < 600; i++) {
            var center = new Vec3(1 + .15 * Math.sin(.14 * i), .33 + .06 * Math.cos(.14 * i), -8);
            var needed = TownDoorViewArea.project(center, 2, new Matrix4f(), projection, 1920, 1080);
            var previous = history.current();
            var actual = history.fit(needed);
            if (previous != null && !actual.equals(previous)) resizes++;
            assertTrue(actual.x() <= needed.x() && actual.y() <= needed.y());
            assertTrue(actual.width() * actual.height() < 1920 * 1080 / 6);
        }
        assertTrue(resizes <= 2, "Unstable target: " + resizes);
    }
}
