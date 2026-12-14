package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The steel smallsword's hand-drawn swing (「一圈一线」's blade), ported line for line from {@code 钢制轻剑/刀光/ref.py};
 * the grids are {@code 刀光/art.py}'s.
 * <ul>
 * <li>A narrow polished band: the edge row flickering cold white and ice, light steel, steel, dark steel to a
 * blue-violet back line, the boundaries stepping a texel column by column; a broken mirror line down the middle.</li>
 * <li>A gleam runs down the band from its tail to its head. The lunge and the riposte trail three speed lines off
 * the back, fewer towards the head.</li>
 * <li>It goes as a flash of steel: the band draws in to the edge, then goes out from the tail in short runs.</li>
 * </ul>
 */
public final class SmallswordPixels {
    static final int THRUST = 0, FLICK = 1, LUNGE = 2, COUNTER = 3;
    /** 0 cold white, 1 ice, 2 light steel, 3 steel, 4 dark steel, 5 deep steel, 6 back line. */
    public static final int[] PAL = {0xF4F8FC, 0xDCE6F0, 0xB8C4D6, 0x8C9AB4, 0x64708E, 0x47506C, 0x30364C};
    private static final String BODY = "1223334456";
    private static final int[] JITTER = {0, 0, 1, 0, -1, 0, 0, 1, 1, 0, 0, -1, 0, 1, 0, 0, -1, -1, 0, 0, 1, 0, -1, 0};
    private static final String EDGE = "0110111011110110101110";
    private static final String[] GLEAM = {"...101...", "..10001..", ".1100011.", "..10001..", "...101...", "....1...."};
    private static final String[] REFLECT = {"2222.22222222..222222.2222222.22", "..33.3322333...33.32333..3333..."};
    private static final String[] SPEED = {"3333.333333..33333", "22.2222...2222.22222..", "33..333333.333..."};
    private static final int[] SPEED_OFF = {1, 3, 5};
    private static final float[] SPEED_FROM = {0.30f, 0.45f, 0.60f};

    private SmallswordPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        float tau = t - pass;
        if (a < 0 || a > len || dpx < 0 || tau < 0) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        if (a < 2 && dpx < 2 && t < cut + 25) return 0;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        float k = tau / ((220 + 120 * (1 - s)) * life * clear);
        int col = (int) a;
        // Speed lines off the back: the lunge and the riposte only
        if (dpx >= w) {
            if ((mode != LUNGE && mode != COUNTER) || k > 0.45f) return Float.NaN;
            for (int i = 0; i < SPEED.length; i++) {
                if ((int) (dpx - w) == SPEED_OFF[i] && s > SPEED_FROM[i]) {
                    char ch = SPEED[i].charAt(col % SPEED[i].length());
                    return ch == '.' ? Float.NaN : Math.min(6, ch - '0' + (int) (k / 0.2f));
                }
            }
            return Float.NaN;
        }
        // First the band draws in to the edge
        float depth = dpx / Math.max(1, w);
        if (depth > 1.02f - k * 1.1f) return Float.NaN;
        // Then it goes out from the tail in short runs
        if (k > 0.78f + 0.2f * h32(col / 3, 1, st.seed() * 191)) return Float.NaN;
        int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(9, (int) (depth * 10) + JITTER[col % JITTER.length]));
        int c = BODY.charAt(r) - '0';
        if (dpx < 1) c = EDGE.charAt(col % EDGE.length()) - '0';
        else if (r == 4 || r == 5) {
            char ch = REFLECT[r - 4].charAt(col % REFLECT[0].length());
            if (ch != '.') c = ch - '0';
        }
        // The gleam, from the tail (s = 1) to the head
        int g = (int) Math.floor(a - (1 - k * 1.8f) * len + GLEAM[0].length() / 2f);
        if (g >= 0 && g < GLEAM[0].length() && (int) dpx < GLEAM.length && k < 0.55f) {
            char ch = GLEAM[(int) dpx].charAt(g);
            if (ch != '.') return ch - '0';
        }
        if (dpx < 1) return Math.min(6, c + (k > 0.5f ? 2 : 0));
        return Math.min(6, c + (int) (k * 2.6f));
    }
}
