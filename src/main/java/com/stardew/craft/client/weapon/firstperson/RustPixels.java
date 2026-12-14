package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The rusty sword's hand-drawn swing (「锈花」's blade), one per cut. Ported line for line from
 * {@code 生锈的剑/刀光/ref.py}; the grids are {@code 刀光/art.py}'s.
 * <ul>
 * <li>A dull steel band: a bright edge line on the tip's side, light, mid and dark steel towards the hilt, the
 * boundaries stepping a texel column by column, a whetstone scratch every eight to thirteen texels.</li>
 * <li>The edge is notched every five to eight texels (three hand shapes in turn), rust showing at the bottom of each
 * notch; rust blotches sit along the band's back, more towards the tail. The drag trails a string of rust powder off
 * the back. The tetanus strike's band is wider, its notches deeper, and rust spreads over it from the tail.</li>
 * <li>It goes as old steel does: the steel darkens to slate and breaks away in two-by-two patches; the rust stays
 * longest, then drops off the band two or three texels and is gone.</li>
 * </ul>
 */
public final class RustPixels {
    static final int HACK = 0, DRAG = 1, RISE = 2, STRIKE = 3;
    /** 0 cold white; steel: 1 bright edge, 2 light, 3 mid, 4 dark, 5 slate, 6 deep slate; rust: 7 fresh, 8 rust,
     * 9 brown, 10 dark. */
    public static final int[] PAL = {0xF2F4F6, 0xD8DADF, 0xB4B7BE, 0x9497A0, 0x6E717C, 0x4E505A, 0x363842, 0xD0763A, 0xA9542A, 0x7A3A22, 0x4E2A1E};
    private static final String BODY = "122333344455";
    private static final int[] JITTER = {0, 1, 0, 0, -1, 0, 1, 1, 0, -1, 0, 0, 1, 0, -1, -1, 0, 0, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, 0, 1, -1};
    private static final String[][] SCRATCH = {{".....", ".....", "..2..", ".2.3.", "2.3..", ".3...", ".....", ".....", ".....", ".....", ".....", "....."}, {".....", ".....", ".....", "...2.", "..23.", ".23..", ".3...", ".....", ".....", ".....", ".....", "....."}, {".....", ".....", ".....", ".....", ".....", "...2.", "..2.4", ".2.4.", "..4..", ".....", ".....", "....."}};
    private static final int[] SCRATCH_GAPS = {9, 13, 11, 8, 12, 10};
    private static final String[][] NOTCH = {{"exxxe", ".exe.", "..R.."}, {"exxe.", ".eRe.", ".R..."}, {"exxxxe", "..exe.", "..eR..", "...R.."}};
    private static final String[][] NOTCH_DEEP = {{"exxxxe", ".exxxe", "..exe.", "..eRe.", "...R.."}, {"exxxe.", ".exxe.", ".exe..", "..R...", "..R..."}, {"exxxxxe", "..exxe.", "..exe..", "...R...", "......."}};
    private static final int[] NOTCH_GAPS = {6, 8, 5, 7, 6, 5, 8, 7};
    private static final String[][] SPECK = {{".87.", "8798", ".98."}, {"787.", "8989", ".99."}, {"..7", ".78", "898", ".9."}, {".78.", "7898", "99.."}};
    /** Per cut: which blotch (index into {@link #SPECK}) sits where along the band (0 head .. 1 tail). */
    private static final int[][] SPECK_KIND = {{0, 3, 2, 1, 0}, {2, 0, 1}, {0, 1, 2, 3, 0, 1, 2}, {0, 3, 1, 2, 1, 3, 0}};
    private static final float[][] SPECK_AT = {{0.34f, 0.52f, 0.64f, 0.76f, 0.88f}, {0.42f, 0.62f, 0.82f}, {0.26f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f}, {0.3f, 0.44f, 0.56f, 0.66f, 0.76f, 0.86f, 0.94f}};
    private static final String[] POWDER = {"7..8.9...7.8..9..8.", "..9...8.7....9.7..."};
    private static final int[] STEEL_TO_RUST = {7, 7, 7, 8, 9, 10, 10};

    private RustPixels() {}

