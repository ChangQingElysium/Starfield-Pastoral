package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * Pixel painters of the dragontooth cutlass, in the colours of its sprite and with no outline:
 * bone white at the edge, the blade's purples within. Mirrors {@code fangPixel},
 * {@code breathPixel} and {@code fanPixel} in
 * {@code build/work/weapon-vfx-craft/preview/cutlass_paint.js}.
 */
public final class CutlassPixels {
    /** Bone white, pink white, then the sprite's purples down to deep violet. */
    public static final int[] PAL = {0xFFF4E2, 0xFFE2EC, 0xF6B4F2, 0xEC7FFF, 0xC88CF0, 0xB670E5, 0x9658CF, 0x7545B7,
            0x5A35A0};
    public static final int BREATH_ROWS = 11, WISP_ROWS = 5;
    private static final float[][] FANGS = {{0.13f, 1}, {0.3f, 0.8f}, {0.47f, 0.6f}};
    private static final float RAKE = 0.5f;

    private CutlassPixels() {}

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /**
     * Three thin fangs off the inner edge of the swing, raked back toward the tail: bone tips,
     * purple roots, a deep line on the shaded side. {@code bodyAt(a)}: depth of the blade band there.
     */
    private static float fang(float a, float dpx, float wFull, float len, DoubleUnaryOperator bodyAt) {
        float ca = (float) Math.cos(RAKE), sa = (float) Math.sin(RAKE);
        for (float[] f0 : FANGS) {
            float a0 = f0[0] * len, k = f0[1], l = wFull * 0.62f * k, hw = Math.max(1.1f, wFull * 0.13f * k);
            float root = (float) bodyAt.applyAsDouble(a0) - 1, du = a - a0, dv = dpx - root;
            float u = du * sa + dv * ca, v = du * ca - dv * sa;
            if (u < 0 || u > l) continue;
            float f = u / l, half = hw * (1 - f);
            if (Math.abs(v) > half + 0.25f) continue;
            if (v > half - 1 && f < 0.85f && half > 1.2f) return 7;
            return f < 0.3f ? 4 : f < 0.65f ? 2 : f < 0.9f ? 1 : 0;
        }
        return Float.NaN;
    }

