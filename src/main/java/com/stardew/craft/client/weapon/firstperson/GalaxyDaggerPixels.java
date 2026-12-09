package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The galaxy dagger's trails, in the galaxy sword's colours ({@link GalaxyPixels#PAL}) but not its
 * wide rift: the dagger joins stars with lines, thin, straight and bright, and leaves a few stars
 * behind rather than a stretch of night.
 *
 * <p>The star needle (thrusts) shoots a needle of starlight from the tip with a four-point star for
 * a head, a one-pixel shaft that breaks up towards the hand, a lilac line on its upper edge, dust
 * under it, short star lines sweeping back on either side before it lands, and a few constellation
 * points along it that stay lit and blink out after it has drawn back. The starline (cuts) is a
 * thin meteor: a four-point comet head, a one-pixel bright edge breaking into dashes, four
 * long-exposure star tracks inside that go out from the tail forward, sparse dust and single stars
 * that stay longest.
 *
 * <p>Mirrors {@code starNeedlePixel}, {@code starPunctPixel} and {@code starlinePixel} in
 * {@code build/work/weapon-vfx-craft/preview/galaxy_dagger_paint.js}. Indices are into
 * {@link GalaxyPixels#PAL}; NaN is empty.
 */
public final class GalaxyDaggerPixels {
    static final int NEEDLE_ROWS = 11, NEEDLE_MID = 5;
    /** The needle stays this long after landing, while it draws back and its stars blink out. */
    static final float NEEDLE_TAIL = 140;
    static final int PUNCT = 33, PUNCT_MID = 16;
    /** The puncture's last frame after landing. */
    static final float PUNCT_END = 110;

    private GalaxyDaggerPixels() {}

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static final class Best {
        float v = Float.NaN;

        void put(double i) {
            if (Float.isNaN(v) || i < v) v = (float) i;
        }
    }

    /** {@code a}: pixels back from the needle's point; {@code row}: down from the top; {@code L}: length in pixels. */
    static float needle(double a, int row, double t, double L, double land) {
        int off = row - NEEDLE_MID, ao = Math.abs(off);
        double b = L - a, s = a / Math.max(1, L), tau = t - land, q = tau <= 0 ? 0 : tau / 70;
        Best best = new Best();
        if (a < 0 || a > L) return Float.NaN;
        // Constellation points, fixed by distance from the hand; they stay lit a while after landing.
        {
            int cell = (int) Math.floor(b / 7);
            float r = h32(cell, 3, 17);
            if (r > 0.4 && b > 4) {
                int sx = cell * 7 + 2 + (int) Math.floor(h32(cell, 4, 17) * 4);
                int sy = new int[] {-3, -2, 2, 3}[(int) Math.floor(h32(cell, 5, 17) * 4)];
                double life = 90 + 60 * h32(cell, 6, 17), born = -30 + 20 * h32(cell, 7, 17);
                if ((int) Math.floor(b) == sx && off == sy && tau > born && tau < life) {
                    boolean on = tau < 20 || Math.sin(t / 31 + cell * 2.1) > -0.3;
                    if (on) best.put(r > 0.85 ? 0 : r > 0.7 ? 1 : r > 0.55 ? 2 : 4);
                }
            }
        }
        // Drawing back: the shaft shrinks from the hand toward the point.
        double keep = L * (1 - clamp(q));
        if (a > keep && a >= 7) return best.v;
        if (tau > 70) return best.v;
        double cool = q * 3;
        // The four-point head, its core at a = 3
        {
            double da = Math.abs(a - 3), arm = Math.max(1, 3.5 * (1 - q));
            if (da < 0.6 && ao == 0) best.put(0);
            else if (ao == 0 && da < arm) best.put(Math.min(8, (da < 1.6 ? 0 : 1) + cool));
            else if (da < 0.6 && ao <= Math.round(2 * (1 - q))) best.put(Math.min(8, ao + cool));
            else if (tau < 10 && tau > -25 && ao == 1 && Math.abs(da - 1) < 0.6) best.put(2);
        }
        // The shaft
        if (ao == 0 && a >= 6 && !(s > 0.6 && ((int) a) % 3 == 0)) best.put(Math.min(8, (s < 0.3 ? 1 : s < 0.6 ? 2 : 3) + cool));
        // Lilac on the upper edge, dust under it
        if (off == -1 && a >= 7 && a < L * 0.82 && ((int) a) % 5 != 4) best.put(Math.min(8, (s < 0.4 ? 4 : 5) + cool));
        if (off == 1 && a >= 8 && a < L * 0.6 && h32((int) Math.floor(b), 9, 17) > 0.72) best.put(Math.min(8, 6 + cool));
        // Short star lines sweeping back before it lands
        if (tau < 0 && ao == 4 && b > L * 0.15 && b < L * 0.85) {
            int u = (int) Math.floor(b + t * 0.25 + (off > 0 ? 4 : 0));
            if (((u % 11) + 11) % 11 < 3) best.put(u % 22 < 11 ? 3 : 6);
        }
        return best.v;
    }

    /** The camera-facing puncture: a four-point star, a dotted ring that opens and breaks, five small stars. */
    static float punct(int x, int y, double t, double land, int seed) {
        double tau = t - land;
        int dx = x - PUNCT_MID, dy = y - PUNCT_MID, ax = Math.abs(dx), ay = Math.abs(dy);
        double r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
        Best best = new Best();
        if (tau < -15 || tau > PUNCT_END) return Float.NaN;
        if (tau < 0) {
            double q = (tau + 15) / 15;
            long d = Math.round(9 - 7 * q);
            if ((ax == 0 && ay == d) || (ay == 0 && ax == d)) best.put(2);
            return best.v;
        }
        if (tau < 55) {
            double k = tau / 55;
            long A = Math.round(2 + 8 * Math.pow(1 - k, 1.4)), D = Math.round(3 * (1 - k));
            if (ax + ay <= Math.max(0, 1.6 - tau / 40)) best.put(0);
            if ((ax == 0 && ay <= A) || (ay == 0 && ax <= A)) {
                double f = Math.max(ax, ay) / (double) Math.max(1, A);
                best.put(Math.min(7, f < 0.35 ? 0 : f < 0.7 ? 1 : 2 + k * 3));
            }
            if (ax == ay && ax >= 1 && ax <= D) best.put(ax == 1 ? 1 : 3);
        }
        if (tau >= 6 && tau < 70) {
            double k = (tau - 6) / 64, R = 3 + 9 * (1 - Math.pow(1 - k, 2));
            if (Math.abs(r - R) < 0.55) {
                long u = Math.round((ang + Math.PI) * R);
                if (u % 3 == 0 && h32((int) u, seed, 3) > k * 0.7) best.put(Math.min(7, 2 + k * 4));
            }
        }
        for (int i = 0; i < 5; i++) {
            double th = h32(i, seed, 5) * 6.2832, dist = 4 + 5 * h32(i, seed, 6), born = 8 + 10 * h32(i, seed, 7);
            double life = born + 60 + 40 * h32(i, seed, 8);
            if (tau < born || tau > life) continue;
            double e = 1 - Math.pow(1 - (tau - born) / (life - born), 2);
            long px = Math.round(Math.cos(th) * dist * (0.5 + 0.5 * e)), py = Math.round(Math.sin(th) * dist * (0.5 + 0.5 * e));
            if (Math.sin(tau / 14 + i * 1.9) < -0.5) continue;
            if (dx == px && dy == py) best.put(h32(i, seed, 9) > 0.6 ? 4 : i % 2 != 0 ? 1 : 2);
            else if (tau - born < 25 && ax + ay > 0 && Math.abs(dx - px) + Math.abs(dy - py) == 1) best.put(5);
        }
        return best.v;
    }

    private static final double[][] LANES = {{.3, .9, 9, 2, 2, 3}, {.48, .75, 7, 2, 5, 6}, {.66, .6, 5, 3, 4, 6}, {.84, .45, 4, 3, 6, 7}};

    /** One pixel of a starline: {@code a} back from the head, {@code dpx} in from the outer edge. */
    static float starline(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0 || a < 0 || a > len) return Float.NaN;
        double w = wAt.applyAsDouble(a);
        if (w <= 0.4 || dpx >= w + 0.5) return Float.NaN;
        double tau = t - pass, s = a / len, L = st.life() * clear;
        int sd = st.seed() * 97;
        Best best = new Best();
        if (tau < 0) return Float.NaN;
        // Stars stay longest, then blink out one by one.
        {
            int cx = (int) Math.floor(a / 5), cy = (int) Math.floor(dpx / 3);
            float r = h32(cx, cy, sd + 9);
            if (r > 0.5) {
                int sx = cx * 5 + (int) Math.floor(h32(cx, cy, sd + 10) * 5), sy = cy * 3 + 1 + (int) Math.floor(h32(cx, cy, sd + 11) * 2);
                if ((int) Math.floor(a) == sx && (int) Math.floor(dpx) == sy && sy < w - 0.5) {
                    double born = 8 + 20 * h32(cx, cy, sd + 13), life = (150 + 120 * h32(cx, cy, sd + 12) + (r > 0.85 ? 120 : 0)) * L;
                    if (tau > born && tau < life) {
                        boolean on = tau < 110 * L || Math.sin(t / 34.0 + r * 50) > -0.2;
                        if (on) best.put(r > 0.85 ? 0 : r > 0.7 ? 1 : r > 0.6 ? 2 : 4);
                    }
                }
            }
        }
        {
            int ci = (int) Math.floor(a / 14);
            if (h32(ci, sd, 21) > 0.45) {
                int sx = ci * 14 + 4 + (int) Math.floor(h32(ci, sd, 22) * 6);
                int sy = Math.max(2, (int) Math.floor(w * (0.4 + 0.35 * h32(ci, sd, 23))));
                int dx = (int) Math.floor(a) - sx, dy = (int) Math.floor(dpx) - sy;
                double born = 12 + 20 * h32(ci, sd, 25), life = (220 + 120 * h32(ci, sd, 24)) * L;
                if (tau > born && tau < life && (dx == 0 || dy == 0) && Math.abs(dx) + Math.abs(dy) <= 2 && sy < w - 0.5) {
                    double q = (tau - born) / (life - born);
                    int arm = q < 0.35 || (q < 0.8 && Math.sin(t / 50.0 + ci) > 0) ? 2 : 1;
                    if (dx == 0 && dy == 0) best.put(q < 0.8 ? 0 : 1);
                    else if (Math.abs(dx) + Math.abs(dy) <= arm) best.put(h32(ci, sd, 26) < 0.5 ? 2 : 5);
                }
            }
        }
        // The comet head
        if (a < 4.5 && dpx < 4.5 && t < cut + 40) {
            double m = a + dpx;
            if (m < 1.6) best.put(0);
            else if ((a < 0.9 && dpx < 4.5) || (dpx < 0.9 && a < 4.5)) best.put(m < 3 ? 0 : 1);
        }
        // The bright outer edge
        if (dpx < 2) {
            double life = (110 + 70 * (1 - s)) * L * (dpx < 1 ? 1 : 0.75);
            if (tau < life && !(s > 0.5 && ((int) a) % 3 == 0) && !(tau > life * 0.6 && (((int) a) + (int) Math.floor(t / 20)) % 2 == 0)) {
                best.put((a < 5 ? 0 : s < 0.2 ? 1 : s < 0.45 ? 2 : 3) + (dpx < 1 ? 0 : 1));
            }
        }
        // Four star tracks, going out from the tail forward, each broken its own way
        for (int i = 0; i < 4; i++) {
            double[] lane = LANES[i];
            double row = Math.max(1.5, w * lane[0]);
            if (row > w - 0.4) continue;
            if (Math.abs(dpx - row) >= 0.55 || a < 3 + i * 3 || a > len * lane[1]) continue;
            double life = (100 + 80 * (1 - s)) * L * (1 - 0.15 * i);
            if (tau > life) continue;
            int seg = (int) lane[2], gap = (int) lane[3];
            double u = a + Math.floor(h32(i, sd, 31) * seg);
            if (u % (seg + gap) >= seg) continue;
            best.put(s < lane[1] * 0.45 ? lane[4] : lane[5]);
        }
        // Sparse dust
        if (dpx >= 2 && tau < (80 + 60 * (1 - s)) * L) {
            float v = vnoise(a / 3, dpx / 2, sd + 5);
            if (v > 0.66) best.put(v > 0.8 ? 6 : 7);
        }
        return best.v;
    }
}
