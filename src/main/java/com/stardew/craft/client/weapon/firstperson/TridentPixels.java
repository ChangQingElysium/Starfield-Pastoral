package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The broken trident's hand-drawn trails: a rusted fishing fork with one tine snapped off, stabbing,
 * scooping and slapping in shallow water. Where Neptune's glaive throws a whole wave, the trident
 * leaves only three thin water lines, one per tine; the middle one is the broken tine, short and
 * dashed, with a fleck of rust at the break. Thrusts shoot three parallel lines with barbs on the
 * outer heads and leave two tine holes, a rust print and a flat ripple; swings rake three lanes with a
 * few drops between them, flung drops off the outer tine and rust flakes falling off the inner one.
 *
 * <p>Mirrors {@code tineNeedlePixel}, {@code tinePunctPixel} and {@code rakePixel} in
 * {@code build/work/weapon-vfx-craft/preview/trident_paint.js}.
 */
public final class TridentPixels {
    /** White, foam, pale aqua, aqua, sea teal, deep teal; bright rust, rust, dark rust. */
    public static final int[] PAL = {0xF6FFFA, 0xCDF4E6, 0x92DCC8, 0x5CBBA8, 0x3D9290, 0x2D6A72, 0xD89A58, 0xA4603A,
            0x643A28};
    static final int NEEDLE_ROWS = 11, NEEDLE_MID = 5;
    /** How long the lines and drops stay after a thrust lands. */
    static final float NEEDLE_TAIL = 120;
    static final int PUNCT = 33, PUNCT_MID = 16;
    static final float PUNCT_END = 125;
    /** Rows of the three tines, from the centre line; the middle one is the broken tine. */
    private static final int[] TINES = {-3, 0, 3};

    private TridentPixels() {}

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    /** Lower index wins: the brighter colour stays on top. */
    private static float put(float best, int i) {
        return Float.isNaN(best) || i < best ? i : best;
    }

    /**
     * One texel of a thrust. {@code a}: texels from the point; {@code row}; {@code t}: ms since the
     * thrust began; {@code len}: the spear's length in texels; {@code land}: when it lands.
     */
    static float needle(double a, int row, float t, float len, float land) {
        int off = row - NEEDLE_MID;
        double b = len - a, s = a / Math.max(1, len);
        float tau = t - land, q = tau <= 0 ? 0 : tau / 70;
        float best = Float.NaN;
        if (a < 0 || a > len) return Float.NaN;
        // Drops falling off the tip, down and to both sides, once it has landed
        if (tau > 0 && tau < NEEDLE_TAIL) {
            for (int i = 0; i < 5; i++) {
                float born = 4 * i, qq = (tau - born) / 90;
                if (qq < 0 || qq >= 1) continue;
                long x = Math.round(2 + i * 2 + qq * 3 * h32(i, 1, 41));
                int sg = i % 2 == 1 ? -1 : 1;
                long y = Math.round(sg * (2 + i % 3) + sg * qq * 2 + qq * qq * 4);
                if ((long) Math.floor(a) == x && off == y) best = put(best, qq < 0.3f ? 1 : qq < 0.65f ? 2 : 4);
            }
        }
        // The lines draw back from the hand toward the point
        double keep = len * (1 - clamp(q));
        if (a > keep && a >= 6) return best;
        if (tau > 70) return best;
        int cool = Math.round(q * 3);
        for (int k = 0; k < 3; k++) {
            if (off != TINES[k]) continue;
            boolean broken = k == 1;
            double reach = broken ? len * 0.42 : len;
            if (a > reach) {
                if (broken && a < reach + 1.2) best = put(best, 6); // the fleck of rust at the break
                continue;
            }
            if (s > 0.55 && (int) a % 3 == 0) continue; // the tail is dashed
            if (broken && s > 0.25 && (int) a % 4 == 1) continue; // the broken tine breaks up too
            best = put(best, Math.min(5, (a < 2.5 ? 0 : s < 0.25 ? 1 : s < 0.5 ? 2 : 3) + cool + (broken ? 1 : 0)));
        }
        // Barbs: one texel hooked outward on the heads of the two outer tines
        if (a >= 2 && a < 3 && (off == TINES[0] - 1 || off == TINES[2] + 1) && tau < 40) best = put(best, Math.min(5, 1 + cool));
        // Before it lands, short ripples slide back along both outer edges: the water parting
        if (tau < 0 && Math.abs(off) == 5 && b > len * 0.12 && b < len * 0.8) {
            int u = (int) Math.floor(b + t * 0.3 + (off > 0 ? 5 : 0));
            if (Math.floorMod(u, 9) < 2) best = put(best, u % 18 < 9 ? 3 : 4);
        }
        return best;
    }

