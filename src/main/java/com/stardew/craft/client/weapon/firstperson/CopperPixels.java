package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The dwarf dagger's hand-drawn swing (「铜脉」), one per mining move. Ported line for line from
 * {@code 矮人匕首/刀光/ref.py}; the grids are {@code 刀光/art.py}'s.
 * <ul>
 * <li>The band: a pale gold line on the tip's side (white gold while hot), then light copper, rose copper, deep copper
 * and plum-brown towards the hilt, the boundaries stepping a texel up or down column by column; a hammered facet (lit
 * lip, dark seam) every six to nine texels.</li>
 * <li>Chop: long hanging dendrites off the band's inner edge, twigs at right angles, molten tips that cool. Pry: short
 * dendrites, and the head of the band twisted over (light and dark sides swapped, a dark seam where it turns). Drill:
 * a thin band scored with a spiral forge line, no dendrites.</li>
 * <li>It does not fade: verdigris creeps in from the tail in two-by-two patches, and the green cracks and drops away,
 * the side away from the tip first.</li>
 * </ul>
 */
public final class CopperPixels {
    static final int CHOP = 0, HOOK = 1, JAB = 2;
    /** 0 white gold, 1 pale gold, 2 orange gold, 3 light copper, 4 rose copper, 5 deep copper, 6 plum-brown;
     * verdigris: 7 pale, 8 mid, 9 dark, 10 deep. */
    public static final int[] PAL = {0xFFF3C8, 0xFFD996, 0xFFB566, 0xE58A5C, 0xC4664A, 0x9A4840, 0x6E2F3A, 0xA8E6CF, 0x62BBA2, 0x3D867A, 0x2A5A58};
    private static final int[] PATINA = {7, 7, 8, 8, 8, 9, 10, 7, 8, 9, 10};
    private static final String BODY = "133344445556";
    private static final String[][] FACETS = {{"....", ".2..", ".23.", "..3.", "..4.", ".54.", ".5..", "....", "....", "....", "....", "...."}, {"....", "....", "2...", "23..", ".3..", ".34.", "..5.", "..5.", "..6.", "....", "....", "...."}, {"....", ".2..", ".2..", "..3.", "..3.", "..4.", "...5", "...5", "...6", "....", "....", "...."}};
    private static final int[] FACET_GAPS = {7, 9, 6, 8, 7, 6, 9, 8};
    private static final int[] JITTER = {0, 0, 1, 1, 0, -1, 0, 0, 1, 0, -1, -1, 0, 1, 0, 0, -1, 0, 1, 1, 0, 0, -1, 0, 0, 1, 0, -1, 0, 0, 1, 0};
    private static final String[] SPIRAL = {"2...5.", ".2...5", "5.2...", ".5.2..", "..5.2.", "...5.2"};
    private static final String[] D_LONG = {"..45..", "..45..", "54436.", "..45..", "..453X", "..45..", "X345..", "..45..", "..X..."};
    private static final String[] D_FORK = {"..45.", "..45.", ".X45.", "..453", "..4.X", "..4..", "..X.."};
    private static final String[] D_SHORT = {".45", ".45", "X4.", ".43", "..X"};
    private static final String[] D_HANG = {"..45...", "..45...", "..4536X", "..45...", "6345...", "..45...", "..45...", "..3.6X.", "..X...."};
    /** Per move: its dendrites and where they sit (0 head .. 1 tail), the band body's share of the width. */
    private static final String[][][] DENDRITES = {{D_HANG, D_LONG, D_FORK, D_HANG}, {D_SHORT, D_FORK, D_SHORT}, {}};
    private static final float[][] AT = {{0.22f, 0.42f, 0.6f, 0.76f}, {0.38f, 0.56f, 0.72f}, {}};
    private static final float[] BODY_SHARE = {0.66f, 0.7f, 1.0f};
    private static final float TWIST = 0.24f;

    private CopperPixels() {}

    /** Which facet (and column in it) texel column {@code a} falls on, packed as facet * 8 + column, or -1. */
    private static int facet(float a) {
        int p = 3, k = 0;
        while (p <= a) {
            if (a < p + 4) return k * 8 + (int) (a - p);
            p += FACET_GAPS[k % FACET_GAPS.length] + 4;
            k++;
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
        float wb = w * BODY_SHARE[mode];
        boolean twisted = mode == HOOK && s < TWIST;
        int c = -1;
        if (dpx < wb) {
            float v = dpx / wb;
            if (twisted) v = 1 - v;
            int r = Math.max(dpx >= 1 ? 1 : 0, Math.min(11, (int) (v * 12) + JITTER[(int) a % JITTER.length]));
            c = BODY.charAt(r) - '0';
            if (dpx < 1 && !twisted) c = tau < 80 && s < 0.6f ? 0 : 1;
            if (mode != JAB) {
                int f = facet(a);
                if (f >= 0) {
                    char ch = FACETS[(f >> 3) % 3][r].charAt(f & 7);
                    if (ch != '.') c = ch - '0';
                }
            } else if (dpx >= 1) {
                char ch = SPIRAL[Math.min(5, (int) (v * 6))].charAt((int) a % 6);
                if (ch != '.') c = ch - '0';
            }
            if (mode == HOOK && Math.abs(s - TWIST) * len < 1) c = 5;
        } else {
            float grow = tau / 11f;
            String[][] ds = DENDRITES[mode];
            for (int k = 0; k < ds.length && c < 0; k++) {
                String[] g = ds[k];
                int wd = g[0].length();
                float a0 = AT[mode][k] * len;
                int col = (int) Math.floor(a - a0 + wd / 2f), row = (int) Math.floor(dpx - wb);
                if (col < 0 || col >= wd || row < 0 || row >= g.length || row > grow) continue;
                char ch = g[row].charAt(col);
                if (ch == '.') continue;
                c = ch == 'X' ? (tau < 70 ? 0 : tau < 150 ? 2 : 3) : ch - '0';
            }
            if (c < 0) return Float.NaN;
        }
        // Oxidation from the tail forwards in two-by-two patches; the green cracks, then drops, away from the tip first
        float k = tau / ((320 + 140 * (1 - s)) * life * clear);
        float front = k * 1.5f - 0.25f, u = 1 - s;
        float patch = h32((int) a / 2, (int) dpx / 2, st.seed() * 191) * 0.3f;
        if (u + patch < front) {
            float gone = (front - u - patch) * 1.6f - (1 - Math.min(1, dpx / Math.max(1, w))) * 0.5f;
            if (gone > 0.55f) return Float.NaN;
            if (gone > 0.4f && (((int) a + (int) dpx) & 1) == 1) return 10;
            return PATINA[c];
        }
        if (k > 1.4f) return Float.NaN;
        return c;
    }
}
