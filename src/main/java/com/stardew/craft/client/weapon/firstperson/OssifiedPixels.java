package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The ossified blade's hand-drawn swing: a band of old bone. An ochre edge outside with a line of
 * bone-white highlight behind it, an ivory body with one tan fibre running its length and pores
 * dotted through it, a plum rim inside (the grip's wrapping). It weathers rather than cools: holes
 * open first where the bone is most porous, their edges going to ash before they go, until only the
 * plum rim is left; the bone dust drifts down slowly, swaying.
 */
public final class OssifiedPixels {
    /** Bone white, ivory, tan, ochre, umber, dust, plum, deep plum, rose, pale rose, ash. */
    public static final int[] PAL = {0xFFF4E6, 0xF2DCC0, 0xE0B888, 0xC88A50, 0x8A5A3A, 0xB89C80, 0x5A2E48, 0x3A1C30,
            0xFF9EC4, 0xFFD0E0, 0xD8C8B4};

    private OssifiedPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        int sd = st.seed() * 223, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((320 + 200 * (1 - s)) * life * clear);
        // Bone dust drifting down from where the bone has gone, swaying
        if (k > 0.4f) {
            for (int cx = (int) Math.floor((a - 3) / 4); cx <= (int) Math.floor((a + 3) / 4); cx++) {
                for (int cy = Math.max(0, (int) Math.floor((dpx - 12) / 3)); cy <= (int) Math.floor(dpx / 3); cy++) {
                    if (cx * 4 < 0 || cx * 4 > len || cy * 3 >= wAt.applyAsDouble(cx * 4)) continue;
                    if (h32(cx, cy, sd + 31) > 0.3f) continue;
                    float born = 0.45f + 0.4f * h32(cx, cy, sd + 32), q = (k - born) / 0.6f;
                    if (q < 0 || q >= 1) continue;
                    float px = cx * 4 + 2 + (float) Math.sin(q * 6 + cx) * 1.4f, py = cy * 3 + 1 + q * q * 10 + q * 2;
                    if (ia == Math.round(px) && id == Math.round(py)) return q < 0.35f ? 10 : q < 0.7f ? 5 : 4;
                }
            }
        }
        if (dpx < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        // The point at the head while the cut runs
        if (a < 3 && dpx < 2.5f && t < cut + 40) return a + dpx < 1.6f ? 0 : 1;
        // Weathering: holes open where the bone is most porous; the plum rim lasts longest
        float pore = vnoise(a / 5, dpx / 3, sd + 3);
        boolean rim = dpx >= w - 1 && w >= 4;
        float gone = rim ? 0.95f + 0.15f * pore : 0.3f + 0.55f * (1 - pore) + 0.1f * h32(ia, id, sd + 5) - 0.12f * s;
        if (k > gone) return Float.NaN;
        boolean ashen = k > gone - 0.08f;
        if (rim) return ashen ? 7 : 6;
        if (ashen) return k > gone - 0.04f ? 5 : 10;
        if (dpx < 1) return k < 0.15f ? 2 : 3;
        if (dpx < 2) return k < 0.25f ? 0 : 1;
        // One fibre along the band, one tone end to end
        float fibre = w * 0.55f;
        if (w >= 5 && dpx >= fibre - 0.5f && dpx < fibre + 0.5f) return 2;
        // Pores
        if (h32(ia / 2, id / 2, sd + 9) < 0.09f && ia % 2 == 0 && id % 2 == 1) return 5;
        float n = vnoise(a / 3, dpx / 2, sd + 7);
        float dd = dpx / Math.max(1, w);
        int v = dd < 0.45f ? 1 : 2;
        if (n > 0.7f) v--;
        if (n < 0.25f || s > 0.8f) v++;
        if (k > 0.3f && v < 2) v++;
        return Math.max(0, Math.min(3, v));
    }
}
