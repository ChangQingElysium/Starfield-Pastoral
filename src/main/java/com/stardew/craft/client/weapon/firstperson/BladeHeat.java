package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.PixelGrid;
import com.stardew.craft.client.weapon.glow.SoftFx;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The katana heating in the hand, at the grain of its own sprite: every texel of the steel from
 * the grip up to {@code front} is recoloured from maroon through orange to white by heat, its
 * darker stripes a few steps cooler, with molten veins flowing toward the tip and a white-hot rim at the
 * leading edge while it climbs. Low heat comes in dithered. The overlay lies on both faces of
 * the item; a row of soft blooms under it is the light.
 */
final class BladeHeat {
    private static final int SPAN = 9;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    /** Just off the generated item's faces, which sit at ±1/32. */
    private static final float FACE = 1 / 32f + 0.002f;

    @Nullable private static TextureAtlasSprite sprite;
    @Nullable private static PixelCanvas canvas;
    /** Each steel texel's brightness, 0 darkest to 1 lightest; negative where it is clear or not steel. */
    private static float[] luma = new float[0];
    private static long painted = Long.MIN_VALUE;

    private BladeHeat() {}

    /**
     * {@code item}: the katana's transform as drawn; {@code hot}: 0 cold to 1 white;
     * {@code nowMs}: the clock the veins flow by.
     */
    static void render(PoseStack pose, MultiBufferSource buffers, Matrix4f item, BladeRig.Anchors anchors,
            TextureAtlasSprite icon, float front, float hot, double nowMs) {
        Matrix4f m = pose.last().pose();
        Vector3f grip = BladeRig.point(item, anchors.grip()), tip = BladeRig.point(item, anchors.tip());
        int bloom = SoftFx.ramp(hot, 0x8A1A10, 0xE0441A, 0xFF8A2E, 0xFFC878);
        Vector3f right = ViewBasis.right(), up = ViewBasis.up();
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add(true));
        for (int i = 0; i < SPAN; i++) {
            float s = (i + 0.5f) / SPAN * front;
            Vector3f p = new Vector3f(grip).lerp(tip, s);
            SoftFx.billboard(glow, m, p, right, up, 0.07f + 0.03f * s, 0, bloom, 0.32f * hot);
        }
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(SoftFx.Sprite.GLOW.add(true));

        if (!prepare(icon)) return;
        int frame = (int) Math.floor(nowMs / 20);
        long key = (long) frame << 20 ^ (long) Math.round(front * 255) << 8 ^ Math.round(hot * 255);
        if (key != painted) {
            painted = key;
            paint(anchors, front, hot, frame * 20);
            canvas.upload();
        }
        pose.pushPose();
        pose.mulPoseMatrix(item);
        Matrix4f onItem = pose.last().pose();
        Vector3f halfU = new Vector3f(0.5f, 0, 0), halfV = new Vector3f(0, -0.5f, 0);
        canvas.quad(buffers, onItem, new Vector3f(0, 0, FACE), halfU, halfV, 1);
        canvas.quad(buffers, onItem, new Vector3f(0, 0, -FACE), halfU, halfV, 1);
        pose.popPose();
    }

    /** Reads the sprite's texels the first time it is seen. */
    private static boolean prepare(TextureAtlasSprite icon) {
        if (icon == sprite && canvas != null) return true;
        var contents = icon.contents();
        NativeImage image = contents.getOriginalImage();
        int w = contents.width(), h = contents.height();
        if (image == null || w <= 0 || h <= 0 || w > 256 || h > 256) return false;
        if (canvas != null) canvas.release();
        canvas = PixelCanvas.obtain(w, h);
        luma = new float[w * h];
        float lo = 1, hi = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);
                int alpha = abgr >>> 24, r = abgr & 0xFF, g = abgr >> 8 & 0xFF, b = abgr >> 16 & 0xFF;
                // The steel is the red of the sprite; the grey guard and hilt keep their own colours.
                float l = alpha < 128 || r <= b + 20 ? -1 : (0.299f * r + 0.587f * g + 0.114f * b) / 255;
                luma[y * w + x] = l;
                if (l >= 0) {
                    lo = Math.min(lo, l);
                    hi = Math.max(hi, l);
                }
            }
        }
        // Spread over the steel's own range, so its stripes stay apart once heated.
        for (int i = 0; i < luma.length; i++) {
            if (luma[i] >= 0) luma[i] = (luma[i] - lo) / Math.max(1.0E-3f, hi - lo);
        }
        sprite = icon;
        painted = Long.MIN_VALUE;
        return true;
    }

    private static void paint(BladeRig.Anchors anchors, float front, float hot, int t) {
        PixelGrid g = canvas.grid;
        g.clear();
        float gx = anchors.grip().x, gy = anchors.grip().y;
        float bx = anchors.tip().x - gx, by = anchors.tip().y - gy, len2 = bx * bx + by * by;
        if (len2 < 1.0E-6f) return;
        double cover = Math.min(1, hot * 5), base = (1 - hot) * 6.5;
        for (int y = 0; y < g.h; y++) {
            for (int x = 0; x < g.w; x++) {
                float l = luma[y * g.w + x];
                if (l < 0) continue;
                float px = (x + 0.5f) / g.w - 0.5f - gx, py = 0.5f - (y + 0.5f) / g.h - gy;
                float s = (px * bx + py * by) / len2, across = (px * by - py * bx) / (float) Math.sqrt(len2);
                // The heat climbs from just above the grip.
                if (s < 0.04f || s > front) continue;
                if (BAYER[(y & 3) * 4 + (x & 3)] >= 16 * cover) continue;
                double idx = base + (1 - l) * 3;
                float vein = vnoise(s * 9 - t / 70f, across * 40, 5);
                if (vein > 0.62f) idx -= 1.5;
                else if (vein < 0.3f) idx += 1;
                if (front < 1 && s > front - 0.07f) idx = Math.min(idx, 1);
                g.set(x, y, (int) Math.max(0, Math.min(9, Math.round(idx))));
            }
        }
    }
}
