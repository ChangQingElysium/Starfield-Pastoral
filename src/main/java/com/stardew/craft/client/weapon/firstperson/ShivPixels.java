package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.stardew.craft.client.weapon.glow.PixelGrid;
import java.util.function.DoubleUnaryOperator;

/**
 * The dragontooth shiv's pixels, in the cutlass's family of bone white and dragon purple but a size
 * smaller and wilder. A stab shoots a hooked fang out along the blade on a broken purple shaft, with
 * two barbs and flickering sparks; where it lands, two teeth bite shut on a small four-point star,
 * leaving two holes that tear open the way the blade rips out, chips of bone and two rising wisps.
 * The backhand rake leaves three parallel claw lines. The breath's puffs and the flame on the tip
 * while it lasts are here too.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/shiv_paint.js}.
 */
public final class ShivPixels {
    /** Bone white, pinks and purples to the deep violet rim. */
    public static final int[] PAL = {0xFFF4E2, 0xFFE2EC, 0xF6B4F2, 0xEC7FFF, 0xC88CF0, 0xB670E5, 0x9658CF, 0x7545B7,
            0x4A2A8A};
    public static final int BITE_ROWS = 11, BITE_MID = 5;
    public static final int BITE = 33, BITE_C = 16;
    public static final int PUFF = 16, FLAME_W = 16, FLAME_H = 20;

    private ShivPixels() {}

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double easeOut(double q) {
        return 1 - Math.pow(1 - q, 3);
    }

    /**
     * The stab's fang: {@code a} texels back from the far point, {@code row} across (the middle is
     * {@link #BITE_MID}, down is positive), {@code len} long now, landing at {@code land} ms.
     */
    static float fangNeedle(double a, int row, double t, double len, double land) {
        int off = row - BITE_MID;
        double q = t <= land ? 0 : (t - land) / 70;
        if (a > len * (1 - q)) return Float.NaN;
        double s = a / Math.max(1, len);
        double idx = Double.NaN;
        // The head: the middle hooks down at the point, wide above and narrow below.
        if (a >= 0.5 && a < 14) {
            double c = a < 6 ? (6 - a) * 0.35 : 0, hw = a < 6 ? 0.4 + a * 0.33 : Math.max(0.5, 2.4 - (a - 6) * 0.2), d = off - c;
            if (Math.abs(d) <= hw) {
                if (a < 3) idx = 0;
                else if (Math.abs(d) < 0.5) idx = a < 9 ? 1 : 3;
                else if (d < 0) idx = d <= -hw + 1 ? 0 : 2;
                else idx = d >= hw - 1 ? 6 : 4;
            } else if (off == Math.floor(c + hw) + 1 && a > 2 && a < 12) {
                idx = 8;
            }
        }
        // The shaft, darker and broken toward the back.
        if (Double.isNaN(idx) && a >= 13 && off == 0 && !(s > 0.7 && (long) a % 3 == 0)) idx = s < 0.45 ? 3 : 4 + (s - 0.45) * 5;
        if (Double.isNaN(idx) && a >= 13 && a < 22 && off == 1) idx = 7;
        if (t < land + 30) {
            // Two barbs: the upper one slants back and up, the lower one four texels later back and down.
            if (t < land) {
                for (int[] b : new int[][] {{16, -1}, {20, 1}}) {
                    int a0 = b[0], sg = b[1];
                    for (int k = 0; k < 4; k++) {
                        if (Double.isNaN(idx) && Math.round(a) == a0 + k && off == sg * (1 + Math.round(k * 0.6)))
                            idx = sg < 0 ? (k < 2 ? 1 : 3) : (k < 2 ? 5 : 6);
                    }
                }
            }
            // Sparks: a slot every seven texels, about half filled, two or three rows off the shaft, flickering.
            if (Double.isNaN(idx) && a >= 12) {
                int i = (int) Math.round(a / 7);
                if (h32(i, 3, 51) > 0.45 && Math.abs(a - (i * 7 + (h32(i, 3, 52) - 0.5) * 3)) < 0.5) {
                    int r = (h32(i, 3, 53) < 0.5 ? -1 : 1) * (2 + (int) Math.floor(h32(i, 3, 54) * 2));
                    if (off == r && (i + (long) Math.floor(t / 40)) % 3 != 0) idx = h32(i, 3, 55) < 0.5 ? 3 : 5;
                }
            }
        }
        if (Double.isNaN(idx)) return Float.NaN;
        idx += q * 4.5;
        return idx < 8.6 ? (float) idx : Float.NaN;
    }