    /**
     * The swing: a bone-white edge, a purple band with streaks along the path that splits toward
     * the tail, and three fangs hanging off its inner edge. The fangs go first, then the band
     * shrinks from within toward the edge, which breaks into dashes.
     */
    static float fang(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        float tau = t - pass, s = a / len, body = w * 0.62f;
        int sd = st.seed() * 97;
        float life = (80 + 60 * vnoise(a / 24, 1, 13 + sd) + (s < 0.3f ? 40 * (1 - s / 0.3f) : 0)) * st.life() * clear;
        float base;
        boolean tooth = false;
        float wFull = st.width() * 32 * (0.55f + 0.45f * h);
        if (dpx >= body) {
            float f = fang(a, dpx, wFull, len, x -> wAt.applyAsDouble(x) * 0.62);
            if (Float.isNaN(f)) return Float.NaN;
            tooth = true;
            base = f;
        } else {
            float d = dpx / body;
            if (dpx < 1) {
                base = 0;
                if (s > 0.5f && ((int) a) % 3 == 0) return Float.NaN;
                if (s > 0.55f) base = 1;
            } else if (dpx < 2) {
                base = s < 0.35f ? 1 : 2;
            } else {
                float streak = vnoise(a / 8, dpx / 0.6f, 3 + sd), bright = Math.max(0, 0.5f * (1 - s / 0.5f));
                if (d < bright) base = d < bright * 0.5f ? 1 : 2;
                else base = (d < 0.3f ? 3 : d < 0.65f ? 5 : 6) + (streak > 0.64f ? -1 : streak < 0.3f ? 1 : 0);
                if (s > 0.35f && d > 0.35f) {
                    float k = clamp((s - 0.35f) / 0.4f);
                    if (Math.abs(d - 0.55f) < 0.06f + 0.06f * k || (s > 0.5f && Math.abs(d - 0.8f) < 0.05f + 0.06f * k)) {
                        return Float.NaN;
                    }
                }
            }
            if (dpx >= 2) base += 1.4f * Math.max(0, s - 0.4f);
        }
        if (s < 0.1f && dpx < w * 0.5f) base = Math.min(base, 1);
        // A glint runs down the edge from head to tail.
        if (t > cut - 20 && t < cut + 110) {
            float g = len * (0.06f + 0.62f * clamp((t - cut + 20) / 130));
            if (Math.abs(a - g) < 2.5f && dpx < 2.5f) base = 0;
        }
        if (tau > life) {
            return tau < life + 40 && dpx < 2 && h32((int) a, sd) > 0.93f ? (tau < life + 20 ? 1 : 3) : Float.NaN;
        }
        float k = clamp((tau - 15) / (life - 15));
        if (tooth && k > 0.25f) return Float.NaN;
        float edge = 1.02f - 1.15f * k + (h32((int) (a / 2), sd, 7) - 0.5f) * 0.18f;
        if (!tooth && dpx >= 1 && dpx / body > edge) return Float.NaN;
        if (dpx < 1 && k > 0.45f && (((int) (a / 2)) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
        float idx = base + 1.6f * k;
        return idx < 8.6f ? idx : Float.NaN;
    }

    /**
     * The thrust's breath, a camera-facing band of {@code BREATH_ROWS} (or {@code WISP_ROWS} for the
     * side wisps) with its middle on row {@code mid}. {@code a}: texels behind the head; {@code age}:
     * how long ago this part was laid; {@code lance}: texels of the bone lance ahead of the tip, 0 once
     * it has gone. The lance is a long diamond, white in the middle, pink above and purple below; the
     * breath is pink along its middle, purple out to wisps at the edges, and narrows, darkens and
     * breaks up as it ages.
     */
    public static float breath(float a, int row, float age, float t, float lance, int seed, int mid, boolean wisp) {
        int off = row - mid, ao = Math.abs(off);
        if (lance > 0 && a < lance + 2) {
            float hw = a < 4 ? a * 0.5f : Math.max(0.5f, 2 - (a - 4) * 0.22f);
            if (ao > hw) return Float.NaN;
            return ao == 0 ? 0 : off < 0 ? 1 : 3;
        }
        if (age < 0) return Float.NaN;
        float life = wisp ? 150 + 90 * vnoise(a / 12, 2, seed)
                : (260 + 130 * vnoise(a / 30, 1, seed)) * (a < lance + 14 ? 1.2f : 1);
        float k = age / life;
        if (k >= 1) return Float.NaN;
        float flow = vnoise(a / 6 + t / 35, row * 1.7f, seed + 3);
        float hw = (wisp ? 0.6f + 1.6f * flow : 1.6f + 3.4f * flow) * (1 - 0.75f * k) * Math.min(1, (a - lance + 1) / 6);
        if (ao > hw) return Float.NaN;
        if (wisp && a > 3 && vnoise(a / 4 - t / 30, 1, seed + 9) < 0.3f) return Float.NaN;
        if (ao == 0) {
            if (k > 0.55f && (((int) (a / 2)) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
            return wisp ? (k < 0.4f ? 2 : 4) : k < 0.3f ? 2 : k < 0.55f ? 3 : 5;
        }
        if (ao == 1) return k < 0.4f ? 3 + (flow > 0.65f ? -1 : 0) : k < 0.7f ? 5 : 6;
        if (ao == 2) return k < 0.5f ? 4 + (flow > 0.6f ? -1 : 0) : 6;
        return k < 0.5f ? 5 + (flow > 0.7f ? -1 : 0) : 7;
    }

    /**
     * The judgement's fan, lying flat at the waist, 16 texels a block. {@code r}: texels from the
     * caster; {@code phi}: degrees off straight ahead, left positive; {@code pass}: when the tip swept
     * this angle. A row of {@code teeth} fangs on the rim, one per breath stack spent, raked back
     * toward where the blade came from; inside, a narrow band: a bone-white rim, a pink line, then
     * open purple arcs along the sweep, thinning at both ends. Once swept, the band withdraws from
     * within, the fangs break off first and the rim goes last, in dashes.
     */
    public static float fan(float r, float phi, float t, float pass, float bigR, int teeth, int seed, float half) {
        float ap = Math.abs(phi);
        if (ap > half + 2) return Float.NaN;
        float age = t - pass;
        if (age < 0) return Float.NaN;
        int sd = seed * 53;
        float r0 = bigR - 7, th = 6;
        float life = (210 + 90 * vnoise(phi / 9, 1, sd)) * (1 + 0.15f * (teeth - 15) / 5f);
        float k = clamp((age - 20) / (life - 20));
        if (age > life) {
            return age < life + 40 && Math.abs(r - r0) < 1 && h32(Math.round(phi * 2), sd) > 0.9f ? 1 : Float.NaN;
        }
        float base;
        if (r >= r0) {
            if (k > 0.5f || ap > half) return Float.NaN;
            float u = (phi + half) / (2 * half) * teeth, q = u - (float) Math.floor(u), f = (r - r0) / th;
            float lim = Math.min(q / 0.28f, (1 - q) / 0.72f);
            if (f >= lim) return Float.NaN;
            base = (q < 0.28f && f < 0.8f && lim - f < 0.35f) ? 7 : f < 0.3f ? 5 : f < 0.6f ? 3 : f < 0.85f ? 1 : 0;
        } else {
            float rin = bigR * (0.74f + 0.2f * (float) Math.pow(ap / half, 4)), band = r0 - rin;
            if (r < rin) return Float.NaN;
            float d = (r0 - r) / band, dep = r0 - r;
            if (dep < 1) {
                base = 0;
            } else if (dep < 2.5f) {
                base = 1;
            } else {
                // Open arcs along the sweep, joined here and there by the noise.
                float streak = vnoise(phi / 10, r / 2.2f, 3 + sd);
                boolean line = (dep - 2.5f) % 3.4f < 1.3f;
                if (!line && streak < 0.72f) return Float.NaN;
                base = (d < 0.4f ? 3 : d < 0.75f ? 5 : 6) + (line ? 0 : 1);
            }
            if (ap > half - 6) base = Math.min(8, base + 1);
            float edge = 1.04f - 1.15f * k + (h32(Math.round(phi), sd, 7) - 0.5f) * 0.16f;
            if (dep >= 1 && d > edge) return Float.NaN;
            if (dep < 1 && k > 0.5f && (Math.round(phi) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
        }
        if (age < 30) base = Math.min(base, 1);
        return Math.min(8.4f, base + 1.4f * k);
    }
}
