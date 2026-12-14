package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The holy blade's hand-drawn swing: a cut of dawn light. A white-hot outer edge, then lemon, gold
 * and amber inward to a copper rim (the blade's own outline). Across the band, slanting back toward
 * the tail, thin sunrays a step brighter than the body. It fades from the copper rim outward and
 * cools a step at a time; the rays outlast the body for a moment, shrinking toward the edge, and the
 * light leaves as small gold sparkles that drift out past the edge, the way light rises.
 */
public final class HolyPixels {
    /** White, warm white, cream, lemon, gold, amber, copper, burnt copper, deep copper. */
    public static final int[] PAL = {0xFFFFFF, 0xFFFDE8, 0xFFF6B8, 0xFFF070, 0xF2D044, 0xE6AE2A, 0xC8862A, 0x9A5A30,
            0x6A3A2E};
    /** A sparkle: rows out from the centre, read as palette digits. */
    private static final String[] STAR = {".3.", "302", ".3."};

    private HolyPixels() {}

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    /**
     * One texel of the swing. {@code a}: texels from the head; {@code dpx}: texels in from the outer
     * edge; {@code t}: clip time; {@code pass}: when the tip crossed this column; {@code clear}:
     * shorter lives near the crosshair. Returns a palette index or NaN.
     */
    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        int sd = st.seed() * 173, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float L = (240 + 160 * (1 - s)) * life * clear, k = tau / L;
        // The sparkles: light leaving the band, drifting out past the edge and back along the cut
        if (k > 0.4f) {
            for (int cx = (int) Math.floor((a - 8) / 6); cx <= (int) Math.floor((a + 2) / 6); cx++) {
                for (int cy = 0; cy < 4; cy++) {
                    if (h32(cx, cy, sd + 41) > 0.3f) continue;
                    float born = 0.45f + 0.35f * h32(cx, cy, sd + 42), q = (k - born) / 0.55f;
                    if (q < 0 || q >= 1) continue;
                    int x0 = cx * 6 + (int) Math.floor(h32(cx, cy, sd + 43) * 4) + (int) Math.floor(q * (2 + 3 * h32(cx, cy, sd + 44)));
                    int y0 = cy * 3 + 1 - (int) Math.floor(q * (4 + 6 * h32(cx, cy, sd + 45)));
                    int r = id - y0, c = ia - x0;
                    if (q < 0.45f) {
                        if (r < -1 || r > 1 || c < -1 || c > 1) continue;
                        char ch = STAR[r + 1].charAt(c + 1);
                        if (ch == '.') continue;
                        int v = ch - '0';
                        return q < 0.25f ? v : v + 1;
                    }
                    if (r == 0 && c == 0) return q < 0.75f ? 3 : 4;
                }
            }
        }
        if (dpx < 0 || a > len) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        // The head: a white point while the cut is still running
        if (a < 3 && dpx < 3 && t < cut + 40) {
            float m = a + dpx;
            if (m < 1.6f) return 0;
            if (m < 3) return 1;
        }
        float dd = dpx / Math.max(1, w);
        // Cooling: a palette step at a time once the band starts to go
        int cool = k < 0.3f ? 0 : k < 0.5f ? 1 : k < 0.7f ? 2 : 3;
        // The rays: thin slanting lines every few texels, from the edge inward
        int a0 = 2, P = 8, i = 0;
        while (i < 80) {
            P = 7 + (int) Math.floor(5 * h32(i, sd, 7));
            if (a < a0 + P) break;
            a0 += P;
            i++;
        }
        float vx = a0 + 2 + dpx * 0.55f, o = a - vx;
        float reach = 0.8f * (1 - clamp((k - 0.55f) / 0.5f));
        boolean ray = h32(i, sd, 9) < 0.8f && o >= -0.5f && o < 0.5f && dd < reach && dpx >= 1;
        // The body goes from the copper rim outward, with a ragged front
        float n = vnoise(a / 4, dpx / 2.5f, sd + 3);
        float front = 1.05f - clamp((k - 0.25f) / 0.5f) - 0.22f * (n - 0.5f) - 0.15f * s;
        boolean body = dd < front;
        if (!body) {
            if (!ray) return Float.NaN;
            return Math.min(8, (dd < 0.35f ? 2 : 3) + cool);
        }
        if (ray) return Math.min(8, (dd < 0.35f ? 1 : 2) + cool);
        int v;
        if (dpx < 1) v = s < 0.5f ? 0 : 1;
        else if (dpx < 2) v = s < 0.35f ? 1 : 2;
        else if (dpx >= w - 1 && w >= 4) v = 6;
        else {
            v = dd < 0.3f ? 3 : dd < 0.55f ? 4 : 5;
            if (dpx >= 2.5f) v += n > 0.72f ? -1 : n < 0.3f ? 1 : 0;
            if (s > 0.7f) v++;
            v = Math.max(3, Math.min(6, v));
        }
        return Math.min(8, v + cool);
    }
}
