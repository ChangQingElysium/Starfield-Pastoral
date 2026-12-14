package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The silver saber's hand-drawn swing, "polished silver" (银刀/刀光/art.py, ported line by line from ref.py): a band
 * with a white edge line and an ice row behind it, silver into mid steel toward a dark blue-grey back (a sapphire line
 * on foldback cuts). A fine white highlight runs parallel to the edge on the third row, lit and broken by turns like a
 * window caught in polished silver; it goes first. Then the band cools a step and crumbles from the tip back into
 * fine silver specks ({@link #DOTS}).
 */
public final class FiligreePixels {
    /** White, ice, silver, light steel, mid steel, blue-grey, dark blue-grey, sapphire. */
    public static final int[] PAL = {0xFFFDF6, 0xE6EBF2, 0xC8D0E0, 0xAEB8CC, 0x8E98B2, 0x6A7490, 0x4E5870, 0x6A9CE8};
    private static final String BODY = "123333444456";
    private static final int[] JITTER = {0, 0, 0, 1, 0, 0, 0, -1, 0, 0, 1, 1, 0, 0, 0, -1, 0, 0, 0, 1, 0, -1, -1, 0};
    /** The highlight's runs along the band: length, lit or not. */
    private static final int[][] SHINE = {{9, 1}, {2, 0}, {5, 1}, {3, 0}, {14, 1}, {2, 0}, {3, 1}, {4, 0}, {7, 1}, {2, 0}};
    private static final int SHINE_ROW = 2, SHINE_LEN = 51;
    /** The specks left as the band crumbles, one 8 × 6 tile. */
    private static final String[] DOTS = {"1.......", "....1...", "........", "..1....1", "......1.", ".1......"};

    private FiligreePixels() {}

    private static boolean shine(float a) {
        int x = (int) a % SHINE_LEN, p = 0;
        for (int[] run : SHINE) {
            if (x < p + run[0]) return run[1] == 1;
            p += run[0];
        }
        return false;
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, boolean skill) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        int sd = st.seed() * 191;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((360 + 220 * (1 - s)) * life * clear);
        int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (dpx / w * 12) + JITTER[(int) a % JITTER.length]));
        int c = BODY.charAt(r) - '0';
        if (dpx < 1) c = 0;
        else if ((int) dpx == SHINE_ROW && w >= 6 && shine(a) && k < 0.3f) c = 0;
        else if (dpx >= w - 1 && w >= 5) c = skill ? 7 : 6;
        // crumbling into specks from the tip back
        float crumble = 0.55f + 0.35f * (1 - s) + 0.06f * h32((int) a / 6, 1, sd);
        if (k > crumble + 0.2f) return Float.NaN;
        if (k > crumble) {
            if (DOTS[(int) dpx % 6].charAt((int) a % 8) != '1') return Float.NaN;
            return k < crumble + 0.1f ? 1 : 3;
        }
        if (c == 7) return k < 0.5f ? 7 : 5;
        return Math.min(6, c + (k < 0.35f ? 0 : 1));
    }
}
