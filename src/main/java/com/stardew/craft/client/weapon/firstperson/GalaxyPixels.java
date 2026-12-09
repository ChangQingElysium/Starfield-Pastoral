package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.stardew.craft.client.weapon.glow.PixelGrid;
import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

/**
 * The galaxy sword's hand-drawn pixels: the swing as a rift of night sky, the small skill's
 * star-rail and ring, and the judgement's plasma sheath, landing scars, light pillars, sky rift and
 * star disc. Shapes are hard pixels; only the light drawn around them is smooth.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/galaxy_paint.js}, function for function.
 */
public final class GalaxyPixels {
    /** White, ice white, ice cyan, sky blue, magenta, lilac, violet, indigo, night blue. */
    public static final int[] PAL = {0xFFFFFF, 0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0xE07CFF, 0xB46CFF, 0x8452E8, 0x5636B8,
            0x2E2275};
    /** Landing scars: white-hot through ice and blue to violet and deep purple; nothing grey. */
    public static final int[] IMPACT_PAL = {0xFFFFFF, 0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0x8E6CF0, 0x9450E2, 0x6E3CCA,
            0x4A2498, 0x2E1D62};
    /** The sheath's inner and outer flame ramps, brightest first. */
    public static final int[] SHEATH_INNER = {0xFFFFFF, 0xD8F6FF, 0x9EE6FF, 0x62C4FF, 0x4A9CF4, 0x4470E0, 0x4456C8};
    public static final int[] SHEATH_OUTER = {0x58B4FF, 0x4C8CF6, 0x6A66EE, 0x8650E6, 0x8A3ED8, 0x6A30C0, 0x4A2498,
            0x32196E};

    private GalaxyPixels() {}

    static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    static float easeOut(double q) {
        double k = 1 - clamp(q);
        return (float) (1 - k * k * k);
    }

    private static int put(int best, int i) {
        return best < 0 || i < best ? i : best;
    }

    // ---------------------------------------------------------------- swing

