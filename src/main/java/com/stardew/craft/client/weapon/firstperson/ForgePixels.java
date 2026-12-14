package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The tempered broadsword's hand-drawn swing: a band of steel just off the forge. A white-hot edge,
 * a yellow and orange body, a red rim inside going to dark iron. It cools as it goes: the whole band
 * slides from orange to red to iron, and the edge, which stays longest, runs through the temper
 * colours of cooling steel (straw, bronze, purple, blue) before it goes. While the cut runs, short
 * sparks jump off the edge, arc and go out.
 */
public final class ForgePixels {
    /** White heat, yellow, orange, deep orange, red, dark red, scale, black iron, straw, bronze, temper purple, temper blue. */
    public static final int[] PAL = {0xFFF6D8, 0xFFD45A, 0xFF9A2E, 0xE0601A, 0xB8301A, 0x6E1C14, 0x3A2A24, 0x1E1614,
            0xD8B060, 0xA0703A, 0x6A4A7A, 0x3A5A8A};

    private ForgePixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        int sd = st.seed() * 223, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((360 + 220 * (1 - s)) * life * clear);
        // Sparks off the edge: a hot head with a short tail, thrown out and pulled back down by their own weight
        if (dpx < 0 && k < 0.5f) {
            for (int cx = (int) Math.floor((a - 8) / 6); cx <= (int) Math.floor((a + 2) / 6); cx++) {
                if (cx * 6 < 0 || cx * 6 > len || h32(cx, 0, sd + 41) > 0.5f) continue;
                float born = 0.02f + 0.16f * h32(cx, 1, sd + 42), q = (k - born) / 0.3f;
                if (q < 0 || q >= 1) continue;
                float reach = 5 + 5 * h32(cx, 2, sd + 43), lean = 2 + 4 * h32(cx, 3, sd + 44);
                for (int j = 0; j < 3; j++) {
                    float qq = q - j * 0.06f;
                    if (qq < 0) continue;
                    float px = cx * 6 + 1 + qq * lean + qq * qq * 2, py = -qq * reach + qq * qq * reach * 0.55f;
                    if (ia == Math.round(px) && id == Math.round(py) - 1)
                        return j == 0 ? (q < 0.5f ? 0 : 1) : q < 0.6f ? 2 : 3;
                }
            }
        }
        if (dpx < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        // The white point at the head while the cut runs
        if (a < 3 && dpx < 2.5f && t < cut + 40) return a + dpx < 1.6f ? 0 : 1;
        float fog = vnoise(a / 4, dpx / 3, sd + 3);
        // Cools from the inside rim out to the edge
        float gone = 0.3f + 0.62f * (1 - dpx / Math.max(1, w)) + 0.16f * fog - 0.14f * s;
        if (k > gone) return Float.NaN;
        boolean dim = k > gone - 0.1f;
        // The edge: white, yellow, then the temper colours as it cools
        if (dpx < 1) {
            if (k < 0.12f) return 0;
            if (k < 0.3f) return 1;
            float c = k + 0.06f * fog;
            return c < 0.48f ? 8 : c < 0.66f ? 9 : c < 0.82f ? 10 : 11;
        }
        if (dpx < 2) return dim ? 6 : k < 0.18f ? 1 : k < 0.4f ? 2 : k < 0.6f ? 9 : 5;
        if (dpx >= w - 1 && w >= 4) return dim ? 7 : 6;
        if (dim) return 6;
        // The body: heat bands with depth, then cooling a step at a time
        float dd = dpx / Math.max(1, w);
        int v = dd < 0.3f ? 2 : dd < 0.6f ? 3 : 4;
        if (fog > 0.7f) v--;
        if (fog < 0.26f || s > 0.82f) v++;
        v += (int) (k / 0.2f);
        return Math.max(1, Math.min(6, v));
    }
}
