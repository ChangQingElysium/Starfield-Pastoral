package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

/**
 * The infinity dagger's trails: the blade cuts space open and space closes behind it. Only
 * white-hot, cream and deep-space violet; no pink.
 *
 * <p>The seam (cuts): a one-pixel white-hot outer lip that cools to cream towards the tail; a body
 * of deep-space violet whose width breaks every six pixels so the seam is jagged; a dark violet
 * inner lip; hairline cracks running off the inner lip after the blade has passed; then it closes
 * from the tail towards the head, leaving a one-pixel cream line that goes out pixel by pixel.
 *
 * <p>The seam needle (thrusts): a white point, a one-pixel shaft from white to cream, a line of
 * deep space under it (the narrow cut the stab opens) and a dark violet line over it, drawing back
 * from the hand once it lands. The puncture: one pixel of deep space with a white-hot lip, five
 * two-segment cracks creeping out, cooling, and healing from the outside in.
 *
 * <p>Mirrors {@code seamPixel}, {@code seamNeedlePixel} and {@code seamPunctPixel} in
 * {@code build/work/weapon-vfx-craft/preview/idagger_paint.js}. Indices are into {@link #PAL}; NaN is
 * empty.
 */
public final class InfinityDaggerPixels {
    /** White-hot, cream, lilac, star, gold, dark violet, void, deep void. */
    public static final int[] PAL = {0xFFFFFF, 0xFFF0D8, 0xB084EC, 0xC4D8FF, 0xFFC86A, 0x341668, 0x160A2E, 0x0C061C, 0x0C061C};
    static final int NEEDLE_ROWS = 11, NEEDLE_MID = 5;
    static final float NEEDLE_TAIL = 80;
    static final int PUNCT = 33, PUNCT_MID = 16;
    static final float PUNCT_END = 120;

    private InfinityDaggerPixels() {}

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    /**
     * {@code a}: pixels back from the blade's head; {@code dpx}: pixels in from the outer lip;
     * {@code t}: ms since the cut began; {@code pass}: when the tip crossed this column; {@code w0}:
     * this column's full width.
     */
    static float seam(double a, double dpx, double t, double len, double w0, double pass, double clear, int seed, double lifeK) {
        if (dpx < 0 || a < 0 || a > len || w0 <= 0.4) return Float.NaN;
        double s = a / len, tau = t - pass, L = lifeK * clear;
        int sd = seed * 53;
        if (tau < 0) return Float.NaN;
        double life = (170 + 150 * (1 - s)) * L, close = clamp((tau - life * 0.4) / (life * 0.6));
        // Closed: a one-pixel cream line, going out a few pixels at a time.
        if (close >= 1) {
            if (dpx < 1 && tau < life + 30 + 50 * h32((int) Math.floor(a / 3), 1, sd))
                return h32((int) Math.floor(a), (int) Math.floor(t / 40), sd + 2) < 0.12 ? 2 : 1;
            return Float.NaN;
        }
        double off = 3 * h32(0, 0, sd) * 6;
        int seg = (int) Math.floor((a + off) / 6);
        double jag = 0.62 + 0.38 * h32(seg, 1, sd), w = Math.max(1, w0 * jag * (1 - close));
        // Hairline cracks: from each segment's start, slanting in two or three pixels from the inner lip.
        if (dpx >= w && tau > 25 && tau < life) {
            double a0 = seg * 6 - off + 2, k = dpx - w;
            if (h32(seg, 4, sd) > 0.35 && k < 3 + 2 * h32(seg, 6, sd) && Math.abs((a - a0) - k * (h32(seg, 5, sd) > 0.5 ? 1 : -1)) < 0.6)
                return k < 1.5 ? 1 : 2;
            return Float.NaN;
        }
        if (dpx >= w) return Float.NaN;
        boolean hot = tau < life * 0.3;
        // Outer lip
        if (dpx < 1) {
            if (s > 0.72 && ((int) a) % 3 == 0) return Float.NaN;
            return s < 0.45 && hot ? 0 : 1;
        }
        // Inner lip
        if (dpx >= w - 1 && w >= 2) return h32((int) Math.floor(a), 7, sd) < 0.12 ? 1 : 5;
        // Body
        if (h32((int) Math.floor(a), (int) Math.floor(dpx), sd + 9) < 0.03) return 3;
        return dpx < 2 ? 6 : 7;
    }

