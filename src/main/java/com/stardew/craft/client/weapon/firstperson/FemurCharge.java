package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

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
 * The femur lighting up while its slam charges. At 333, 666 and 1000 ms it steps up a tier, each
 * time a white band running from the grip to the end in 90 ms; then the bone stays at that tier:
 * the outline brightens, then the greys too with a few white glints winking and a soft light along
 * it; full charge turns it near white and flashes a four-point star at its end, and after the
 * slam it steps back down within 400 ms. The changed texels are drawn over both faces of the item.
 *
 * <p>Mirrors {@code femurCharge}, {@code paintChargeSprite} and {@code paintChargeStar} in
 * {@code build/work/weapon-vfx-craft/preview/femur_paint.js}.
 */
final class FemurCharge {
    static final float CHARGE = 1000;
    private static final float FACE = 1 / 32f + 0.002f;
    /** Per tier, the bone-palette index each sprite colour turns to; -1 keeps it. */
    private static final int[][] TIER = {
            {-1, -1, -1, -1, -1, -1, -1, -1, -1},
            {-1, -1, -1, -1, -1, -1, -1, 6, -1},
            {-1, -1, -1, 2, -1, 4, -1, 5, -1},
            {-1, 0, -1, 1, -1, 2, -1, 4, -1}};
    private static final PixelGrid STAR = new PixelGrid(64, 64, 9);

    @Nullable private static TextureAtlasSprite sprite;
    @Nullable private static PixelCanvas canvas, star;
    /** Each texel's bone-palette index, -1 where clear, -2 where its colour is not the bone's. */
    private static int[] source = new int[0];
    private static long painted = Long.MIN_VALUE;

    private FemurCharge() {}

    static int tier(float t) {
        return t < CHARGE / 3 ? 0 : t < CHARGE * 2 / 3 ? 1 : t < CHARGE ? 2 : t < CHARGE + 120 ? 3
                : t < CHARGE + 220 ? 2 : t < CHARGE + 400 ? 1 : 0;
    }

    /** How far the band of the latest step has run, 0 to 1, or -1. */
    static float pulse(float t) {
        float[] starts = {CHARGE / 3, CHARGE * 2 / 3, CHARGE};
        for (int i = starts.length - 1; i >= 0; i--) {
            if (t >= starts[i] && t < starts[i] + 90) return (t - starts[i]) / 90;
        }
        return -1;
    }

    static float glow(float t) {
        return t < CHARGE ? new float[] {0, 0.22f, 0.38f}[tier(t)] : Math.max(0, 0.55f * (1 - (t - CHARGE) / 300));
    }

    /**
     * Draws the charge {@code t} ms into the slam clip. {@code item}: the bone as drawn;
     * {@code starAt}: where its end was at full charge, in the same space.
     */
    static void render(PoseStack pose, MultiBufferSource buffers, Matrix4f item, BladeRig.Anchors anchors,
            TextureAtlasSprite icon, float t, Vector3f starAt) {
        if (t < 0 || t >= CHARGE + 400) return;
        Matrix4f m = pose.last().pose();
        Vector3f right = ViewBasis.right(), up = ViewBasis.up();
        var glowOut = buffers.getBuffer(SoftFx.Sprite.GLOW.add(true));
        float g = glow(t);
        if (g > 0) {
            Vector3f grip = BladeRig.point(item, anchors.grip()), tip = BladeRig.point(item, anchors.tip());
            for (int i = 0; i < 6; i++) {
                float q = 0.35f + (i + 0.5f) / 6 * 0.65f;
                SoftFx.billboard(glowOut, m, new Vector3f(grip).lerp(tip, q), right, up, 0.08f + 0.03f * q, 0, 0xDCE0F2, g);
            }
        }
        float age = t - CHARGE;
        if (age >= 0 && age < 80) SoftFx.billboard(glowOut, m, starAt, right, up, 0.35f, 0, 0xF4F4FF, 1 - age / 80);
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(SoftFx.Sprite.GLOW.add(true));

        if (age >= 0 && age < 80) {
            if (star == null) star = PixelCanvas.obtain(64, 64);
            int frame = (int) Math.floor(age / 20);
            if (star.frame != frame) {
                star.frame = frame;
                STAR.clear();
                paintStar(STAR, frame);
                star.upload(STAR, BonePixels.PAL);
            }
            float half = 64 / PixelCanvas.TEXELS_PER_BLOCK / 2 * 0.22f;
            star.quad(buffers, m, starAt, right.mul(half, new Vector3f()), up.mul(-half, new Vector3f()), 1);
        }

        if (!prepare(icon)) return;
        int frame = (int) Math.floor(t / 20);
        long key = frame;
        if (key != painted) {
            painted = key;
            paint(t);
            canvas.upload(canvas.grid, BonePixels.PAL);
        }
        pose.pushPose();
        pose.mulPoseMatrix(item);
        Matrix4f onItem = pose.last().pose();
        Vector3f halfU = new Vector3f(0.5f, 0, 0), halfV = new Vector3f(0, -0.5f, 0);
        canvas.quad(buffers, onItem, new Vector3f(0, 0, FACE), halfU, halfV, 1);
        canvas.quad(buffers, onItem, new Vector3f(0, 0, -FACE), halfU, halfV, 1);
        pose.popPose();
    }

    /** Frame {@code i} (20 ms each) of the star: four thin spikes, gone in 80 ms. */
    static void paintStar(PixelGrid g, int i) {
        double len = new double[] {9, 13, 12, 8}[i], w = new double[] {2.6, 2, 1.4, 1}[i];
        double from = new double[] {0, 0, 3, 5}[i];
        int sh = i < 2 ? 0 : 1;
        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            com.stardew.craft.client.weapon.glow.FemurHitBurst.spike(g, d[0], d[1], len * (d[1] != 0 ? 1.15 : 1), w, from, sh);
        }
        if (i < 2) {
            for (int[] d : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                com.stardew.craft.client.weapon.glow.FemurHitBurst.spike(g, d[0] * 0.7071, d[1] * 0.7071, 5, 1.4, 0, 1);
            }
        }
    }

    /** Only the texels the charge changes, so the lit item shows through the rest. */
    private static void paint(float t) {
        PixelGrid g = canvas.grid;
        g.clear();
        int tier = tier(t);
        float pulse = pulse(t);
        int w = g.w, h = g.h;
        int[] map = TIER[tier];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int src = source[y * w + x];
                if (src < 0) continue;
                int idx = map[src] >= 0 ? map[src] : src;
                if (tier >= 1 && tier < 3 && h32(x, y, (int) Math.floor(t / 60)) < (tier == 1 ? 0.025f : 0.06f)) idx = 0;
                if (pulse >= 0) {
                    float s = (x + (h - 1 - y)) / (float) (w + h - 2), d = Math.abs(s - pulse * 1.15f + 0.07f);
                    if (d < 0.06f) idx = 0;
                    else if (d < 0.1f && idx != 0 && TIER[3][idx] >= 0) idx = TIER[3][idx];
                }
                if (idx != src) g.set(x, y, idx);
            }
        }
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
        source = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = image.getPixelRGBA(x, y);
                int rgb = (abgr & 0xFF) << 16 | (abgr & 0xFF00) | (abgr >> 16 & 0xFF);
                int idx = -2;
                if (abgr >>> 24 < 128) idx = -1;
                else for (int i = 0; i < BonePixels.PAL.length; i++) if (BonePixels.PAL[i] == rgb) idx = i;
                source[y * w + x] = idx;
            }
        }
        sprite = icon;
        painted = Long.MIN_VALUE;
        return true;
    }
}
