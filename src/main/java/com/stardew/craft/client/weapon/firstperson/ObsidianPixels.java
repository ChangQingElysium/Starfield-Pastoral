package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The obsidian edge's hand-drawn swing: a narrow band of volcanic glass. A pale lilac sheen runs
 * along the outer edge and a thin violet sheen line across the black body; a deep violet rim lines
 * the inside. Then it fractures the way glass does: conchoidal cracks light up violet across the
 * band, and the pieces between them fall away one by one, each shrinking as it drops, a lit top
 * edge catching the light.
 */
public final class ObsidianPixels {
    /** White, pale lilac, lilac, violet, deep violet, glass sheen, glass, dark glass, black glass, hot violet, dusk. */
    public static final int[] PAL = {0xFFFFFF, 0xE4D8FF, 0xB49CF0, 0x7E5CD0, 0x4E3696, 0x5C5878, 0x2E2A40, 0x181622,
            0x0B0A12, 0xC070FF, 0x2A1E4A};
    private static final float CX = 6, CY = 4;

    private ObsidianPixels() {}

    /** The nearest piece's seed to (qa, qd): {cell x, cell y, d1, d2}, or null when none is near. */
    private static float[] nearest(float qa, float qd, int sd) {
        int ix = (int) Math.floor(qa / CX), iy = (int) Math.floor(qd / CY);
        float d1 = Float.MAX_VALUE, d2 = Float.MAX_VALUE;
        int bx = 0, by = 0;
        for (int x = ix - 1; x <= ix + 1; x++) {
            for (int y = Math.max(0, iy - 1); y <= iy + 1; y++) {
                float sx = x * CX + CX * h32(x, y, sd + 1), sy = y * CY + CY * h32(x, y, sd + 2);
                float d = (float) Math.hypot(qa - sx, qd - sy);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                    bx = x;
                    by = y;
                } else if (d < d2) {
                    d2 = d;
                }
            }
        }
        return new float[] {bx, by, d1, d2};
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        int sd = st.seed() * 211;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((300 + 160 * (1 - s)) * life * clear);
        // Pieces whose fall would bring them here: shift back and see whether this pixel is theirs
        int cx0 = (int) Math.floor(a / CX);
        for (int cx = cx0 - 1; cx <= cx0 + 1; cx++) {
            for (int cy = Math.max(0, (int) Math.floor((dpx - 16) / CY) - 1); cy <= (int) Math.floor(dpx / CY) + 1; cy++) {
                float start = 0.42f + 0.38f * h32(cx, cy, sd + 5);
                float g = Math.max(0, k - start);
                float off = g * g * 44 + g * 5;
                if (off > 18) continue;
                float qd = dpx - off;
                if (qd < 0) continue;
                float w = (float) wAt.applyAsDouble(a);
                if (w <= 0.4f || qd >= w) continue;
                float[] n = nearest(a, qd, sd);
                if ((int) n[0] != cx || (int) n[1] != cy) continue;
                float d1 = n[2], edge = n[3] - n[2];
                if (g > 0) {
                    float fq = g / 0.42f;
                    if (fq >= 1) return Float.NaN;
                    // Shrinks as it falls; its top edge catches the light
                    if (d1 > 4.2f * (1 - 0.75f * fq)) return Float.NaN;
                    if (edge < 0.9f) return fq < 0.35f ? 2 : fq < 0.7f ? 5 : 6;
                    return d1 < 1.2f && fq < 0.5f ? 5 : ((int) (d1 * 1.7f) + cx) % 3 == 0 ? 6 : 7;
                }
                return band(a, qd, t, w, s, k, d1, edge, cut, cx, cy, sd);
            }
        }
        return Float.NaN;
    }

    private static float band(float a, float dpx, float t, float w, float s, float k, float d1, float edge, float cut,
            int cx, int cy, int sd) {
        // A white point at the head while the cut runs
        if (a < 3 && dpx < 2.5f && t < cut + 40) return a + dpx < 1.6f ? 0 : 1;
        // Cracks: violet light leaking up through the glass
        float crackAt = 0.16f + 0.14f * h32(cx, cy, sd + 7);
        if (k > crackAt && edge < 0.85f) return k < crackAt + 0.12f ? 9 : k < crackAt + 0.3f ? 3 : 4;
        if (dpx < 1) return k < 0.12f ? 1 : k < 0.3f ? 2 : 5;
        if (dpx >= w - 1 && w >= 4) return k < 0.25f ? 3 : 4;
        // The sheen line across the body, one tone along its length
        float sheen = w * 0.38f;
        if (w >= 4 && dpx >= sheen - 0.5f && dpx < sheen + 0.5f) return k < 0.18f ? 2 : 5;
        float n = vnoise(a / 4, dpx / 2.5f, sd + 3);
        float dd = dpx / Math.max(1, w);
        if (dd < 0.22f) return n > 0.6f ? 5 : 6;
        if (s > 0.75f) return 8;
        return n > 0.72f ? 6 : n < 0.35f ? 8 : 7;
    }
}
