package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The dark sword's hand-drawn swing: a band of pale, ghostly jade steel like the blade itself. A
 * mint-white edge with a paler sheen behind it, a jade body clouded darker toward the slate rim
 * inside. It goes like breath on cold air: the body dims from the inside out while wisps curl off
 * the edge and fade to slate. While the blade drinks (blood debt or blood moon) its edge runs
 * crimson with brighter beads along it, and the blood goes with the band as it fades.
 */
public final class DarkPixels {
    /** Mint white, pale mint, light jade, jade, dark jade, slate, deep slate, black slate, hot blood, crimson, deep blood, black blood. */
    public static final int[] PAL = {0xEAFFF0, 0xCCF1D5, 0xACCCB3, 0x8FAB96, 0x738978, 0x515B60, 0x343C3F, 0x252A2E,
            0xFF6A6A, 0xC0182C, 0x6A0A1A, 0x2A0A12};

    private DarkPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, boolean blood) {
        if (a < 0 || a > len) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        int sd = st.seed() * 211, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((340 + 220 * (1 - s)) * life * clear);
        // Wisps curling off the edge, outward, swaying
        if (dpx < 1 && k > 0.25f) {
            for (int cx = (int) Math.floor((a - 4) / 5); cx <= (int) Math.floor((a + 4) / 5); cx++) {
                if (cx * 5 < 0 || cx * 5 > len || h32(cx, 0, sd + 41) > 0.45f) continue;
                float born = 0.25f + 0.35f * h32(cx, 1, sd + 42), q = (k - born) / 0.55f;
                if (q < 0 || q >= 1) continue;
                for (int j = 0; j < 4; j++) {
                    float qq = q - j * 0.05f;
                    if (qq < 0) continue;
                    float px = cx * 5 + 2 + (float) Math.sin(qq * 7 + cx) * 2 * qq + qq * 3, py = -qq * 9;
                    if (ia == Math.round(px) && id == Math.round(py))
                        return qq < 0.3f ? (j == 0 ? 1 : 2) : qq < 0.65f ? 4 : 5;
                }
            }
        }
        if (dpx < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        // The point at the head while the cut runs
        if (a < 3 && dpx < 2.5f && t < cut + 40) return a + dpx < 1.6f ? 0 : blood ? 8 : 1;
        // Dimming from the inside out
        float fog = vnoise(a / 4, dpx / 3, sd + 3);
        float gone = 0.32f + 0.6f * (1 - dpx / Math.max(1, w)) + 0.18f * fog - 0.15f * s;
        if (k > gone) return Float.NaN;
        boolean dim = k > gone - 0.1f;
        if (blood && !dim && dpx < 2) {
            // Blood along the edge, inside the band and going with it: bright beads now and then
            boolean bead = dpx < 1 && h32(ia / 3, 2, sd + 51) < 0.35f && ia % 3 == 1;
            if (dpx < 1) return bead || k < 0.15f ? 8 : 9;
            return bead ? 9 : 10;
        }
        if (dpx < 1) return dim ? 4 : k < 0.2f ? 0 : 1;
        if (dpx < 2) return dim ? 5 : k < 0.3f ? 1 : 2;
        if (dpx >= w - 1 && w >= 4) return dim ? 7 : 6;
        if (dim) return 5;
        float dd = dpx / Math.max(1, w);
        int v = dd < 0.35f ? 2 : dd < 0.7f ? 3 : 4;
        if (fog > 0.68f) v--;
        if (fog < 0.28f || s > 0.8f) v++;
        if (k > 0.25f) v++;
        return Math.max(2, Math.min(5, v));
    }
}
