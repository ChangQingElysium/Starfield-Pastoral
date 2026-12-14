package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The carving knife's trail painters: the back-cut's light-only steel crescent, a thrust's
 * needle of light and the puncture star where it lands. Every function returns a palette index
 * into {@link #PAL} or NaN for an empty texel. Mirrors
 * {@code build/work/weapon-vfx-craft/preview/knife_paint.js} line for line.
 */
final class KnifePixels {
    /** White, cold white, four steel greys and a deep slate. */
    static final int[] PAL = {0xFFFFFF, 0xE6EEF2, 0xC8D4DC, 0xA9B6C1, 0x8E9BA8, 0x717D8B, 0x56606E, 0x3D4552,
            0x262B35};
    static final int NEEDLE_ROWS = 11, NEEDLE_MID = 5;
    static final int PUNCT = 33, PUNCT_MID = 16;
    private static final double[] RAY = {0.4636, 1.1071};

    private KnifePixels() {}

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    /**
     * The steel crescent, light only: a white outer edge, a bright head and pale streaks along
     * the path. A glint runs from head to tail along the edge; once swept, each column gives way
     * from the inner side out to the edge, which breaks into dashes and a last few sparks.
     * {@code a}: px behind the head, {@code dpx}: px in from the outer edge, {@code t}: ms since
     * the cut began, {@code pass}: when the tip swept this column, {@code width}: band width at a.
     */
    static float crescent(double a, double dpx, double t, double len, DoubleUnaryOperator width, double cut,
            double pass, double clear, BladeMotion.SlashStyle st) {
        if (dpx < 0) return Float.NaN;
        double w = width.applyAsDouble(a), tau = t - pass, l0 = st.life();
        int sd = st.seed() * 101;
        double life = (70 + 60 * vnoise((float) (a / 26), 1, 11 + sd) + (a / len < 0.3 ? 30 * (1 - a / len / 0.3) : 0))
                * l0 * clear;
        if (w <= 0.4 || dpx >= w) return Float.NaN;
        double s = a / len, d = dpx / w, base;
        if (dpx < 1) {
            base = 0;
            if (s > 0.5 && (int) a % 3 == 0) return Float.NaN;
            if (s > 0.5) base = 1;
        } else if (dpx < 2) {
            base = 1 + s;
        } else if (d > 0.82) {
            base = 4;
        } else {
            double streak = vnoise((float) (a / 7), (float) (dpx / 0.55), 3 + sd), bright = Math.max(0, 0.62 * (1 - s / 0.55));
            if (d < bright) base = d < bright * 0.5 ? 0 : 1;
            else base = (d < 0.32 ? 2 : 2.8) + (streak > 0.62 ? -1 : streak < 0.3 ? 0.6 : 0);
            // Toward the tail the inner side splits into fine lines along the path.
            if (s > 0.3 && d > 0.4) {
                double k = clamp((s - 0.3) / 0.4);
                boolean gap1 = Math.abs(d - 0.56) < 0.07 + 0.06 * k, gap2 = Math.abs(d - 0.74) < 0.05 + 0.07 * k;
                if ((gap1 && s > 0.34) || (gap2 && s > 0.45)) return Float.NaN;
            }
        }
        if (dpx >= 2) base += 1.2 * Math.max(0, s - 0.42);
        if (s < 0.12 && d < 0.6) base = Math.min(base, 1);
        // The glint runs along the edge from head to tail.
        if (t > cut - 20 && t < cut + 110) {
            double g = len * (0.06 + 0.62 * clamp((t - cut + 20) / 130));
            if (Math.abs(a - g) < 2.5 && dpx < 2.5) base = 0;
            if (Math.abs(a - g) < 0.8 && dpx < 4) base = Math.min(base, 1);
        }
        if (tau > life) {
            return tau < life + 40 && dpx < 2 && h32((int) a, sd) > 0.93 ? (tau < life + 20 ? 0 : 2) : Float.NaN;
        }
        double k = clamp((tau - 20) / (life - 20));
        double edge = 1.05 - 1.15 * k + (h32((int) (a / 2), sd, 7) - 0.5) * 0.18;
        if (dpx >= 1 && d > edge) return Float.NaN;
        if (dpx < 1 && k > 0.45 && ((int) (a / 2) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
        double idx = base + 1.4 * k;
        return idx < 5 ? (float) idx : Float.NaN;
    }

    /**
     * A thrust's spear of light out of the tip: an elongated diamond point, lit above and shaded
     * below with a dark line under it, a shaft that thins and breaks toward the back, two
     * chevrons of torn air and two dashed speed lines. Once it lands it retracts into the point
     * and cools. {@code a}: px behind the far point, {@code row}: 0 at the top.
     */
    static float needle(double a, int row, double t, double reach, double land) {
        int off = row - NEEDLE_MID, ao = Math.abs(off);
        double q = t <= land ? 0 : (t - land) / 70;
        if (a > reach * (1 - q)) return Float.NaN;
        double s = a / Math.max(1, reach), idx = Double.NaN;
        // Diamond point: opens to half width 2 over 0–5 px, closes to 0.5 by 15.
        double hw = a < 5 ? a * 0.42 : Math.max(0.5, 2.1 - (a - 5) * 0.16);
        if (a >= 0.5 && a < 15) {
            if (ao <= hw) idx = ao == 0 ? (a < 8 ? 0 : 1) : off < 0 ? (ao == 1 ? 1 : 2) : (ao == 1 ? 3 : 4);
            else if (off == (int) Math.floor(hw) + 1 && a > 1.5 && a < 13) idx = 7;
        }
        // Shaft.
        if (Double.isNaN(idx) && a >= 13 && ao == 0 && !(s > 0.72 && (int) a % 3 == 0)) idx = s < 0.45 ? 1 : 2 + (s - 0.45) * 5;
        if (Double.isNaN(idx) && a >= 13 && a < 20 && off == -1) idx = 3;
        if (t < land) {
            // Chevrons opening back from the point; the second a beat later and paler.
            double[][] chevrons = {{4, 2}, {11, 4}};
            for (double[] chevron : chevrons) {
                double k = a - chevron[0];
                if (k >= 1 && k < 9) {
                    long want = Math.round(k * 0.5) + 1;
                    if (ao == want && (int) k % 4 != 3 && Double.isNaN(idx)) idx = chevron[1] + (k > 5 ? 1 : 0);
                }
            }
            // Dashed speed lines outside.
            if (ao == 4 && a >= 15 && a < 27 && (int) (a + (off > 0 ? 2 : 0)) % 4 < 2 && Double.isNaN(idx)) idx = a < 19 ? 4 : 6;
        }
        if (Double.isNaN(idx)) return Float.NaN;
        idx += q * 4.5;
        return idx < 8.6 ? (float) idx : Float.NaN;
    }

    /**
     * The puncture, facing the camera: speed lines converge, a four-point star flashes over a
     * diamond core, the lines rebound outward between its points, four arcs of air break up
     * and a few steel chips fly. {@code (x, y)}: texel, y down.
     */
    static float punct(int x, int y, double t, double land, int seed) {
        double tau = t - land;
        int dx = x - PUNCT_MID, dy = y - PUNCT_MID;
        double ang = Math.atan2(dy, dx);
        float best = Float.NaN;
        // Converging lines: eight, long and short in turn.
        if (tau > -20 && tau < 4) {
            double q = Math.min(1, (tau + 20) / 22);
            for (int k = 0; k < 8; k++) {
                double head = 15.5 - 12 * q * q, f = onRay(dx, dy, rayAngle(k), head, head + (k % 2 == 1 ? 3 : 6));
                if (f >= 0) best = put(best, f < 0.35 ? 0 : f < 0.7 ? 2 : 4);
            }
        }
        // Four-point star: long first, then shrinking, with a diamond core.
        if (tau >= 0 && tau < 48) {
            double k = tau / 48, arm = 1 + 11 * Math.pow(1 - k, 1.6), core = 2.4 * (1 - tau / 30);
            int ax = Math.abs(dx), ay = Math.abs(dy);
            double shade = tau / 16;
            if (core > 0 && ax + ay <= core) best = put(best, 0);
            if ((ax < 0.6 && ay <= arm) || (ay < 0.6 && ax <= arm)) {
                double f = Math.max(ax, ay) / arm;
                best = put(best, Math.min(6, f * 3 + shade));
            }
            if (tau < 20 && Math.abs(ax - ay) < 0.6 && ax >= 1 && ax <= 2) best = put(best, 2);
        }
        // Rebound: the lines burst back out between the star's points.
        if (tau >= 2 && tau < 40) {
            double q = (tau - 2) / 38, head = 2 + 13 * (1 - Math.pow(1 - q, 2)), len = Math.max(1, 4 * (1 - q));
            for (int k = 0; k < 8; k++) {
                if (h32(k, seed, 7) < 0.3) continue;
                double f = onRay(dx, dy, rayAngle(k) + Math.PI / 4, head - len, head);
                if (f >= 0) best = put(best, Math.min(7, (1 - f) * 2 + q * 4));
            }
        }
        // Air: four arcs off the star's axes, breaking up as they spread.
        if (tau >= 12 && tau < 80) {
            double k = (tau - 12) / 68, r = 4 + 10 * (1 - Math.pow(1 - k, 2.2)), rr = Math.hypot(dx, dy * 1.15);
            if (Math.abs(rr - r) < 0.62) {
                double u = (ang / (Math.PI / 2) + 0.5) % 1;
                if (u < 0) u += 1;
                int arc = (int) Math.floor((ang + Math.PI) / (Math.PI / 2) + 0.5) % 4;
                double gap = 0.24 + 0.3 * k;
                if (Math.abs(u - 0.5) < 0.5 - gap && h32(arc, seed, 9) > 0.15) best = put(best, Math.min(7, 1 + k * 6));
            }
        }
        // Steel chips.
        if (tau >= 6 && tau < 95) {
            for (int k = 0; k < 6; k++) {
                double th = h32(k, seed, 5) * 6.2832, sp = 8 + 7 * h32(k, seed, 6), q = (tau - 6) / 89;
                double e = 1 - Math.pow(1 - q, 2);
                double px = Math.cos(th) * (3 + sp * e), py = Math.sin(th) * (3 + sp * e) + 10 * q * q;
                if (Math.abs(dx - px) < 0.5 && Math.abs(dy - py) < 0.5) best = put(best, Math.min(8, 2 + q * 6));
                else if (k < 2 && q < 0.5 && Math.abs(dx - px + Math.cos(th)) < 0.5 && Math.abs(dy - py + Math.sin(th)) < 0.5) {
                    best = put(best, Math.min(8, 4 + q * 6));
                }
            }
        }
        return best;
    }

    private static float put(float best, double i) {
        return Float.isNaN(best) || i < best ? (float) i : best;
    }

    private static double rayAngle(int k) {
        return (k / 2) * Math.PI / 2 + RAY[k % 2];
    }

    /** Where (dx, dy) lies along a ray between lo and hi, 0 to 1, stepping on the major axis; -1 off it. */
    private static double onRay(int dx, int dy, double angle, double lo, double hi) {
        double c = Math.cos(angle), sn = Math.sin(angle), along = dx * c + dy * sn;
        if (along < lo || along > hi) return -1;
        boolean on = Math.abs(c) >= Math.abs(sn) ? dy == Math.round(dx * sn / c) : dx == Math.round(dy * c / sn);
        return on ? (along - lo) / Math.max(1.0E-3, hi - lo) : -1;
    }
}
