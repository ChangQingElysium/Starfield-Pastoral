package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * Neptune's glaive's hand-drawn swing: a breaking wave. Brightest to darkest: the foam lip along
 * the outer edge with a white crest at the head; hand-drawn curls hanging off a row of uneven
 * crests; the body, lit at the face and deepening inward in clumps, with two or three broken streaks
 * flowing to the tail; a ragged foam back; then the break, where foam lace spreads in from the lip,
 * the water draws back outward and a few bubbles pop one by one; and drops thrown off the back.
 *
 * <p>Mirrors {@code wavePixel} in {@code build/work/weapon-vfx-craft/preview/neptune_paint.js}.
 */
public final class NeptunePixels {
    /** White, foam, pale aqua, aqua, sea blue, mid blue, deep blue, navy, abyss. */
    public static final int[] PAL = {0xFFFFFF, 0xE2FFF8, 0xA6F0E8, 0x6AD4E6, 0x45ACE0, 0x3A86CC, 0x2F64AA, 0x24498A,
            0x1A3266};
    /** Hand-drawn curls: rows are texels in from the edge, columns run from the crest toward the head. */
    private static final String[] CURL_BIG = {"1001...", "21201..", "327.01.", "438..1.", "4588.2.", "5678...", "56776.."};
    private static final String[] CURL_SMALL = {"101..", "2101.", "37.1.", "466.."};

