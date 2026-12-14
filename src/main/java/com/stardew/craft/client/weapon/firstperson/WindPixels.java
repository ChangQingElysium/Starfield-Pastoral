package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The wind spire's hand-drawn swing. A narrow cyan-white band: a white edge line, pale mint, mint, sea-glass and a
 * deep teal back line. Two thin streams peel off its inner side behind the head, run back past the band's tail
 * drifting further in, and each ends in a small curl. The band clears first, from the back; the streams linger and
 * fade from where they peeled off towards their curls.
 */
public final class WindPixels {
    static final int BASIC = 0, THRUST = 1;
    /** White, foam, pale mint, mint, sea-glass, teal, deep teal. */
    public static final int[] PAL = {0xFFFFFF, 0xE6F6F2, 0xC2EAE3, 0x94D6CC, 0x66BDB8, 0x3F95A0, 0x2A6478};

    /** Hand-drawn (疾风利剑/刀光/art.py): the band's gust grain, edge row first, and the shedding order. */
    private static final String[] BAND = {"100011110011100011100111", "221112222112221112221122", "222111222211222111222112", "333322233332233322233322", "233332223333223332223332", "334444333444433444333444", "544555544455554455544455"};
    private static final float[] PEEL = {0f, 0.1f, 0.04f, 0.15f, 0.07f, 0.02f, 0.12f};

    private WindPixels() {}

    /**
     * a: px behind the head; dpx: px in from the tip path; wpx: the band's full width at this cut strength; wAt: the
     * band's width along its length.
     */
    static float slash(float a, float dpx, float t, float h, float len, float wpx, DoubleUnaryOperator wAt, float cut,
            float pass, float clear, BladeMotion.SlashStyle st, int mode) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        if (a < 2 && dpx < 2 && t < cut + 25) return 0;
        // The band: the inner six tenths of the shape's width; the streams live in the rest
        float bw = (float) wAt.applyAsDouble(a) * 0.6f;
        if (bw > 0.4f && dpx < bw) {
            float v = dpx / bw;
            float k = tau / ((240 + 150 * (1 - s)) * life * clear);
            int ic = (int) a + st.seed() * 5;
            float drop = dpx < 1.5f ? 1.1f : 0.9f - 0.45f * v + PEEL[Math.floorMod(ic / 3 + (int) dpx / 2 * 3, 7)];
            if (k <= drop) {
                if (dpx < 1) return mode == THRUST || s < 0.7f ? 0 : 1;
                if (dpx >= bw - 1 && bw > 3) return 5;
                return BAND[Math.min(6, (int) (v * 7))].charAt(Math.floorMod(ic, 24)) - '0';
            }
        }
        for (int i = 0; i < 2; i++) {
            float c = stream(a, dpx, s, len, wpx, i, tau, life, clear);
            if (!Float.isNaN(c)) return c;
        }
        return Float.NaN;
    }

    /**
     * One stream: peels off the band in a short diagonal, then runs parallel to it at its lane (so it stays one clean
     * row, with no staircase), and ends in a small hook turning inwards. Fades from its start towards the hook.
     */
    private static float stream(float a, float dpx, float s, float len, float wpx, int i, float tau, float life,
            float clear) {
        float a0 = (0.24f + 0.14f * i) * len, a1 = (0.84f - 0.06f * i) * len;
        float lane = wpx * 0.6f + 1.5f + 2.5f * i;
        float start = wpx * 0.5f;
        float peel = 2.5f * (lane - start);
        float k = tau / ((420 + 120 * i) * life * clear);
        float u = (a - a0) / Math.max(1, a1 + 5 - a0);
        if (a < a0 || a > a1 + 5) return Float.NaN;
        if (k > 0.35f + 0.65f * u) return Float.NaN;
        float d;
        if (a < a0 + peel) d = start + (a - a0) / 2.5f;
        else if (a <= a1) d = lane;
        else d = lane + (a - a1) * 0.7f;
        if (Math.abs(dpx - d) >= (a < a0 + peel || a > a1 ? 0.75f : 0.5f)) return Float.NaN;
        if (a > a1) return 3;
        return u < 0.3f ? 1 : u < 0.65f ? 2 : 3;
    }
}