    /** {@code a}: pixels back from the point; {@code row}: down from the top; {@code L}: length in pixels. */
    static float needle(double a, int row, double t, double L, double land) {
        int off = row - NEEDLE_MID, ao = Math.abs(off);
        double s = a / Math.max(1, L), tau = t - land, q = tau <= 0 ? 0 : tau / NEEDLE_TAIL;
        if (a < 0 || a > L || tau > NEEDLE_TAIL) return Float.NaN;
        if (a > L * (1 - clamp(q)) && a >= 6) return Float.NaN;
        if (ao == 0 && a < 2) return 0;
        if (ao == 0 && a < 3.5) return q > 0.4 ? 1 : 0;
        if (off == 0) {
            if (s > 0.7 && ((int) a) % 3 == 0) return Float.NaN;
            return s < 0.35 && q < 0.4 ? 0 : 1;
        }
        if (off == 1 && a >= 4 && a < L * 0.8) return h32((int) Math.floor(a), 3, 7) < 0.06 ? 3 : 6;
        if (off == 2 && a >= 6 && a < L * 0.5 && h32((int) Math.floor(a / 4), 4, 7) > 0.5) return 7;
        if (off == -1 && a >= 5 && a < L * 0.6 && ((int) a) % 4 != 3) return 5;
        return Float.NaN;
    }

    /** The puncture: five two-segment cracks creep out in 40 ms, cool, and heal from the outside in. */
    static float punct(int x, int y, double t, double land, int seed) {
        double tau = t - land;
        int dx = x - PUNCT_MID, dy = y - PUNCT_MID, ax = Math.abs(dx), ay = Math.abs(dy);
        if (tau < 0 || tau > PUNCT_END) return Float.NaN;
        float best = Float.NaN;
        double grow = 1 - Math.pow(1 - clamp(tau / 40), 3), heal = clamp((tau - 50) / (PUNCT_END - 50));
        // Centre: a pixel of deep space with a white-hot lip; healing shrinks the lip, then the core.
        if (heal < 0.85) {
            if (ax + ay == 0) best = put(best, 7);
            else if (ax + ay == 1) best = put(best, tau < 60 ? 6 : 5);
            else if (ax + ay == 2 && ax < 2 && ay < 2 && heal < 0.5) best = put(best, tau < 35 ? 0 : 1);
        }
        for (int i = 0; i < 5; i++) {
            double th = (i + 0.5) / 5 * 6.2832 + (h32(i, seed, 5) - 0.5) * 0.9, len = (6 + 6 * h32(i, seed, 6)) * grow * (1 - heal);
            double kink = 0.4 + 0.3 * h32(i, seed, 7), bend = (h32(i, seed, 8) - 0.5) * 1.1;
            if (len < 1.5) continue;
            double L1 = len * kink, c0 = Math.cos(th), s0 = Math.sin(th), kx = c0 * L1, ky = s0 * L1;
            double c1 = Math.cos(th + bend), s1 = Math.sin(th + bend);
            double d = seg(dx, dy, 0, 0, c0, s0, L1);
            if (Double.isNaN(d)) {
                double u = seg(dx, dy, kx, ky, c1, s1, len - L1);
                if (!Double.isNaN(u)) d = L1 + u;
            }
            if (Double.isNaN(d) || d < 2) continue;
            double f = d / Math.max(1, len);
            boolean hotEnd = tau < 45;
            best = put(best, f < 0.4 ? (hotEnd ? 0 : 1) : f < 0.75 ? (tau < 70 ? 1 : 5) : (tau < 60 ? 2 : 5));
        }
        return best;
    }

    private static double seg(int dx, int dy, double px, double py, double ux, double uy, double L) {
        double u = dx * ux + dy * uy - (px * ux + py * uy), v = Math.abs((dx - px) * uy - (dy - py) * ux);
        return u >= -0.3 && u <= L && v < 0.6 ? u : Double.NaN;
    }

    private static float put(float best, double i) {
        return Float.isNaN(best) || i < best ? (float) i : best;
    }
}
