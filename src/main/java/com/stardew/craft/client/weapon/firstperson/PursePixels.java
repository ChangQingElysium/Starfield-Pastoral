package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The burglar's shank's hand-drawn swing. A narrow band of grey-violet steel: a white edge line, pale steel, steel,
 * grey-violet and slate, a dark back line. Along its inner side runs a seam of red-thread stitches, short diagonals
 * five texels long. Shortly after the cut, the stitches in the back half are cut away one by one from the tail
 * forwards. The band clears from the back; the stitches go last.
 */
public final class PursePixels {
    static final int BASIC = 0, THRUST = 1;
    /** White, pale steel, light steel, steel, grey-violet, slate, dark slate; thread light, red, dark red. */
    public static final int[] PAL = {0xF6F7FA, 0xD9DCE5, 0xB4B8C6, 0x8F92A4, 0x6C6F83, 0x4B4E62, 0x2E3142, 0xE8737C,
            0xB23A4C, 0x72223A};
    private static final int STEP = 5;

    /** Hand-drawn (飞贼之胫/刀光/art.py): the band's steel grain, edge row first, and the shedding order. */
    private static final String[] BAND = {"222122222212222221222222", "232222322222232222223222", "333233333323333332333333", "343334433433334433343344", "444454444445444445444454", "545555455555545555455555"};
    private static final float[] PEEL = {0f, 0.11f, 0.05f, 0.16f, 0.08f, 0.02f, 0.13f};

    private PursePixels() {}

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
        float bw = (float) wAt.applyAsDouble(a) * 0.6f;
        if (bw > 0.4f && dpx < bw) {
            float v = dpx / bw;
            float k = tau / ((230 + 140 * (1 - s)) * life * clear);
            int ic = (int) a + st.seed() * 5;
            float drop = dpx < 1.5f ? 1.1f : 0.9f - 0.45f * v + PEEL[Math.floorMod(ic / 3 + (int) dpx / 2 * 3, 7)];
            if (k <= drop) {
                if (dpx < 1) return mode == THRUST || s < 0.65f ? 0 : 1;
                if (dpx >= bw - 1 && bw > 3) return 6;
                return BAND[Math.min(5, (int) (v * 6))].charAt(Math.floorMod(ic, 24)) - '0';
            }
        }
        return stitch(a, dpx, s, len, bw, tau, life, clear);
    }

    /**
     * The seam: from a fifth of the way back to the tail, one stitch every five texels, each a whole diagonal of five
     * texels across a lane two and a half texels in from the band's inner edge, light red in the middle, red at the
     * ends. The cut front sweeps from the tail to halfway over 220 ms and the stitches behind it are gone, as if cut
     * away; the rest fade from the head end.
     */
    private static float stitch(float a, float dpx, float s, float len, float bw, float tau, float life, float clear) {
        if (s < 0.2f || s > 0.97f || len < 12) return Float.NaN;
        float k = tau / (480 * life * clear);
        if (k > 0.3f + 0.75f * s) return Float.NaN;
        float lane = bw + 2.5f;
        int index = (int) Math.floor(a / STEP);
        float front = 1 - 0.5f * Math.min(1, Math.max(0, (tau - 60) / 220f));
        if ((index + 0.5f) * STEP / len > front) return Float.NaN;
        int step = (int) (a - index * STEP);
        if (step > 4) return Float.NaN;
        if (Math.abs(dpx - (lane - 2 + step)) >= 0.5f) return Float.NaN;
        return step >= 1 && step <= 3 ? 7 : 8;
    }
}