    /**
     * The bite where a stab lands, {@link #BITE} square and facing the camera; {@code (tx, ty)} is
     * the unit direction it tears, x right and y down on the board.
     */
    static float bite(int x, int y, double t, double land, double tx, double ty, int seed) {
        double tau = t - land;
        int dx = x - BITE_C, dy = y - BITE_C;
        double px = -ty, py = tx;
        double[] best = {Double.NaN};
        java.util.function.DoubleConsumer put = i -> {
            if (Double.isNaN(best[0]) || i < best[0]) best[0] = i;
        };
        double u = dx * tx + dy * ty, v = dx * px + dy * py;
        // The jaws: two curved teeth close from either side (-30 to 4 ms).
        if (tau >= -30 && tau < 4) {
            double q = clamp((tau + 30) / 30), c = 13 - 9 * q * q;
            for (int sg : new int[] {-1, 1}) {
                double vv = -(v - sg * c) * sg, len = 7;
                if (vv >= 0 && vv <= len) {
                    double hw = 0.5 + vv / len * 2.2, uu = u + sg * vv * vv * 0.05;
                    if (Math.abs(uu) <= hw) put.accept(vv < 1.5 ? 0 : Math.abs(uu) > hw - 1 ? (uu * sg > 0 ? 7 : 3) : vv < 4 ? 1 : 2);
                }
            }
        }
        // A small four-point star, long along the tear, with a white heart.
        if (tau >= 0 && tau < 40) {
            double k = tau / 40, along = 1 + 7 * Math.pow(1 - k, 1.5), across = 1 + 4 * Math.pow(1 - k, 1.5);
            double au = Math.abs(u), av = Math.abs(v);
            if (au + av <= 2.2 * (1 - tau / 24)) put.accept(0);
            if ((av < 0.6 && au <= along) || (au < 0.6 && av <= across)) {
                double f = Math.max(au / along, av / across);
                put.accept(Math.min(6, f * 3 + tau / 14));
            }
        }
        // Two holes, each tearing open: two texels wide and lit at the front, one and broken behind.
        for (int[] h : new int[][] {{-1, 15}, {1, 12}}) {
            int sg = h[0], l0 = h[1];
            double dv = v - sg * 3.5;
            if (tau >= 0 && tau < 120) {
                double au = Math.abs(u), av = Math.abs(dv);
                if (au < 0.6 && av < 1.6) put.accept(tau < 25 ? 0 : av < 0.6 ? 8 : 7);
                else if (au < 1.6 && av < 0.6 && u > 0) put.accept(tau < 25 ? 1 : tau < 70 ? 4 : 6);
            }
            if (tau >= 8 && tau < 140) {
                double k = (tau - 8) / 40, len = l0 * easeOut(clamp(k)), gone = clamp((tau - 60) / 80) * len;
                if (u >= 1 + gone && u <= len) {
                    int step = (int) Math.floor(u / 3);
                    double jit = (h32(step, seed, 61 + sg) - 0.5) * 1.4, f = u / l0, dd = dv - jit;
                    boolean wide = f < 0.6;
                    if (!(tau > 75 && (step + (long) Math.floor(tau / 20)) % 3 == 0)) {
                        if (Math.abs(dd) < 0.5) put.accept(len - u < 1.5 && tau < 55 ? 0 : Math.min(8, (f < 0.3 ? 1 : f < 0.6 ? 2 : 4) + (tau - 8) / 45));
                        else if (wide && dd * sg > 0 && Math.abs(dd) < 1.5) put.accept(Math.min(8, 5 + (tau - 8) / 50));
                    }
                }
            }
        }
        // Bone chips thrown the way it tears, falling.
        if (tau >= 6 && tau < 100) {
            for (int k = 0; k < 4; k++) {
                double an = (h32(k, seed, 65) - 0.5) * 1.6, c = Math.cos(an), sn = Math.sin(an), sp = 7 + 6 * h32(k, seed, 66);
                double q = (tau - 6) / 94, e = 1 - Math.pow(1 - q, 2);
                double ux = tx * c - ty * sn, uy = ty * c + tx * sn, cx = ux * (3 + sp * e), cy = uy * (3 + sp * e) + 9 * q * q;
                if (Math.abs(dx - cx) < 0.5 && Math.abs(dy - cy) < 0.5) put.accept(Math.min(8, q * 5));
                else if (q < 0.5 && Math.abs(dx - cx + ux) < 0.5 && Math.abs(dy - cy + uy) < 0.5) put.accept(Math.min(8, 2 + q * 5));
            }
        }
        // Two purple wisps rise out of the holes, swaying.
        if (tau >= 20 && tau < 150) {
            for (int sg : new int[] {-1, 1}) {
                double q = (tau - 20) / 130, hx = px * sg * 3, hy = py * sg * 3;
                for (int j = 0; j < 4; j++) {
                    double rise = 2 + j * 1.6 + q * 9;
                    long wx = Math.round(hx + Math.sin(q * 6 + j * 0.8 + sg) * 1.3), wy = Math.round(hy - rise);
                    if (dx == wx && dy == wy && j < 4 - Math.floor(q * 4)) put.accept(Math.min(8, 2 + j + q * 3));
                }
            }
        }
        return (float) best[0];
    }

