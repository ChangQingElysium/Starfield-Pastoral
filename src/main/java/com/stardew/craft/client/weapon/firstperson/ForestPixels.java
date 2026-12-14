package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The forest sword's hand-drawn swing: the cut grows into half of a long leaf. Along the outer edge
 * the woody midrib (a pale line, then straw to ochre to dry brown) with a cream bud at the head; in
 * from it the lit body deepening to forest green in clumps; side veins slanting back toward the
 * tail, each lit on one side and shaded on the other; a serrated rim, one tooth per vein, outlined;
 * now and then a sprout drawn off the rim. Then the leaf turns, from the inside out and the tail to
 * the head, green to yellow to straw, and breaks into flakes that drift inward and down, rusting.
 *
 * <p>Mirrors {@code leafPixel} in {@code build/work/weapon-vfx-craft/preview/forest_paint.js}.
 */
public final class ForestPixels {
    /** Cream, butter, lime, spring, leaf, deep, forest, teal-dark, slate; straw, ochre, dry brown, bark. */
    public static final int[] PAL = {0xFFFCE4, 0xF3E996, 0xCFE06C, 0x97CC55, 0x62B04A, 0x3F8F4C, 0x2D6E4E, 0x234F4C,
            0x1B3747, 0xDCCB6A, 0xB5973E, 0x80653A, 0x4E3E30};
    /** Turning: the greens one step at a time to yellow, then to straw and brown. */
    public static final int[] YELLOW = {0, 1, 1, 2, 3, 4, 5, 6, 7};
    public static final int[] DRY = {9, 9, 9, 9, 10, 10, 11, 11, 12};
    /** A sprout off the rim: rows in from the rim, columns toward the tail; the stalk leaves top left. */
    private static final String[] SPROUT = {"7......", ".7.77..", "..7237.", ".72134.", ".731447", "..74157", "...7787"};
    private static final String[] BUD = {"3.", ".4"};
    private static final String[][] FLAKES = {{".34.", "2115", ".45."}, {"23.", "314", ".45"}, {".3.", "213", ".14", "..5"}};

    private ForestPixels() {}

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    /** {@code idx} turned by {@code q} (0 green, past a third yellow, past two thirds dry). */
    public static int age(int idx, float q) {
        if (idx > 8 || q < 0.34f) return idx;
        return q < 0.67f ? YELLOW[idx] : DRY[idx];
    }

    private static int digit(String row, int c) {
        char ch = row.charAt(c);
        return ch == '.' ? -1 : ch - '0';
    }

