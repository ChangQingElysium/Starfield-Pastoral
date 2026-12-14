package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The pirate sword's hand-drawn swing (「跳帮」's blade), one per cut. Ported line for line from
 * {@code 海盗剑/刀光/ref.py}; the grids are {@code 刀光/art.py}'s.
 * <ul>
 * <li>A steel band: a white edge line on the tip's side, light, mid and deep steel towards the hilt, the boundaries
 * stepping a texel column by column. A fuller runs along its middle as a dark groove over a lit lip, drifting from
 * near the edge at the head towards the back at the tail, the way a cutlass's fuller curves.</li>
 * <li>The plunder's cut has a blood edge (bright head, then dark); under fury the edge is hot iron.</li>
 * <li>It snaps: the band breaks into lengths from the tail forwards; each length darkens, glints white at the edge
 * where it breaks, and goes. The blood dries dark before it goes.</li>
 * </ul>
 */
public final class PlunderPixels {
    static final int PLAIN = 0, BLOOD = 1, FURY = 2;
    /** 0 white; steel 1 edge, 2 light, 3 mid, 4 deep, 5 dark, 6 deepest; blood 7 bright, 8, 9 dark; hot iron 10, 11. */
    public static final int[] PAL = {0xF4F6FA, 0xE2E6EE, 0xC2C8D4, 0x9AA2B4, 0x707890, 0x4C5266, 0x30344A, 0xE8606C, 0xB8243A, 0x6E1424,
            0xF08A30, 0xC8401C};
    private static final String BODY = "123333444556";
    private static final int[] JITTER = {0, 0, 1, 0, 0, -1, 0, 0, 1, 1, 0, 0, -1, 0, 0, 1, 0, -1, -1, 0, 0, 0, 1, 0, 0, -1, 0, 1, 0, 0, 0, -1};
    private static final int[] FULLER = {3, 3, 4, 4, 4, 5, 5, 5, 6, 6, 6, 7};
    private static final float FULLER_FROM = 0.08f, FULLER_TO = 0.86f;
    private static final int[] SNAP = {7, 10, 8, 12, 9, 6, 11, 8};
    private static final int[][] EDGE = {{0, 1}, {8, 9}, {10, 11}};

    private PlunderPixels() {}

    /** The length {@code a} falls in, packed as length * 64 + column. */
    private static int snap(float a) {
        int p = 0, k = 0;
        while (true) {
            int l = SNAP[k % SNAP.length];
            if (a < p + l) return k * 64 + (int) (a - p);
            p += l;
            k++;
        }
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int edge) {
        float tau = t - pass;
        if (a < 0 || a > len || dpx < 0 || tau < 0) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        if (a < 2 && dpx < 2 && t < cut + 25) return 0;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float k = tau / ((420 + 260 * (1 - s)) * life * clear);
        int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (dpx / w * 12) + JITTER[(int) a % JITTER.length]));
        int c = BODY.charAt(r) - '0';
        if (dpx < 1) c = EDGE[edge][0];
        else if (dpx < 2 && edge != PLAIN) c = EDGE[edge][1];
        if (s > FULLER_FROM && s < FULLER_TO) {
            // the fuller is drawn on the un-jittered rows, so it reads as one smooth curve
            int fr = FULLER[Math.min(11, (int) (s * 12))], r0 = (int) (dpx / w * 12);
            if (r0 == fr) c = 5;
            else if (r0 == fr + 1) c = 2;
        }
        int sn = snap(a);
        float gone = 0.95f - 0.4f * (1 - s) + 0.12f * h32(sn >> 6, 3, st.seed());
        if (k > gone) return Float.NaN;
        if (k > gone - 0.1f) return (sn & 63) == 0 && dpx < 3 ? 0 : c <= 6 ? Math.min(6, c + 2) : c;
        if (c > 6) return k < 0.5f ? c : c == 7 || c == 8 ? 9 : 11;
        return Math.min(6, c + (int) (k * 2.6f));
    }
}