    /** {position across the width, texels the head trails, length} of the three claws. */
    private static final double[][] CLAWS = {{0, 0, 1}, {0.45, 4, 0.9}, {0.85, 8, 0.78}};

    /** The rake: three claw lines. Coordinates as {@link PixelSlash} ({@code a} from the head, {@code dpx} in from the rim). */
    static float claw(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0) return Float.NaN;
        double w = wAt.applyAsDouble(a);
        if (w <= 0.4) return Float.NaN;
        double tau = t - pass, s = a / len;
        int sd = st.seed() * 97;
        for (int i = 0; i < 3; i++) {
            double pos = CLAWS[i][0], lag = CLAWS[i][1], lenK = CLAWS[i][2];
            if (a < lag || a > len * lenK) continue;
            double jit = (h32((int) Math.floor(a / 5), i, sd) - 0.5) * 0.9, at = Math.max(0.5, pos * w) + jit;
            double m = (a - lag) / Math.max(1, len * lenK - lag);
            double thick = (i == 0 ? 0.6 : 0.45) + (i == 0 ? 0.9 : 0.6) * Math.sin(Math.PI * Math.min(1, m * 1.6)) * (m < 0.6 ? 1 : 0);
            if (Math.abs(dpx - at) > thick) continue;
            double life = (110 + 60 * h32((int) Math.floor(a / 6), i, sd + 1)) * st.life() * clear, k = tau / life;
            if (k >= 1) return Float.NaN;
            if (k > 0.4 && ((long) (a / 2) + (long) Math.floor(t / 20) + i) % 3 == 0) return Float.NaN;
            double base = a - lag < 5 ? 0 : s < 0.3 ? 1 : s < 0.55 ? 3 : s < 0.8 ? 5 : 7;
            // A highlight runs down the outer claw from head to tail.
            if (i == 0 && t > cut - 20 && t < cut + 90) {
                double g = len * (0.05 + 0.6 * clamp((t - cut + 20) / 110));
                if (Math.abs(a - g) < 2.5) base = 0;
            }
            double idx = base + 3 * k;
            return idx < 8.6 ? (float) idx : Float.NaN;
        }
        // Purple dust between the claws, a few motes, short-lived.
        int i = (int) Math.round(a / 9);
        if (h32(i, sd, 71) > 0.6 && Math.abs(a - i * 9) < 0.5) {
            double at = w * (0.2 + 0.5 * h32(i, sd, 72));
            if (Math.abs(dpx - at) < 0.5 && tau > 20 && tau < 20 + 120 * h32(i, sd, 73)) return 6;
        }
        return Float.NaN;
    }

    /** Writes a rounded index, as the previews' grid does. */
    public static void set(PixelGrid g, double x, double y, double i) {
        g.set(x, y, (int) Math.round(i));
    }

    /** One puff of the breath, {@link #PUFF} square, {@code age} ms old; gone at 360. */
    public static void puff(PixelGrid g, double age, int seed) {
        int t = (int) Math.floor(age / 20) * 20;
        if (t < 0 || t >= 360) return;
        double q = t / 360.0, r0 = 2 + 5.2 * easeOut(Math.min(1, q / 0.55)), c = 7.5, hole = q > 0.4 ? r0 * (q - 0.4) * 1.5 : 0;
        for (int y = 0; y < PUFF; y++) {
            for (int x = 0; x < PUFF; x++) {
                double dx = x + 0.5 - c, dy = y + 0.5 - c, r = Math.hypot(dx, dy);
                // Lobed by angle like a flame, not a disc.
                double sec = (Math.atan2(dy, dx) / Math.PI + 1) * 4;
                int s0 = (int) Math.floor(sec);
                double fr = sec - s0, lobe = h32(s0 & 7, seed, 3) * (1 - fr) + h32((s0 + 1) & 7, seed, 3) * fr;
                double n = h32(x >> 1, y >> 1, seed + t / 60), edge = r0 * (0.62 + 0.5 * lobe) * (0.9 + 0.2 * n);
                if (r > edge || r < hole) continue;
                if (q > 0.3 && n < (q - 0.3) * 1.7) continue;
                double f = r / edge;
                g.set(x, y, (int) Math.min(8, Math.round((f < 0.3 ? (q < 0.2 ? 0 : 1) : f < 0.6 ? 3 : f < 0.85 ? 4 : 6) + q * 3)));
            }
        }
    }

    /**
     * The flame on the tip while the breath lasts, {@link #FLAME_W} by {@link #FLAME_H}, standing on
     * the bottom row; {@code grow} from 0 to 1 is how tall it has grown.
     */
    public static void tipFlame(PixelGrid g, double age, double grow, int seed) {
        int t = (int) Math.floor(age / 40) * 40;
        if (grow <= 0) return;
        double tall = FLAME_H * grow, cx = FLAME_W / 2.0;
        for (int y = 0; y < FLAME_H; y++) {
            int h = FLAME_H - 1 - y;
            if (h > tall) continue;
            double f = h / Math.max(1, tall), sway = Math.sin(t / 110.0 + h * 0.33) * h * 0.09;
            double hw = (3.4 * Math.pow(1 - f, 0.75) + 0.4) * Math.min(1, grow * 1.5);
            for (int x = 0; x < FLAME_W; x++) {
                double dx = x + 0.5 - cx - sway, ad = Math.abs(dx);
                // The upper half splits into two or three tongues.
                boolean tongue = f > 0.45 ? Math.abs(Math.sin(dx * 1.3 + seed + t / 170.0)) > 0.45 - f * 0.2 : true;
                if (!tongue || ad > hw) continue;
                if (f > 0.5 && h32(x, h >> 1, seed + t / 80) < (f - 0.5) * 0.9) continue;
                g.set(x, y, ad < hw * 0.35 && f < 0.45 ? (f < 0.2 ? 0 : 1) : f < 0.3 ? 2 : f < 0.6 ? 3 : f < 0.8 ? 5 : 6);
            }
        }
        // An ember.
        int k = t / 160;
        double ph = (t % 160) / 160.0;
        if (h32(k, seed, 91) > 0.4) {
            long ex = Math.round(cx + (h32(k, seed, 92) - 0.5) * 6), ey = Math.round(FLAME_H - 1 - tall * (0.7 + ph * 0.6));
            if (ey >= 0) g.set(ex, ey, ph < 0.5 ? 2 : 5);
        }
    }
}