    /**
     * One texel of the swing. {@code a}: texels from the head; {@code dpx}: texels in from the outer
     * edge; {@code t}: clip time; {@code pass}: when the tip crossed this column; {@code clear}:
     * shorter lives near the crosshair. Returns a palette index or NaN.
     */
    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0 || a < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        int sd = st.seed() * 131, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float L = (210 + 170 * (1 - s)) * life * clear, k = tau / L;
        // The flakes: the body breaks into pieces that drift inward and toward the tail
        if (k > 0.55f) {
            for (int cx = (int) Math.floor((a - 9) / 4); cx <= (int) Math.floor(a / 4); cx++) {
                for (int cy = Math.max(0, (int) Math.floor((dpx - 12) / 3)); cy <= (int) Math.floor(dpx / 3); cy++) {
                    if (h32(cx, cy, sd + 41) > 0.2f) continue;
                    float born = 0.6f + 0.3f * h32(cx, cy, sd + 42), q = (k - born) / 0.5f;
                    if (q < 0 || q >= 1) continue;
                    int x0 = cx * 4 + (int) Math.floor(h32(cx, cy, sd + 43) * 3) + (int) Math.floor(q * (3 + 5 * h32(cx, cy, sd + 44)));
                    int y0 = cy * 3 + (int) Math.floor(q * q * (5 + 7 * h32(cx, cy, sd + 45)) + q * 2);
                    String[] F = FLAKES[(int) Math.floor(h32(cx, cy, sd + 46) * 3)];
                    int r = id - y0, c = ia - x0;
                    if (r < 0 || r >= F.length || c < 0 || c >= F[0].length()) continue;
                    int ch = digit(F[r], c);
                    if (ch < 0) continue;
                    return q < 0.35f ? age(ch, 0.5f) : q < 0.7f ? DRY[ch] + (ch > 3 ? 1 : 0) : (ch > 3 ? 12 : 11);
                }
            }
        }
        if (a > len) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        // The bud at the head
        if (a < 3.5f && dpx < 3 && t < cut + 40) {
            float m = a + dpx;
            if (m < 1.6f) return 0;
            if ((a < 0.9f || dpx < 0.9f) && m < 3.2f) return 1;
        }
        // Vein segments: each holds one side vein and one tooth
        int a0 = 3, P = 10, i = 0;
        while (i < 80) {
            P = 9 + (int) Math.floor(6 * h32(i, sd, 7));
            if (a < a0 + P) break;
            a0 += P;
            i++;
        }
        float f = (a - a0) / P;
        boolean big = w >= 9;
        float tooth = big ? 3.4f * (1 - f) * (1 - f) : 0, edge = w - (big ? 3.4f : 0) + tooth;
        // Turning: from the inside out and from the tail to the head
        float dryN = vnoise(a / 5, dpx / 3, sd + 9);
        float q = clamp((k - 0.45f) / 0.3f + 0.3f * (dpx / w) + 0.25f * s + 0.25f * (dryN - 0.5f));
        boolean gone = k > 0.6f && k - 0.6f > 0.4f * h32((int) Math.floor(a / 4), (int) Math.floor(dpx / 3), sd + 47) + 0.05f;
        // Sprouts off the rim
        if (dpx >= edge) {
            if (!big || s < 0.12f || s > 0.72f || h32(i, sd, 31) < 0.55f || gone) return Float.NaN;
            float grow = tau / 60;
            int sx = (int) Math.floor(a0 - 1), sy = (int) Math.floor(w - 3.4f), r = id - sy, c = ia - sx;
            if (grow < 1) {
                if (r >= 0 && r < 2 && c >= 0 && c < 2) {
                    int ch = digit(BUD[r], c);
                    if (ch >= 0) return age(ch, q);
                }
                return Float.NaN;
            }
            if (r < 0 || r >= SPROUT.length || c < 0 || c >= SPROUT[0].length()) return Float.NaN;
            int ch = digit(SPROUT[r], c);
            return ch < 0 ? Float.NaN : age(ch, q);
        }
        if (gone) return Float.NaN;
        // The midrib
        if (dpx < 1) {
            if (s > 0.62f && ia % 3 == 0) return Float.NaN;
            int v = a < 6 ? 0 : s < 0.45f ? 1 : s < 0.7f ? 9 : 10;
            return q > 0.67f ? Math.max(v, 10) : v;
        }
        if (dpx < 2 && w >= 6) {
            if (s > 0.62f && ia % 3 == 1) return Float.NaN;
            int v = a < 5 ? 1 : s < 0.3f ? 9 : s < 0.62f ? 10 : 11;
            return q > 0.67f ? Math.max(v, 11) : v;
        }
        // The rim's outline
        if (dpx >= edge - 1) return age(8, q);
        // The body
        float dd = (dpx - 1) / Math.max(1, edge - 1);
        int base = dpx < (w >= 6 ? 3 : 2) ? (s < 0.5f ? 2 : 3) : dd < 0.18f ? 3 : dd < 0.45f ? 4 : dd < 0.75f ? 5 : 6;
        if (dpx >= 3) {
            float n = vnoise(a / 5, dpx / 2.2f, sd + 3);
            base += n > 0.74f ? -1 : n < 0.34f ? 1 : 0;
            if (s > 0.6f) base += 1;
        }
        // Side veins slanting from the midrib toward the tail, fainter inward, stopping short of the rim
        if (dpx >= 3) {
            float vx = a0 + 1 + (dpx - 2) * 0.9f, stop = edge * (0.62f + 0.25f * h32(i, sd, 13));
            if (dpx < stop) {
                float o = a - vx;
                if (o >= -0.5f && o < 0.5f) base = dpx < stop * 0.5f ? 2 : 3;
                else if (o >= 0.5f && o < 1.5f) base = Math.min(8, base + 1);
            }
        }
        return age(Math.max(2, Math.min(8, base)), q);
    }
}