    private NeptunePixels() {}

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
        if (dpx < 0 || a < 0 || a > len) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float s = a / len, L = (190 + 150 * (1 - s)) * st.life() * clear, k = tau / L;
        int sd = st.seed() * 137, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        // The crest at the head
        if (a < 3.5f && dpx < 3 && t < cut + 40) {
            float m = a + dpx;
            if (m < 1.6f) return 0;
            if ((a < 0.9f || dpx < 0.9f) && m < 3.2f) return 1;
        }
        // The crests: each one falls slowly toward the tail; its head side carries a hand-drawn curl.
        // Soon after the blade has passed the wave breaks: the curl goes and the lip's foam is flung ahead.
        float y = 0;
        if (s < 0.85f && w >= 5) {
            int i = 0;
            float a0 = 4;
            int hit = -1;
            while (i < 60) {
                boolean big = w >= 12 && h32(i, sd, 72) > 0.3f;
                float P = (big ? 16 : 12) + (float) Math.floor(5 * h32(i, sd, 71)), c = a0 - a;
                if (hit < 0 && a0 < len * 0.85f && c > -1.5f && c < 10) {
                    if (k < 0.4f) {
                        String[] S = big ? CURL_BIG : CURL_SMALL;
                        int ci = (int) Math.floor(c + 1);
                        if (id < S.length && ci >= 0 && ci < S[0].length()) {
                            char ch = S[id].charAt(ci);
                            if (ch != '.') hit = ch - '0';
                        }
                    } else if (k < 0.8f) {
                        float q = (k - 0.4f) / 0.4f;
                        for (int j = 0; j < (big ? 4 : 2); j++) {
                            if (h32(i, j, sd + 53) < 0.3f) continue;
                            int px = (int) Math.floor(a0 - 2 - j * 0.7f - q * (4 + 5 * h32(i, j, sd + 51)));
                            int py = (int) Math.floor(j * 0.6f + q * q * (2 + 3 * h32(i, j, sd + 52)));
                            if (ia == px && id == py) {
                                hit = q < 0.4f ? 0 : q < 0.7f ? 1 : 2;
                                break;
                            }
                        }
                    }
                }
                if (a >= a0 && a < a0 + P) y = (big ? 7 : 4) * (1 - s * 0.6f) * (float) Math.pow((a - a0) / P, 0.75);
                if (a0 > a + 12) break;
                a0 += P;
                i++;
            }
            if (hit >= 0) return hit;
        }
        if (dpx < y) return Float.NaN;
        float dd = dpx - y, wb = w - y;
        // Spray, in the empty band behind the body
        if (dpx >= w - 0.3f) {
            float spray = st.spray();
            int cx = (int) Math.floor(a / 6);
            for (int j = 0; j < 2; j++) {
                if (h32(cx, j, sd + 62) < 1 - 0.22f * spray) continue;
                float born = 10 + 50 * h32(cx, j, sd + 63), q = (tau - born) / (L * 0.85f);
                if (q < 0 || q >= 1) continue;
                int x0 = cx * 6 + (int) Math.floor(h32(cx, j, sd + 64) * 6) + (int) Math.floor(q * 3);
                float yy = w + 0.5f + (1.5f + 6 * h32(cx, j, sd + 65)) * (float) Math.sqrt(q);
                if (ia == x0 && id == (int) Math.floor(yy)) return q < 0.35f ? 0 : q < 0.7f ? 2 : 4;
            }
            return Float.NaN;
        }
        if (k >= 0.9f) return bubble(a, dpx, w, k, ia, id, sd);
        // The draw-back: water leaves from the inside out while foam spreads in from the lip
        float rag = (vnoise(a / 3, 1.5f, sd + 3) - 0.5f) * 0.35f, back = clamp((k - 0.4f) / 0.5f + rag * clamp(k * 2));
        float inner = y + wb * (1 - back), foamD = 1 + wb * 0.7f * clamp((k - 0.12f) / 0.45f);
        if (dpx >= inner) return bubble(a, dpx, w, k, ia, id, sd);
        // The lip: one line of foam along the crests
        if (dd < 1) {
            if (k > 0.7f) return bubble(a, dpx, w, k, ia, id, sd);
            if (s > 0.6f && ia % 3 == 0) return Float.NaN;
            return a < 6 ? 0 : s < 0.3f ? (k < 0.3f ? 0 : 1) : s < 0.55f ? 1 : 2;
        }
        // Foam lace spreading in from the lip
        if (dd < foamD) {
            float f = vnoise(a / 2.2f, dd / 1.6f, sd + 11 + (int) Math.floor(t / 60));
            if (f > 0.52f) return f > 0.72f && dd < 3 ? 0 : 1;
            if (f > 0.4f) return 2;
            float b = bubble(a, dpx, w, k, ia, id, sd);
            if (!Float.isNaN(b)) return b;
        }
        // The back: a ragged foam edge
        if (dpx >= inner - 1.2f && inner - y > 2.5f) {
            float e = h32(ia, id, sd + 31);
            if (e < 0.55f) return e < 0.2f ? 1 : 2;
        }
        // The body: one bright row of lit face, deepening inward; two or three streaks flowing to the tail
        float d = dd / Math.max(1, wb);
        if (dd < 2.2f) return s < 0.5f ? 2 : 3;
        for (int i = 0; i < 3; i++) {
            float lane = wb * (0.32f + 0.2f * i) + (float) Math.sin(a / 9 + i * 2.1f + sd) * 0.6f;
            if (Math.abs(dd - lane) >= 0.55f || d > 0.85f) continue;
            float Q = 9 + 3 * i, u = ((a + tau * 0.05f + i * 7) % Q + Q) % Q;
            if (u < 3 + i) return d < 0.5f ? 2 : 3;
        }
        float v = vnoise(a / 6, dd / 2.4f, sd + 5), c = 3 + d * 3.4f + (v - 0.5f) * 1.8f + Math.max(0, s - 0.55f) * 2;
        return Math.max(3, Math.min(7, Math.round(c)));
    }

    /** The bubbles left once the wave has broken; each flashes white just before it pops. */
    private static float bubble(float a, float dpx, float w, float k, int ia, int id, int sd) {
        if (k < 0.62f || dpx > w * 0.85f) return Float.NaN;
        int cx = (int) Math.floor(a / 4), cy = (int) Math.floor(dpx / 3);
        if (h32(cx, cy, sd + 81) < 0.68f) return Float.NaN;
        int bx = cx * 4 + (int) Math.floor(h32(cx, cy, sd + 82) * 4), by = cy * 3 + (int) Math.floor(h32(cx, cy, sd + 83) * 3);
        if (ia != bx || id != by) return Float.NaN;
        float end = 0.95f + 0.45f * h32(cx, cy, sd + 84);
        if (k >= end) return Float.NaN;
        return end - k < 0.06f ? 0 : h32(cx, cy, sd + 85) < 0.5f ? 1 : 2;
    }
}