    /**
     * One texel of the puncture, a small board facing the camera: two tine holes flash white then
     * aqua, the broken tine leaves a rust print, a flat ripple spreads with a few gaps and three drops
     * jump up and fall.
     */
    static float punct(int x, int y, float t, float land, int seed) {
        float tau = t - land;
        int dx = x - PUNCT_MID, dy = y - PUNCT_MID;
        double r = Math.hypot(dx, dy * 1.7), ang = Math.atan2(dy * 1.7, dx);
        float best = Float.NaN;
        if (tau < -10 || tau > 120) return Float.NaN;
        if (tau >= 0 && tau < 60 && dy == 0) {
            if (Math.abs(dx) == 3) best = put(best, tau < 15 ? 0 : tau < 35 ? 1 : 3);
            if (dx == 0) best = put(best, tau < 30 ? 6 : 7);
        }
        for (int i = 0; i < 2; i++) {
            float t0 = 8 + i * 30, k = (tau - t0) / 80;
            if (k < 0 || k >= 1) continue;
            double rr = 4 + (i == 1 ? 4 : 5) * (1 - Math.pow(1 - k, 2));
            if (Math.abs(r - rr) < 0.5) {
                int u = (int) Math.round((ang + Math.PI) * rr / 2);
                if (h32(u, seed + i, 7) > 0.2f + k * 0.55f) best = put(best, Math.min(5, (i == 1 ? 2 : 1) + Math.round(k * 3)));
            }
        }
        for (int i = 0; i < 3; i++) {
            float born = 4 + 6 * h32(i, seed, 11), life = 60 + 30 * h32(i, seed, 12), k = (tau - born) / life;
            if (k < 0 || k >= 1) continue;
            float vx = (h32(i, seed, 13) - 0.5f) * 9, vy = 4 + 3 * h32(i, seed, 14);
            long px = Math.round(vx * k), py = Math.round(-vy * k + 9 * k * k);
            if (dx == px && dy == py - 2) best = put(best, k < 0.3f ? 0 : k < 0.6f ? 1 : 3);
        }
        return best;
    }

    /**
     * One texel of a swing. {@code a}: texels from the head; {@code dpx}: texels in from the outer
     * edge; {@code t}: clip time; {@code pass}: when the tip crossed this column; {@code clear}:
     * shorter lives near the crosshair. Returns a palette index or NaN.
     */
    static float rake(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0 || a < 0 || a > len) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float s = a / len;
        int sd = st.seed() * 131;
        float life = (150 + 130 * (1 - s)) * st.life() * clear, k = tau / life;
        int ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float best = Float.NaN;
        // Rust flakes off the inner tine, drifting inward, outlasting the water
        {
            int cx = (int) Math.floor(a / 9);
            if (h32(cx, 1, sd + 91) < 0.3f) {
                float born = 5 + 30 * h32(cx, 2, sd + 91), q = (tau - born) / (life * 1.4f);
                if (q >= 0 && q < 1) {
                    int x0 = cx * 9 + (int) Math.floor(h32(cx, 3, sd + 91) * 9) + (int) Math.floor(q * 2);
                    float yy = w * 0.9f + 1 + (2 + 5 * h32(cx, 4, sd + 91)) * q;
                    if (ia == x0 && id == (int) Math.floor(yy)) best = put(best, q < 0.25f ? 6 : q < 0.7f ? 7 : 8);
                }
            }
        }
        // Drops flung off the outer tine, drifting into the empty side of the band
        if (dpx >= w - 0.3f) {
            float spray = st.spray();
            int cx = (int) Math.floor(a / 7);
            for (int j = 0; j < 2; j++) {
                if (h32(cx, j, sd + 62) < 1 - 0.26f * spray) continue;
                float born = 8 + 40 * h32(cx, j, sd + 63), q = (tau - born) / (life * 0.8f);
                if (q < 0 || q >= 1) continue;
                int x0 = cx * 7 + (int) Math.floor(h32(cx, j, sd + 64) * 7) + (int) Math.floor(q * 3);
                double yy = w + 0.5 + (1.5 + 5 * h32(cx, j, sd + 65)) * Math.sqrt(q);
                if (ia == x0 && id == (int) Math.floor(yy)) best = put(best, q < 0.35f ? 1 : q < 0.7f ? 2 : 4);
            }
            return best;
        }
        // The head: a white dot on each of the three lines
        if (a < 2.5f && t < cut + 40) {
            for (float f : new float[] {0, 0.45f, 0.9f}) if (Math.abs(dpx - w * f) < 0.8f) best = put(best, a < 1.2f ? 0 : 1);
        }
        // The three lanes: outer, broken, inner. Each wavers a little; they go out from the tail first
        float[][] lanes = {{0, 1, 1}, {0.45f, 0.42f, 2}, {0.9f, 0.85f, 1}};
        for (int i = 0; i < 3; i++) {
            float f = lanes[i][0], reach = lanes[i][1];
            int c0 = (int) lanes[i][2];
            long y = Math.round(w * f + Math.sin(a / 7 + i * 2.1 + sd) * 0.5 * (i == 0 ? 0 : 1));
            if (id != Math.min((long) Math.floor(w), y)) continue;
            if (s > reach) continue;
            float die = 0.55f + 0.45f * (1 - s) - (i == 1 ? 0.2f : 0);
            if (k >= die) continue;
            if (s > 0.6f && ia % 3 == 0) continue; // the tail is dashed
            if (i == 1 && ia % 5 == 2) continue; // the broken tine skips
            float fade = k / die;
            best = put(best, Math.min(5, c0 + (a < 6 ? -1 : 0) + Math.round(s * 2.2f + fade * 2.4f)));
        }
        if (!Float.isNaN(best)) return best;
        // Between the lanes only a few deep-teal drops, there while the cut is fresh
        if (k < 0.4f && dpx < w * 0.9f && h32(ia, id, sd + 21) < 0.035f) return vnoise(a / 4, dpx / 3, sd + 5) > 0.5f ? 4 : 5;
        return Float.NaN;
    }
}
