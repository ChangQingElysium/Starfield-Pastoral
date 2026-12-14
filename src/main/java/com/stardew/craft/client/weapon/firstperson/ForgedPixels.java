package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The iron edge's hand-drawn swing, "hammered iron" (铁刃/刀光/art.py, ported line by line from ref.py): a broad band,
 * a honed white edge line, dark-to-grey iron behind it, with hammer facets placed by hand ({@link #FACETS}), each a
 * small slanted face with a lit corner and a dark one. The charged strike swings the edge red-hot. The facets flake
 * off first as dark scale, then the band dims a step and goes from the tip back.
 */
public final class ForgedPixels {
    /** Iron dark to light (as the spine plates), then the hot edge: orange-red, orange, yellow-white. */
    public static final int[] PAL = {0x17162A, 0x2A2A40, 0x43465E, 0x62677E, 0x858BA0, 0xA8AEBE, 0xCACFD8, 0xEEEDE6, 0xE8682A,
            0xFFB648, 0xFFF6D0};
    private static final String BODY = "765544433221";
    private static final int[] JITTER = {0, 0, 1, 0, 0, -1, 0, 0, 0, 1, 0, -1, 0, 0, 1, 0, 0, 0, -1, 0, 1, 0, 0, -1};
    /** Hammer facets, (column, row) of each 3 × 2 slanted face's lit corner, repeating every {@link #FACET_SPAN} columns. */
    private static final int[][] FACETS = {{2, 4}, {7, 7}, {11, 3}, {15, 6}, {19, 9}, {22, 4}};
    private static final int FACET_SPAN = 24;
    private static final int[] HOT_EDGE = {10, 9, 9, 8}, HOT_COOL = {9, 8, 8, 3};
    private static final int NONE = Integer.MIN_VALUE;

    private ForgedPixels() {}

    /** Where a cell sits in a hammer facet: 1 lit corner, -1 dark corner, 0 on the face, {@link #NONE} outside. */
    private static int facet(float a, int row) {
        int x = (int) a % FACET_SPAN;
        for (int[] f : FACETS) {
            int dx = x - f[0] - (row - f[1]), dy = row - f[1];
            if (dy >= 0 && dy < 2 && dx >= 0 && dx < 3) {
                if (dx == 0 && dy == 0) return 1;
                if (dx == 2 && dy == 1) return -1;
                return 0;
            }
        }
        return NONE;
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, boolean hot) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        int sd = st.seed() * 223;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((400 + 240 * (1 - s)) * life * clear);
        int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (dpx / w * 12) + JITTER[(int) a % JITTER.length]));
        int c = BODY.charAt(r) - '0';
        int row = (int) (dpx / w * 12);
        int fc = row >= 2 && row <= 10 && w >= 6 ? facet(a, row) : NONE;
        if (fc != NONE) c = Math.max(1, Math.min(7, c + fc));
        if (hot && row < 4 && k < 0.6f) c = k < 0.35f ? HOT_EDGE[row] : HOT_COOL[row];
        // the facets flake off first as dark scale
        if (fc != NONE && k > 0.38f) c = 1;
        float gone = 0.6f + 0.35f * (1 - s) + 0.08f * h32((int) a / 6, 4, sd);
        if (k > gone) return Float.NaN;
        if (k > gone - 0.15f) return Math.max(0, Math.min(c, 7) - 2);
        return k < 0.42f || c > 7 ? c : Math.max(1, c - 1);
    }
}