    /** Which piece of a run (and column in it) column {@code a} falls on, packed as piece * 16 + column, or -1. */
    private static int run(float a, int[] gaps, int width, int first) {
        int p = first, k = 0;
        while (p <= a) {
            if (a < p + width) return k * 16 + (int) (a - p);
            p += gaps[k % gaps.length] + width;
            k++;
        }
        return -1;
    }

    /** The notch under column {@code a}, packed as shape * 16 + column, or -1. */
    private static int notch(float a, boolean deep) {
        String[][] shapes = deep ? NOTCH_DEEP : NOTCH;
        int p = 2, k = 0;
        while (p <= a) {
            int wd = shapes[k % 3][0].length();
            if (a < p + wd) return (k % 3) * 16 + (int) (a - p);
            p += wd + NOTCH_GAPS[k % NOTCH_GAPS.length];
            k++;
        }
        return -1;
    }

    /** The blotch digit at row {@code back} in from the band's back and column {@code a}, or -1. */
    private static int speck(float a, int back, float len, int mode) {
        for (int i = 0; i < SPECK_KIND[mode].length; i++) {
            String[] g = SPECK[SPECK_KIND[mode][i]];
            int col = (int) Math.floor(a - SPECK_AT[mode][i] * len + g[0].length() / 2f);
            if (col < 0 || col >= g[0].length() || back < 0 || back >= g.length) continue;
            char ch = g[back].charAt(col);
            if (ch != '.') return ch - '0';
        }
        return -1;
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
        float k = tau / ((300 + 160 * (1 - s)) * life * clear);
        float patch = h32((int) a / 2, (int) dpx / 2, st.seed() * 191);
        float rustGone = 1.3f + 0.12f * patch, rustFall = 0.3f;
        // The drag's rust powder: two rows off the band's back
        if (mode == DRAG && dpx >= w && dpx < w + 2) {
            char ch = POWDER[(int) (dpx - w)].charAt((int) a % POWDER[0].length());
            if (ch == '.' || k > rustGone) return Float.NaN;
            return Math.min(10, ch - '0' + (int) (k / 0.5f));
        }
        // Rust blotches go last: they drop off the band two or three texels, then are gone
        if (k > rustGone) {
            if (k > rustGone + rustFall) return Float.NaN;
            int d = 1 + (int) ((k - rustGone) / rustFall * 3);
            if (dpx - d >= w) return Float.NaN;
            int c = speck(a, (int) (w - (dpx - d)) - 1, len, mode);
            return c < 0 ? Float.NaN : Math.min(10, c + 1);
        }
        if (dpx >= w) return Float.NaN;
        int sp = speck(a, (int) (w - dpx) - 1, len, mode);
        if (sp >= 0) return Math.min(10, sp + (int) (k / 0.45f));
        boolean deep = mode == STRIKE;
        int c = -1;
        int n = notch(a, deep);
        if (n >= 0) {
            String[] g = (deep ? NOTCH_DEEP : NOTCH)[n >> 4];
            if ((int) dpx < g.length) {
                char ch = g[(int) dpx].charAt(n & 15);
                if (ch == 'x') return Float.NaN;
                if (ch == 'R') return (deep ? 7 : 8) + (int) (k / 0.5f);
                if (ch == 'e') c = 1;
            }
        }
        if (c < 0) {
            int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (dpx / w * 12) + JITTER[(int) a % JITTER.length]));
            c = BODY.charAt(r) - '0';
            if (dpx < 1) c = 1;
            int sc = run(a, SCRATCH_GAPS, 5, 5);
            if (sc >= 0) {
                char ch = SCRATCH[(sc >> 4) % 3][r].charAt(sc & 15);
                if (ch != '.') c = ch - '0';
            }
        }
        // The strike: rust spreads from the tail forwards, two-by-two
        if (deep && (1 - s) + 0.25f * patch < k * 1.1f) {
            if (k > 0.95f + 0.25f * patch) return Float.NaN;
            return Math.min(10, STEEL_TO_RUST[c] + (int) (k / 0.5f));
        }
        // The steel darkens first (bright steel to slate), then breaks away in patches
        if (k > 0.85f + 0.25f * patch) return Float.NaN;
        return Math.min(6, c + (int) (k * 3.4f));
    }
}
