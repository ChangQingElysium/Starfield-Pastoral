package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The cutlass's hand-drawn swing, "sea water" (弯刀/刀光/art.py, ported line by line from ref.py): a band of sea, warm
 * white foam on the edge, sea green into deep blue toward the back. The foam curls into the band column by column
 * ({@link #FOAM}), a dark cell pressed under each deep curl. The curled-in foam goes first, back to sea with a few
 * drops left ({@link #DROPS}); then the band deepens a step and goes from the tip back.
 */
public final class WanePixels {
    /** Deep sea violet, blue, deep teal, teal, sea green, light sea green, pale aqua, foam white. */
    public static final int[] PAL = {0x16183E, 0x1B3264, 0x1C5384, 0x23799E, 0x3A9FB0, 0x6CC4C0, 0xA8E4D8, 0xEEF8F0};
    private static final String BODY = "766555444332";
    private static final int[] JITTER = {0, 0, 1, 0, -1, 0, 0, 0, 1, 1, 0, 0, -1, 0, 0, 1, 0, 0, -1, -1, 0, 0, 1, 0};
    /** How many rows deep the edge foam curls in, column by column along the band. */
    private static final int[] FOAM = {1, 1, 2, 3, 3, 2, 1, 1, 1, 1, 2, 4, 4, 3, 2, 1, 1, 2, 2, 1, 1, 1, 3, 3, 2, 1, 1, 1, 2, 1};
    private static final int CURL = 3;
    /** The drops left as the curled foam goes, one 6 × 4 tile. */
    private static final String[] DROPS = {"1.....", "...1..", "......", ".1...1"};

    private WanePixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        int sd = st.seed() * 211;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((380 + 220 * (1 - s)) * life * clear);
        int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (dpx / w * 12) + JITTER[(int) a % JITTER.length]));
        int c = BODY.charAt(r) - '0';
        int depth = w >= 6 ? FOAM[(int) a % FOAM.length] : 1;
        int row = (int) dpx;
        boolean foam = row < depth;
        int body = c;
        if (foam) c = row == 0 || row < depth - 1 ? 7 : 6;
        else if (row == depth && depth >= CURL) c = 3;
        // the curled-in foam goes first: back to sea, a few drops left a moment
        if (foam && row >= 1 && k > 0.3f) c = k < 0.55f && DROPS[row % 4].charAt((int) a % 6) == '1' ? 7 : body;
        // the band goes from the tip back, a step darker just before
        float gone = 0.62f + 0.33f * (1 - s) + 0.08f * h32((int) a / 5, 2, sd);
        if (k > gone) return Float.NaN;
        if (k > gone - 0.15f) return Math.max(0, c - 2);
        return k < 0.4f ? c : Math.max(1, c - 1);
    }
}