    /**
     * One texel of the swing. {@code a}: texels from the head; {@code dpx}: texels in from the outer
     * edge; {@code t}: clip time since the cut began; {@code pass}: when the tip crossed this column;
     * {@code clear}: shorter lives near the crosshair. Returns a palette index or NaN.
     */
    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0 || a < 0 || a > len) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w + 0.5f) return Float.NaN;
        float tau = t - pass, s = a / len, life0 = st.life() * clear, d = dpx / w;
        int sd = st.seed() * 131, n = st.tracks();
        int best = -1;
        // The rift: how long it stays and how it closes from the inside out.
        float nightLife = (130 + 110 * (1 - s)) * life0, k = tau / nightLife;
        float ragged = (vnoise(a / 2.5f, 3, sd + 31) - 0.5f) * 0.35f, open = 1 - k + ragged * Math.min(1, k * 3);
        boolean inRift = tau >= 0 && d < open && k < 1;
        // Comet head and the cutting edge.
        if (a < 3.5f && dpx < 3.5f && t < cut + 40) {
            float m = a + dpx;
            if (m < 1.6f) best = put(best, 0);
            else if ((a < 0.9f || dpx < 0.9f) && m < 3.4f) best = put(best, 1);
        }
        if (dpx < 1.2f) {
            float life = (120 + 80 * (1 - s)) * life0;
            int ai = (int) a;
            if (tau < life && !(s > 0.55f && ai % 3 == 0) && !(tau > life * 0.55f && (ai + (int) Math.floor(t / 20)) % 2 == 0)) {
                best = put(best, a < 5 ? 0 : s < 0.25f ? 1 : s < 0.5f ? 2 : 3);
            }
        }
        // Stars: born in the rift, they shine a little after it shuts.
        {
            int cx = (int) Math.floor(a / 4), cy = (int) Math.floor(dpx / 3);
            float r = h32(cx, cy, sd + 9);
            if (r > 0.55f) {
                int sx = cx * 4 + (int) Math.floor(h32(cx, cy, sd + 10) * 4), sy = cy * 3 + 1 + (int) Math.floor(h32(cx, cy, sd + 11) * 2);
                if ((int) Math.floor(a) == sx && (int) Math.floor(dpx) == sy && sy > 1 && sy < w - 0.5f) {
                    float born = 10 + 30 * h32(cx, cy, sd + 13), life = nightLife * (1.1f + 0.7f * h32(cx, cy, sd + 12));
                    if (tau > born && tau < life) {
                        boolean on = Math.sin(t / 38 + r * 40) > -0.35;
                        if (on || tau < nightLife) best = put(best, r > 0.85f ? 0 : r > 0.7f ? 1 : 2);
                    }
                }
            }
        }
        {
            int ci = (int) Math.floor(a / 13);
            if (h32(ci, sd, 21) > 0.35f) {
                int sx = ci * 13 + 4 + (int) Math.floor(h32(ci, sd, 22) * 5);
                float sy = Math.max(2.5f, w * (0.3f + 0.45f * h32(ci, sd, 23)));
                int dx = (int) Math.floor(a) - sx, dy = (int) Math.floor(dpx) - (int) Math.floor(sy);
                float born = 15 + 25 * h32(ci, sd, 25), life = nightLife * (1.3f + 0.5f * h32(ci, sd, 24));
                if (tau > born && tau < life && (dx == 0 || dy == 0) && Math.abs(dx) + Math.abs(dy) <= 2 && sy < w - 1) {
                    float q = (tau - born) / (life - born);
                    int arm = q < 0.3f || (q < 0.75f && Math.sin(t / 55 + ci) > 0) ? 2 : 1;
                    if (dx == 0 && dy == 0) best = put(best, q < 0.85f ? 0 : 1);
                    else if (Math.abs(dx) + Math.abs(dy) <= arm) best = put(best, h32(ci, sd, 26) < 0.5f ? 2 : 5);
                }
            }
        }
        if (!inRift) return best < 0 ? Float.NaN : best;
        // The lit lining just inside the edge.
        if (dpx < 2.3f) return put(best, s < 0.45f ? 4 : 5);
        // Dashed orbits that gather at both ends; a bead of light runs down each as the blade passes.
        for (int i = 0; i < n; i++) {
            float lag = 3 + i * 4, end = len * (0.92f - i * 0.16f);
            if (a < lag || a > end) continue;
            float at = w * (0.45f + 0.3f * i / Math.max(1, n - 1)) + (float) Math.sin(a / 8 + i * 2.3 + sd) * 0.5f * Math.min(1, w / 8);
            if (Math.abs(dpx - at) >= 0.55f) continue;
            float u = a - lag, p = 5 + 2 * i;
            if (u % p > p * 0.68f) continue;
            int c = i % 2 != 0 ? 3 : 5;
            if (t < cut + 80) {
                float g = end * clamp((t - i * 20) / (cut + 60));
                if (Math.abs(a - g) < 1.5f && g > 2) c = 1;
            }
            best = put(best, c);
        }
        // The night: the inner edge a step brighter, inside three clumped tones.
        float edge = open * w;
        if (dpx > edge - 1.1f) return put(best, 6);
        for (int j = 0; j < st.meteors(); j++) {
            float born = cut * (0.3f + 0.5f * h32(j, sd, 41)), lane = w * (0.35f + 0.45f * h32(j, sd, 42));
            float a0 = len * 0.15f * h32(j, sd, 43), hd = a0 + (t - born) * 0.32f;
            if (t > born && Math.abs(dpx - lane - (a - hd) * 0.12f) < 0.6f && a <= hd && a > hd - 6) {
                best = put(best, hd - a < 1 ? 0 : hd - a < 3 ? 2 : 3);
            }
        }
        float v = vnoise(a / 5, dpx / 3, sd + 5), v2 = vnoise(a / 2, dpx / 1.5f, sd + 7);
        if (v > 0.58f && v2 > 0.74f) return put(best, v2 > 0.84f ? 4 : 5);
        return put(best, v > 0.64f ? (v2 > 0.52f ? 6 : 7) : v > 0.4f ? 7 : 8);
    }

    // ---------------------------------------------------------------- star-rail (small skill)

    /** The rail: its offset from the eye, length in blocks and rows; the ring ahead of the blade. */
    public static final float RAIL_X = -0.08f, RAIL_Y = -0.5f, RAIL_Z0 = -0.3f, RAIL_LEN = 4.8f;
    public static final int RAIL_ROWS = 15, GATE_W = 64;
    public static final float GATE_X = 0.1f, GATE_Y = -0.3f, GATE_Z = -1.05f;

    public static float railClose(float s) {
        return 230 + 150 * s;
    }

    /** One texel of the rail. {@code a}: texels from its start; {@code j}: row; {@code t}: ms since the cast. */
    public static float rail(float a, int j, float t, float len, int rows, int seed) {
        return rail(a, j, t, 10 + 45 * clamp(a / len), 45, len, rows, seed);
    }

    /** When the rail laid over {@code pace} ms starts to close at {@code s} along it. */
    public static float railClose(float s, float pace) {
        return 230 + (105 + pace) * s;
    }

    /**
     * One texel of a rail laid behind a dash: {@code o} is when the caster passed it, {@code pace}
     * how long the whole rail took to lay.
     */
    public static float rail(float a, int j, float t, float o, float pace, float len, int rows, int seed) {
        float s = clamp(a / len);
        if (t < o) return Float.NaN;
        float age = t - o, cj = (rows - 1) / 2f, dv = j - cj, v = Math.abs(dv), c0 = Math.max(railClose(s, pace), o + 140),
                close = clamp((t - c0) / 160);
        int cell = (int) Math.floor(a / 9);
        int sa = cell * 9 + (int) Math.floor(4 * h32(cell, 1, seed));
        long sr = Math.round((h32(cell, 2, seed) - 0.5) * (rows - 6));
        boolean big = h32(cell, 5, seed) > 0.72f;
        if (h32(cell, 3, seed) > 0.4f) {
            int da = (int) Math.floor(a) - sa;
            float dj = j - cj - sr, end = railClose(sa / len, pace) + 160 + 110 + 220 * h32(cell, 4, seed);
            if (t > o + 18 && t < end && (t < c0 + 80 || Math.sin(t / 37 + cell * 2.3) > -0.3)) {
                if (da == 0 && dj == 0) return h32(cell, 6, seed) > 0.5f ? 0 : 1;
                if (big && Math.abs(da) + Math.abs(dj) == 1) return t < c0 ? 2 : 3;
            }
        }
        if (close >= 1) {
            if (v < 0.5f && t < c0 + 240 && ((int) Math.floor(a / 2) + (int) Math.floor(t / 20)) % 3 != 0) return t < c0 + 200 ? 2 : 3;
            return Float.NaN;
        }
        float taper = (float) Math.pow(Math.sin(Math.PI * s), 0.45), rag = (vnoise(a / 3, dv > 0 ? 1 : 5, seed + 3) - 0.5f) * 1.6f;
        float openK = clamp(age / 45), hw = ((cj + 0.5f) * taper + rag * taper) * openK * (1 - close);
        if (t < 70 && v < 1.2f && age < 14) return age < 6 ? 0 : 1;
        if (hw < 0.6f || v > hw) return Float.NaN;
        if (v > hw - 1) return age < 40 ? 0 : t > c0 ? 3 : age < 130 ? 1 : 2;
        if (v > hw - 2) return vnoise(a / 4, t / 90, seed + 7) > 0.5f ? 4 : 5;
        long tr = Math.round(2.2 * taper);
        if (tr >= 1 && Math.abs(v - tr) < 0.5f) {
            int u = (int) Math.floor(a - t * 0.35f + (dv > 0 ? 3 : 0));
            if (Math.floorMod(u, 8) < 3) return dv > 0 ? 2 : 5;
        }
        float nv = vnoise((a + t * 0.05f) / 4, j / 2.5f, seed + 11);
        if (nv > 0.6f && vnoise(a / 2, j, seed + 13) > 0.72f) return 4;
        return nv > 0.62f ? 6 : nv > 0.38f ? 7 : 8;
    }

    /** The ring ahead of the blade the caster dashes through, {@code w} wide, at {@code t} ms. */
    public static void gate(PixelGrid g, float t, int seed) {
        int w = g.w;
        if (t < 0 || t > 300) return;
        float c = w / 2f, r = 11 + 9 * easeOut(t / 80), rot = t * 0.004f;
        int n = (int) Math.ceil(r * 7);
        for (int i = 0; i < n; i++) {
            double th = (double) i / n * 6.2832;
            int seg = (int) Math.floor((th * r + t * 0.09) / 4);
            if (t > 70 && seg % 3 == 0) continue;
            if (t > 200 && h32(seg, 9, seed) < (t - 200) / 100) continue;
            double lit = Math.cos(th - 0.8);
            g.set(c + Math.cos(th) * r, c - Math.sin(th) * r, t < 30 ? 0 : lit > 0.55 ? 1 : lit > -0.2 ? 2 : lit > -0.7 ? 3 : 5);
            if (t < 130 && seg % 2 == 0) g.set(c + Math.cos(th) * (r - 2), c - Math.sin(th) * (r - 2), 6);
        }
        if (t < 240) {
            for (int k = 0; k < 4; k++) {
                double ph = rot + k * 1.5708, x = c + Math.cos(ph) * r, y = c - Math.sin(ph) * r;
                int arm = t < 150 ? 2 : 1;
                g.set(x, y, 0);
                for (int d = 1; d <= arm; d++) {
                    int col = d < 2 ? 1 : 2;
                    g.set(x + d, y, col);
                    g.set(x - d, y, col);
                    g.set(x, y + d, col);
                    g.set(x, y - d, col);
                }
            }
        }
    }

    /** A streak of starlight: white head, then ice white, ice cyan, sky blue and lilac. */
    public static float streak(float a) {
        return a < 1.5f ? 0 : a < 5 ? 1 : a < 10 ? 2 : a < 16 ? 3 : a < 22 ? 5 : Float.NaN;
    }

    // ---------------------------------------------------------------- judgement: sheath

    /**
     * The plasma sheath around a falling star: {@code w} columns around, {@code h} rows from nose to
     * tail. Each texel holds a ramp step (0 brightest), plus 16 on the brighter streaks; -1 is empty.
     */
    public static byte[] sheath(int w, int h, float t, int seed, boolean inner) {
        byte[] g = new byte[w * h];
        Arrays.fill(g, (byte) -1);
        float ts = t / 1000;
        int nb = 4, n = 5;
        float base = (inner ? 0.3f : 0.12f) * h;
        for (int q = 0; q < n; q++) {
            float c0 = (q + 0.4f * h32(q, 1, seed)) * w / n;
            float wd = (float) w / n * (inner ? 1.2f + 0.3f * h32(q, 2, seed) : 0.7f + 0.35f * h32(q, 2, seed));
            float len = (inner ? 0.5f : 0.98f) * h * (0.76f + 0.14f * (float) Math.sin(ts * (6 + 3 * h32(q, 3, seed)) + 6.28 * h32(q, 4, seed))
                    + 0.1f * h32(q, 5, seed));
            float lean = (h32(q, 6, seed) - 0.5f) * w / n * 0.9f, off = (h32(q, 7, seed) - 0.5f) * 0.08f, wp = 6.28f * h32(q, 8, seed);
            for (int y = 0; y < len && y < h; y++) {
                float f = y / len, sf = y < base ? 1 : (float) Math.pow(Math.max(0, 1 - (y - base) / (len - base)), 0.8);
                float half = wd * 0.5f * sf;
                if (half < 0.6f) continue;
                float cx = c0 + y * (inner ? 0.18f : 0.26f) + lean * f * f + 1.3f * (float) Math.sin(y * 0.08 - ts * 9 + wp);
                for (long x = Math.round(cx - half); x <= Math.round(cx + half); x++) {
                    float fb = f + off + 0.025f * (float) Math.sin(x * 0.9 + wp) + 0.012f * (float) Math.sin(x * 2.3 + q);
                    int b = Math.min(nb - 1, Math.max(0, (int) Math.floor(fb * nb)));
                    if (y >= base * 0.7f && x - cx > half * 0.45f) b++;
                    sheathPut(g, w, h, (int) x, y, b);
                }
            }
        }
        int nl = inner ? 16 : 14;
        for (int l = 0; l < nl; l++) {
            float sp = (inner ? 0.9f : 1.2f) + 0.6f * h32(l, 1, seed), ph = frac(ts * sp + h32(l, 2, seed));
            int len = (int) Math.floor((6 + 8 * h32(l, 3, seed)) * h / 128f), x0 = (int) Math.floor(w * h32(l, 4, seed));
            int wd = 2 + (h32(l, 5, seed) > 0.6f ? 1 : 0), y0 = (int) Math.floor(ph * h * 0.85f);
            for (int y = y0; y < y0 + len && y < h; y++) {
                for (int dx = 0; dx < wd; dx++) {
                    int xx = x0 + dx + (int) Math.round(y * (inner ? 0.18 : 0.26)), o = y * w + Math.floorMod(xx, w);
                    if (g[o] >= 0 && g[o] < 16) g[o] = (byte) (Math.max(0, g[o] - 1) + 16);
                }
            }
        }
        if (!inner) {
            for (int e = 0; e < w / 6f; e++) {
                float ph = frac(ts * 1.6f + h32(e, 1, seed));
                int y = (int) Math.floor((0.66f + 0.36f * ph) * h), x = (int) Math.floor(e * 6 + 3 * h32(e, 2, seed) + ph * 4);
                int c = ph < 0.4f ? 3 : ph < 0.75f ? 4 : 5, sz = ph < 0.6f ? 2 : 1;
                if (h32(e, 3, seed) < 0.35f) continue;
                for (int a = 0; a < sz; a++) for (int b = 0; b < sz; b++) sheathPut(g, w, h, x + a, y + b, c);
            }
        }
        return g;
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    private static void sheathPut(byte[] g, int w, int h, int x, int y, int i) {
        if (y < 0 || y >= h) return;
        int o = y * w + Math.floorMod(x, w);
        if (g[o] < 0 || i < (g[o] & 15)) g[o] = (byte) i;
    }

    // ---------------------------------------------------------------- judgement: landing

    private static void put(byte[] g, int w, int h, double x, double y, int i, int max) {
        long xi = Math.round(x), yi = Math.round(y);
        if (xi < 0 || yi < 0 || xi >= w || yi >= h || i > max) return;
        int o = (int) (yi * w + xi);
        if (g[o] < 0 || i < g[o]) g[o] = (byte) i;
    }

    private static byte[] empty(int n) {
        byte[] g = new byte[n];
        Arrays.fill(g, (byte) -1);
        return g;
    }

    /**
     * The scar where a star lands, {@code 2R} texels wide at 16 a block, {@code a} ms after it hit:
     * star-shaped cracks (four long, like a four-point star), a molten crater and a shock ring;
     * cracks cool from their far ends in. On {@link #IMPACT_PAL}.
     */
    public static byte[] impactGround(int bigR, float a, int seed, float size) {
        int w = 2 * bigR;
        byte[] g = empty(w * w);
        float c = bigR - 0.5f, rc = Math.max(4, 0.55f * size * 16);
        if (a < 450) {
            float q = a / 450, r = rc + (bigR - 2 - rc) * (1 - (float) Math.pow(1 - q, 2.4));
            int th = Math.max(1, Math.round(3 * (1 - q))), ci = Math.min(8, 1 + (int) Math.floor(q * 6));
            int n = (int) Math.ceil(r * 7);
            for (int k = 0; k < n; k++) {
                double an = (double) k / n * 6.2832;
                if (q > 0.45f && h32(k / 3, 9, seed) < (q - 0.45f) * 1.6f) continue;
                for (int d = 0; d < th; d++) put(g, w, w, c + Math.cos(an) * (r - d), c + Math.sin(an) * (r - d), ci + (d > 0 ? 1 : 0), 7);
            }
        }
        int kN = 8;
        float grow = Math.min(1, a / 90);
        for (int k = 0; k < kN; k++) {
            boolean lng = k % 2 == 0;
            double th0 = (double) k / kN * 6.2832 + (h32(k, 1, seed) - 0.5) * 0.35 + seed * 0.37;
            double len = (lng ? 1.55 + 0.3 * h32(k, 2, seed) : 0.8 + 0.35 * h32(k, 3, seed)) * size * 16;
            double sx = c + Math.cos(th0) * rc * 0.85, sy = c + Math.sin(th0) * rc * 0.85;
            double[] b = walk(g, w, sx, sy, th0, len * 0.5, 2, lng ? 0 : 1, k * 7 + 1, seed, a, grow);
            walk(g, w, b[0], b[1], b[2], len * 0.5, 1, lng ? 2.2 : 3, k * 7 + 2, seed, a, grow);
            if (h32(k, 4, seed) > 0.3f) walk(g, w, b[0], b[1], b[2] + (h32(k, 5, seed) > 0.5f ? 0.7 : -0.7), len * 0.32, 1, 3, k * 7 + 3, seed, a, grow);
        }
        for (double y = -rc; y <= rc; y++) {
            for (double x = -rc; x <= rc; x++) {
                double d = Math.hypot(x, y) / rc;
                if (d > 1) continue;
                float nz = h32((int) Math.floor((x + 99) / 2), (int) Math.floor((y + 99) / 2), seed + 5);
                int ci = a < 90 ? (d < 0.6 ? 0 : 1)
                        : (int) Math.floor(1 + d * 2 + nz * 1.5 + Math.max(0, (a - 150) / 1000) * (4 + 3 * (1 - d)) * 1.3);
                if (d > 0.82) {
                    put(g, w, w, c + x, c + y, Math.min(8, Math.max(1, ci - 1)), 7);
                    continue;
                }
                if (ci <= 8) put(g, w, w, c + x, c + y, ci, 7);
            }
        }
        return g;
    }

    private static double[] walk(byte[] g, int w, double x, double y, double th, double len, int wid, double i0, int sd,
            int seed, float a, float grow) {
        for (int s = 0; s < len * grow; s++) {
            double f = s / len;
            th += (h32(s, sd, seed) - 0.5) * 0.5;
            x += Math.cos(th);
            y += Math.sin(th);
            double hot = Math.max(0, (a - 300) / 1000);
            int ci = (int) Math.floor(i0 + f * 3 + hot * (3 + 4 * f) * 1.6);
            if (ci > 8) continue;
            put(g, w, w, x, y, ci, 7);
            if (wid > 1 && f < 0.45) put(g, w, w, x + Math.sin(th), y - Math.cos(th), Math.min(8, ci + 1), 7);
        }
        return new double[] {x, y, th};
    }

    /** A light pillar's texture, columns by rows with row 0 at the bottom: bright strips running up. */
    public static byte[] pillar(int w, int h, float a, int seed) {
        byte[] g = empty(w * h);
        int tf = (int) Math.floor(a / 30);
        for (int x = 0; x < w; x++) {
            int top = (int) Math.floor(h * (0.5f + 0.5f * h32(x, tf, seed)));
            int y0 = h32(x, 3, seed) > 0.78f ? (int) Math.floor(h * 0.25f * h32(x, tf, seed + 1)) : 0;
            for (int y = y0; y < top; y++) {
                float f = (float) y / top;
                int i = f < 0.25f ? 0 : f < 0.55f ? 1 : f < 0.8f ? 2 : 3;
                double m = ((y - a * 0.35 + h32(x, 5, seed) * h) % 18 + 18) % 18;
                if (m < 5) i = Math.max(0, i - 1);
                g[y * w + x] = (byte) i;
            }
        }
        return g;
    }

    /** A shock wall: a solid foot and a ragged top of flame tongues, cooling as a whole. */
    public static byte[] wall(int w, int h, float a, int seed) {
        byte[] g = empty(w * h);
        int tf = (int) Math.floor(a / 40), dim = (int) Math.floor(a / 110);
        for (int x = 0; x < w; x++) {
            int top = (int) Math.floor(h * (0.35 + 0.4 * (0.5 + 0.5 * Math.sin(x * 0.55 + seed)) + 0.25 * h32(x, tf, seed)));
            for (int y = 0; y < top; y++) {
                float f = (float) y / top;
                int i = (f < 0.3f ? 1 : f < 0.65f ? 2 : f < 0.9f ? 4 : 5) + dim;
                if (i <= 8) g[y * w + x] = (byte) i;
            }
        }
        return g;
    }

    // ---------------------------------------------------------------- judgement: sky rift

    /** The rift's control points in the cast's eye frame (x right, y up, -z ahead). */
    public static final float[] RIFT_A = {-15, 8, -20}, RIFT_C = {0, 11, -25}, RIFT_B = {15, 7.5f, -18};
    public static final int RIFT_W = 320, RIFT_H = 60;
    public static final float RIFT_HMAX = 21, RIFT_OPEN = 90, RIFT_PROP = 140, RIFT_CLOSE = 2950;
    /** Where along the rift each star breaks out. */
    public static final float[] RIFT_EMERGE = {0.4f, 0.8f, 0.5f};
    /** How long a star kindles deep in the rift, swelling and pushed forward, before it breaks out. */
    public static final float METEOR_KINDLE = 450;

    public static float[] riftPoint(float u) {
        float a = (1 - u) * (1 - u), b = 2 * u * (1 - u), c = u * u;
        return new float[] {a * RIFT_A[0] + b * RIFT_C[0] + c * RIFT_B[0], a * RIFT_A[1] + b * RIFT_C[1] + c * RIFT_B[1],
                a * RIFT_A[2] + b * RIFT_C[2] + c * RIFT_B[2]};
    }

    /**
     * The rift's texture at {@code t}: ramp steps on {@link #PAL} for the rim and cracks, and for the
     * window inside (where {@code inside} is set) its depth from the edge, 0 to 3.
     * {@code emerge} holds pairs of (u, ms) where a star breaks out.
     */
    public static byte[] rift(float t, int seed, float[][] emerge, byte[] inside) {
        int w = RIFT_W, h = RIFT_H;
        float cy = h / 2f;
        byte[] g = empty(w * h);
        Arrays.fill(inside, (byte) 0);
        int tf = (int) Math.floor(t / 50);
        float[] hw = new float[w];
        for (int x = 0; x < w; x++) {
            float u = (x + 0.5f) / w, du = Math.abs(u - 0.5f) * 2;
            float o = easeOut((t - RIFT_OPEN - du * RIFT_PROP) / 110);
            float v = RIFT_HMAX * (float) Math.pow(Math.sin(Math.PI * u), 0.7) * o;
            for (float[] em : emerge) {
                float k = t - em[1];
                if (k > -METEOR_KINDLE && k < 70) {
                    float env = k < 0 ? (float) Math.pow(easeOut((k + METEOR_KINDLE) / METEOR_KINDLE), 2) : 1 - k / 70;
                    v += 7 * env * (float) Math.exp(-Math.pow((u - em[0]) * w / 14, 2));
                }
            }
            if (t > RIFT_CLOSE) v *= 1 - clamp((t - RIFT_CLOSE - (1 - du) * 120) / 90);
            hw[x] = v;
        }
        if (t >= 70 && t <= RIFT_CLOSE + 150) {
            float reach = Math.min(1, (t - 70) / 70) * 0.5f;
            for (int x = 0; x < w; x++) {
                float u = (x + 0.5f) / w;
                if (Math.abs(u - 0.5f) > reach || hw[x] >= 1.2f) continue;
                riftPut(g, inside, x, cy + Math.round(Math.sin(x * 0.7) * 0.8), 0);
            }
        }
        for (int x = 0; x < w; x++) {
            if (hw[x] < 1.2f) continue;
            float v = hw[x];
            int jt = Math.round(2.2f * h32(x >> 1, 1, seed) - 1.1f + 1.4f * (float) Math.sin(x * 0.29 + seed));
            int jb = Math.round(2.2f * h32(x >> 1, 2, seed) - 1.1f + 1.4f * (float) Math.sin(x * 0.23 - seed));
            int top = Math.round(cy - v - jt), bot = Math.round(cy + v + jb);
            for (int y = top + 1; y < bot; y++) {
                if (y < 0 || y >= h) continue;
                int o = y * w + x;
                inside[o] = 1;
                g[o] = (byte) Math.min(3, Math.min(y - top, bot - y) - 1);
            }
            for (int dir = -1; dir <= 1; dir += 2) {
                int y = dir < 0 ? top : bot;
                riftPut(g, inside, x, y, 0);
                riftPut(g, inside, x, y + dir, h32(x, tf, seed + 3) > 0.3f ? 1 : 2);
                if (h32(x >> 1, tf, seed + 4) > 0.45f) riftPut(g, inside, x, y + 2 * dir, h32(x, 5, seed) > 0.5f ? 5 : 6);
            }
        }
        for (int k = 0; k < 10; k++) {
            boolean tip = k < 4;
            float u0 = tip ? (k < 2 ? 0.03f : 0.97f) : 0.12f + 0.76f * h32(k, 1, seed);
            int x0 = (int) Math.floor(u0 * w);
            if (hw[Math.min(w - 1, Math.max(0, x0))] < 2 && !tip) continue;
            float grow = clamp((t - RIFT_OPEN - Math.abs(u0 - 0.5f) * 2 * RIFT_PROP + 20) / 120);
            if (grow <= 0 || t > RIFT_CLOSE + 60) continue;
            double x = x0, y = cy + (tip ? 0 : (h32(k, 2, seed) > 0.5f ? 1 : -1) * (hw[x0] + 2));
            double th = tip ? (k < 2 ? Math.PI : 0) + (h32(k, 3, seed) - 0.5) * 1.2
                    : (y < cy ? -1 : 1) * (Math.PI / 2) + (h32(k, 3, seed) - 0.5) * 1.4;
            float len = (tip ? 16 : 8) + 10 * h32(k, 4, seed);
            for (int s = 0; s < len * grow; s++) {
                th += (h32(s, k, seed) - 0.5) * 0.7;
                x += Math.cos(th);
                y += Math.sin(th) * 0.8;
                riftPut(g, inside, x, y, s < len * 0.4f ? 2 : 3);
            }
        }
        return g;
    }

    private static void riftPut(byte[] g, byte[] inside, double x, double y, int i) {
        long xi = Math.round(x), yi = Math.round(y);
        if (xi < 0 || yi < 0 || xi >= RIFT_W || yi >= RIFT_H) return;
        int o = (int) (yi * RIFT_W + xi);
        if (inside[o] != 0) return;
        if (g[o] < 0 || i < g[o]) g[o] = (byte) i;
    }

    // ---------------------------------------------------------------- judgement: star disc

    /** The disc: radius in texels (4 blocks, the server's reach), when it opens and closes. */
    public static final int DISC_R = 64;
    public static final float DISC_CAST = 110, DISC_GROW = 200, DISC_END = 3950;
    public static final float[] DISC_PULSES = {1600, 2200, 2800};
    /**
     * The close, after the third star: each landing lights a star knot and draws a star line into the
     * disc's middle behind a bead; as the beads arrive the disc flashes and falls inward ring by ring
     * behind a white front; the middle star flares once and thins out.
     */
    public static final float FIN_LINES = 2950, FIN_ARRIVE = 3170, FIN_COLLAPSE = 430, FIN_FLARE = 3600, FIN_FLARE_LEN = 350;
    private static final float[] DISC_FLASHES = {1600, 2200, 2800, FIN_ARRIVE};

    /** How far the disc has fallen in, 0 to 1. */
    public static float discCollapse(float t) {
        return t < FIN_ARRIVE ? 0 : clamp((t - FIN_ARRIVE) / FIN_COLLAPSE);
    }

    /** How far a star line has run from its landing to the middle, 0 to 1. */
    public static double finLines(float t) {
        double q = Math.max(0, Math.min(1, (t - FIN_LINES) / (FIN_ARRIVE - FIN_LINES)));
        return q * q * (3 - 2 * q);
    }

    public static float discPulse(float t) {
        float p = 0;
        for (float pt : DISC_FLASHES) {
            float k = t - pt;
            if (k >= 0 && k < 160) p = Math.max(p, 1 - k / 160);
        }
        return p;
    }

    public static int discWidth() {
        return 2 * DISC_R + 8;
    }

    /**
     * The disc under the caster at {@code t} ms after the cast, on {@link #PAL}. {@code lands} are the
     * stars' landings from the disc's middle in blocks, x to the right and z back.
     */
    public static byte[] disc(float t, int seed, double[][] lands) {
        int bigR = DISC_R, w = discWidth();
        float c = w / 2f - 0.5f;
        byte[] g = empty(w * w);
        float k = t - DISC_CAST;
        if (k < 0 || t > DISC_END) return g;
        float col = discCollapse(t);
        double rc = bigR * (1 - Math.pow(col, 2.2));
        float reach = (float) (Math.min(bigR * easeOut(k / DISC_GROW), rc) + 0.6);
        int dim = 0;
        float pl = discPulse(t), ks = k / 1000;
        Disc d = new Disc(g, w, c, reach, dim);
        d.circle(bigR, a -> pl > 0.35f ? 0 : 2);
        d.circle(bigR - 2, a -> pl > 0.35f ? 1 : 5);
        for (int j = 0; j < 48; j++) {
            double a = j / 48.0 * 6.2832;
            boolean maj = j % 6 == 0;
            for (int r = bigR - 3; r >= bigR - (maj ? 7 : 4); r--) d.pol(r, a, maj ? (pl > 0.35f ? 0 : 1) : 3);
            if (maj) {
                double x = c + (bigR - 10) * Math.cos(a), y = c + (bigR - 10) * Math.sin(a);
                d.put(x, y, 0);
                d.put(x + 1, y, 2);
                d.put(x - 1, y, 2);
                d.put(x, y + 1, 2);
                d.put(x, y - 1, 2);
            }
        }
        double a1 = -ks * 0.5;
        for (int q = 0; q < 8; q++) {
            int n = 3 + (int) Math.floor(h32(q, 1, seed) * 3);
            double base = q / 8.0 * 6.2832 + a1;
            double[][] st = new double[n][];
            for (int j = 0; j < n; j++) st[j] = new double[] {base + (j - (n - 1) / 2.0) * 0.11 + (h32(q, j, seed + 2) - 0.5) * 0.06,
                    53 + 7 * h32(q, j, seed + 3)};
            for (int j = 0; j + 1 < n; j++) d.line(st[j][0], st[j][1], st[j + 1][0], st[j + 1][1], 6);
            for (double[] s : st) {
                double x = c + s[1] * Math.cos(s[0]), y = c + s[1] * Math.sin(s[0]);
                d.put(x, y, 0);
                d.put(x + 1, y, 1);
                d.put(x, y + 1, 1);
                d.put(x + 1, y + 1, 2);
            }
        }
        double a2 = ks * 1.1;
        d.circle(48, a -> {
            double f = ((a + a2) / 6.2832 * 40 % 1 + 1) % 1;
            return f < 0.6 ? 3 : -1;
        });
        if (pl > 0.3f) {
            for (int j = 0; j < 8; j++) {
                double a = j / 8.0 * 6.2832 + 0.3927;
                d.line(a, 31, a, bigR - 3, pl > 0.7f ? 1 : 2);
            }
        }
        d.circle(30, a -> 6);
        for (int j = 0; j < 3; j++) {
            double a = a2 * 1.6 + j * 2.0944, x = c + 30 * Math.cos(a), y = c + 30 * Math.sin(a);
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) d.put(x + dx, y + dy, dx != 0 || dy != 0 ? 2 : 0);
        }
        double a3 = ks * 1.8;
        for (int arm = 0; arm < 2; arm++) {
            // Stepped as the preview steps it, so the last point lands where it does there.
            for (double s = 0; s <= 1; s += 0.008) {
                double r = 5 + 22 * s, a = arm * Math.PI + s * 3.4 + a3;
                int i = s < 0.25 ? 2 : s < 0.55 ? 5 : 6;
                d.pol(r, a, i);
                if (s < 0.7) d.pol(r + 1, a, Math.min(7, i + 1));
            }
        }
        for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) d.put(c + dx, c + dy, 0);
        int[][] axes = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] ax : axes) for (int s = 2; s <= 9; s++) d.put(c + ax[0] * s, c + ax[1] * s, s < 5 ? 0 : s < 7 ? 1 : 2);
        if (k < DISC_GROW + 60) {
            float r = reach - 0.5f;
            d.circle(Math.max(1, r), a -> 0);
            d.circle(Math.max(1, r - 1), a -> 2);
        }
        if (t >= FIN_LINES) {
            double pr = finLines(t);
            for (int n = 0; n < lands.length; n++) {
                double x0 = c + lands[n][0] * 16, y0 = c + lands[n][1] * 16, len = Math.hypot(c - x0, c - y0);
                if (len < 4) continue;
                double ux = (c - x0) / len, uy = (c - y0) / len, px = -uy, py = ux;
                int steps = (int) Math.floor(len * pr);
                for (int s = 0; s <= steps; s++) {
                    double x = x0 + ux * s, y = y0 + uy * s;
                    int i = (s + n * 3) % 7 < 5 ? 0 : 1;
                    d.put(x, y, i);
                    d.put(x + px, y + py, i);
                    d.put(x + 2 * px, y + 2 * py, 2);
                    d.put(x - px, y - py, 5);
                }
                double fl = t < FIN_LINES + 90 ? 1 - (t - FIN_LINES) / 90.0 : 0;
                long arm = 5 + Math.round(3 * fl);
                for (int[] dg : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) d.put(x0 + dg[0], y0 + dg[1], 1);
                d.put(x0, y0, 0);
                for (int[] ax : axes) for (int s = 1; s <= arm; s++) d.put(x0 + ax[0] * s, y0 + ax[1] * s, s < 3 ? 0 : s < 5 ? 1 : 2);
                if (pr < 1) {
                    double bx = x0 + ux * len * pr, by = y0 + uy * len * pr;
                    for (int dy = -2; dy <= 2; dy++) {
                        for (int dx = -2; dx <= 2; dx++) {
                            int mm = Math.abs(dx) + Math.abs(dy);
                            if (mm <= 2) d.put(bx + dx, by + dy, mm <= 1 ? 0 : 1);
                        }
                    }
                }
            }
        }
        if (col > 0 && col < 1) {
            d.circle(Math.max(1, rc), a -> 0);
            d.circle(Math.max(1, rc - 1), a -> 2);
        }
        if (t >= FIN_FLARE) {
            double f = (t - FIN_FLARE) / FIN_FLARE_LEN;
            if (f < 1) {
                long arm = f < 0.3 ? 9 + Math.round(7 * f / 0.3) : Math.round(16 * (1 - (f - 0.3) / 0.7));
                int i0 = f < 0.3 ? 0 : f < 0.65 ? 1 : 2;
                d.put(c, c, i0, true);
                if (f < 0.5) for (int[] dg : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) d.put(c + dg[0], c + dg[1], i0 + 1, true);
                for (int[] ax : axes) for (int s = 1; s <= arm; s++) d.put(c + ax[0] * s, c + ax[1] * s, Math.min(7, i0 + (s > arm * 0.6 ? 1 : 0)), true);
            }
        }
        return g;
    }

    private interface Pick {
        int at(double angle);
    }

    private record Disc(byte[] g, int w, float c, float reach, int dim) {
        void put(double x, double y, int i) {
            put(x, y, i, false);
        }

        /** {@code free} draws past the disc's reach. */
        void put(double x, double y, int i, boolean free) {
            long xi = Math.round(x), yi = Math.round(y);
            if (xi < 0 || yi < 0 || xi >= w || yi >= w) return;
            if (!free && Math.hypot(xi - c, yi - c) > reach) return;
            i += dim;
            if (i > 7) return;
            int o = (int) (yi * w + xi);
            if (g[o] < 0 || i < g[o]) g[o] = (byte) i;
        }

        void pol(double r, double a, int i) {
            put(c + r * Math.cos(a), c + r * Math.sin(a), i);
        }

        void circle(double r, Pick f) {
            int n = (int) Math.ceil(r * 7);
            for (int j = 0; j < n; j++) {
                double a = (double) j / n * 6.2832;
                int i = f.at(a);
                if (i >= 0) pol(r, a, i);
            }
        }

        void line(double a1, double r1, double a2, double r2, int i) {
            double x1 = c + r1 * Math.cos(a1), y1 = c + r1 * Math.sin(a1), x2 = c + r2 * Math.cos(a2), y2 = c + r2 * Math.sin(a2);
            int n = (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1) * 1.5);
            for (int j = 0; j <= n; j++) put(x1 + (x2 - x1) * j / n, y1 + (y2 - y1) * j / n, i);
        }
    }

    /**
     * The landing warning on the ground while a star bears down, {@code R} texels in radius at 16 a
     * block: a double ring of sixteen arcs, one in four missing, ticking round faster as the star
     * nears; eight ticks outside turning the other way; four chevrons and a ring of dots closing in
     * on the middle; a small star blinking there over the last half. Colours climb from deep violet
     * through ice to white. {@code u} is the fall's progress, {@code t} ms since the cast. Returns
     * palette indices of {@link #PAL} on a (2R+8)² grid, -1 empty. Mirrors {@code landMarkGrid} in
     * {@code build/work/weapon-vfx-craft/preview/galaxy_paint.js}.
     */
    public static byte[] landMarkGrid(int R, float u, float t, int seed) {
        int w = 2 * R + 8;
        double c = w / 2.0 - 0.5;
        byte[] g = new byte[w * w];
        java.util.Arrays.fill(g, (byte) -1);
        LandPut put = (x, y, i) -> {
            int xi = (int) Math.round(c + x), yi = (int) Math.round(c + y);
            if (xi < 0 || yi < 0 || xi >= w || yi >= w) return;
            int o = yi * w + xi;
            if (g[o] < 0 || i < g[o]) g[o] = (byte) i;
        };
        int[] T = u < 0.35 ? new int[] {6, 5} : u < 0.65 ? new int[] {5, 4} : u < 0.88 ? new int[] {3, 2} : new int[] {2, 0};
        int dim = Math.min(7, T[0] + 1);
        double draw = Math.min(1, u / 0.15) * Math.PI * 2, seg = Math.PI / 8;
        long step = (long) Math.floor(t / Math.max(45, 160 - 115 * u));
        for (int rr : new int[] {R, R - 1}) {
            for (double[] p : com.stardew.craft.client.weapon.glow.GalaxyDaggerSkillPixels.midCircle(rr)) {
                if (p[2] > draw) continue;
                long sg = (long) Math.floor(p[2] / seg);
                if ((sg + step) % 4 == 0) continue;
                double f = p[2] / seg - sg;
                put.put(p[0], p[1], f > 0.72 ? T[1] : rr == R ? T[0] : dim);
            }
        }
        double per = Math.max(220, 700 - 480 * u), ph = (t % per) / per;
        long rp = Math.round((R - 3) * (1 - ph));
        if (rp >= 2) {
            for (double[] p : com.stardew.craft.client.weapon.glow.GalaxyDaggerSkillPixels.midCircle((int) rp)) {
                if (Math.round(p[2] * rp) % 2 != 0) continue;
                put.put(p[0], p[1], ph < 0.5 ? dim : T[0]);
            }
        }
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 - step * Math.PI / 32, sx = Math.sin(a), sy = -Math.cos(a);
            for (int d = 2; d <= 3; d++) put.put(sx * (R + d), sy * (R + d), d == 2 ? T[0] : dim);
        }
        double per2 = Math.max(260, 520 - 300 * u);
        for (int k = 0; k < 4; k++) {
            double a = Math.PI / 4 + k * Math.PI / 2, dx = Math.sin(a), dy = -Math.cos(a), px = -dy, py = dx;
            double q = ((t + k * per2 / 4 + seed * 37) % per2) / per2, r = R * (0.92 - 0.7 * q);
            int col = q < 0.6 ? T[1] : T[0];
            for (int j = 0; j <= 3; j++) {
                for (int sg : j != 0 ? new int[] {1, -1} : new int[] {1}) {
                    put.put(dx * (r + j) + px * j * sg, dy * (r + j) + py * j * sg, col);
                    put.put(dx * (r + j + 1) + px * j * sg, dy * (r + j + 1) + py * j * sg, dim);
                }
            }
        }
        if (u > 0.55) {
            boolean on = ((long) Math.floor(t / 140)) % 2 == 0;
            int i = u > 0.88 ? 0 : 2;
            put.put(0, 0, i);
            if (on) {
                put.put(1, 0, i + 1);
                put.put(-1, 0, i + 1);
                put.put(0, 1, i + 1);
                put.put(0, -1, i + 1);
            } else {
                int d2 = Math.min(7, i + 2);
                put.put(1, 1, d2);
                put.put(-1, -1, d2);
                put.put(1, -1, d2);
                put.put(-1, 1, d2);
            }
        }
        return g;
    }

    @FunctionalInterface
    private interface LandPut {
        void put(double x, double y, int i);
    }
}
