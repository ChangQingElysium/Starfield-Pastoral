package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The wooden blade's hand-drawn swing (「新芽」's blade), one per cut. Ported line for line from
 * {@code 木剑/刀光/ref.py}; the grids are {@code 刀光/art.py}'s.
 * <ul>
 * <li>A band of pale wood: a light edge line on the tip's side, light, mid and brown wood towards the hilt, the
 * boundaries stepping a texel column by column. Long grain lines run along it, drifting down a row at a time as
 * real grain does, and one knot sits mid-band.</li>
 * <li>The blessing's cut has small sprouts standing off the band's back.</li>
 * <li>It goes as old wood does: the grain darkens, the wood darkens, then it breaks into four-by-three splinters from
 * the tail forwards, each showing a pale broken corner the moment before it goes.</li>
 * </ul>
 */
public final class TimberPixels {
    static final int SWEEP = 0, SCOOP = 1, SPLIT = 2, BLESS = 3;
    /** 0 warm white; wood: 1 pale edge, 2 light, 3 mid, 4 brown, 5 dark, 6 deepest; leaf: 7 light, 8 mid, 9 dark. */
    public static final int[] PAL = {0xFFF6E0, 0xEAD4A2, 0xD2B07A, 0xB48A56, 0x8E663C, 0x664428, 0x442C1A, 0xBCD45A, 0x6CA238, 0x2F6A30};
    private static final String BODY = "122333344556";
    private static final int[] JITTER = {0, 0, 1, 0, -1, 0, 0, 1, 1, 0, -1, -1, 0, 0, 1, 0, 0, -1, 0, 1, 0, 0, -1, 0, 1, 1, 0, 0, -1, 0, 0, 0};
    private static final String[] GRAIN = {
            "................................................",
            "......llllll..............llll..................",
            "....................lllllll.....................",
            "..ggggggg.....................ggggg.............",
            ".........gggggggg..................gggggggg.....",
            ".................gggggg....................ggggg",
            "gg.....................ggggggggg................",
            "..gggggggggg........................gggggg......",
            "............GGGGGGGG......................GGGGGG",
            "GGGGGG..............GGGGGGGGGG..................",
            "..............................GGGGGGGG..........",
            "................................................"};
    private static final int[] WAVE = {0, 1, -1, 0};
    private static final String[] KNOT = {".GGG.", "GglgG", "GgllG", ".GGG."};
    private static final float[] KNOT_AT = {0.56f, 0.48f, 0.62f, 0.5f};
    private static final int[] KNOT_ROW = {5, 4, 5, 5};
    private static final int SPLINTER_W = 4, SPLINTER_H = 3;
    private static final String[] SPROUT = {".5.", "798", ".7."};
    private static final int[] SPROUT_GAPS = {13, 17, 11, 15};

    private TimberPixels() {}

    private static char grain(float a, int r) {
        int seg = (int) a / 48;
        int rr = r + WAVE[seg % WAVE.length];
        if (rr < 1 || rr > 10) return '.';
        return GRAIN[rr].charAt((int) a % 48);
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        float tau = t - pass;
        if (a < 0 || a > len || dpx < 0 || tau < 0) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        if (a < 2 && dpx < 2 && t < cut + 25) return 0;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        float k = tau / ((480 + 300 * (1 - s)) * life * clear);
        // The blessing's sprouts stand off the band's back; they brown before the band goes
        if (dpx >= w) {
            if (mode != BLESS || dpx >= w + 3 || k > 0.9f) return Float.NaN;
            int p = 8, i = 0;
            while (p + 3 <= a) p += 3 + SPROUT_GAPS[i++ % SPROUT_GAPS.length];
            if (a < p || a >= p + 3) return Float.NaN;
            char ch = SPROUT[(int) (dpx - w)].charAt((int) (a - p));
            if (ch == '.') return Float.NaN;
            return k < 0.6f ? ch - '0' : ch == '5' ? 5 : 4;
        }
        int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (dpx / w * 12) + JITTER[(int) a % JITTER.length]));
        int c = BODY.charAt(r) - '0';
        if (dpx < 1) c = 1;
        char ch = grain(a, r);
        int kc = (int) (KNOT_AT[mode] * len) - 2, kr = KNOT_ROW[mode] - 1;
        if (a >= kc && a < kc + 5 && r >= kr && r < kr + 4 && KNOT[r - kr].charAt((int) a - kc) != '.')
            ch = KNOT[r - kr].charAt((int) a - kc);
        if (ch == 'l') c = Math.max(1, c - 1);
        else if (ch == 'g') c = Math.min(6, c + 1);
        else if (ch == 'G') c = Math.min(6, c + 2);
        // Splinters: each block breaks off earlier the nearer the tail, its broken corner pale the moment before
        int bx = (int) a / SPLINTER_W, by = (int) dpx / SPLINTER_H;
        float gone = 0.95f - 0.35f * (1 - s) + 0.22f * h32(bx, by, st.seed() * 37);
        if (k > gone) return Float.NaN;
        if (k > gone - 0.12f) return (int) a % SPLINTER_W == 0 && (int) dpx % SPLINTER_H == 0 ? 2 : Math.min(6, c + 2);
        // The wood fades first: grain darkens, then the whole band
        return Math.min(6, c + (int) (k * 2.2f));
    }
}
