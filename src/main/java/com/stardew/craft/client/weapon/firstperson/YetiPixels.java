package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.stardew.craft.client.weapon.glow.PixelGrid;
import java.util.function.DoubleUnaryOperator;

/**
 * Pixel painters of the yeti tooth, in the blues of its sprite and with no outline. Mirrors
 * {@code frostPixel}, {@code crystalSprite}, {@code crackPixel} and {@code paintFrostMark} in
 * {@code build/work/weapon-vfx-craft/preview/yeti_paint.js}.
 */
public final class YetiPixels {
    /** Ice white, pale cyan, the sprite's blues, down to indigo. */
    public static final int[] PAL = {0xF6FFFF, 0xC4F4FF, 0x84E2FF, 0x48C4FA, 0x2C9CF0, 0x2474DC, 0x2452BE, 0x273A96,
            0x1F2468};
    public static final int CRYSTAL_W = 16, CRYSTAL_H = 28, CRYSTAL_LIFE = 360;
    public static final int CRACK_ROWS = 11, CRACK_PPB = 16;
    private static final double SLANT = 0.7, RAKE = 0.55;
    private static final double[][] SPIKES = {{0.12, 1}, {0.3, 0.82}, {0.48, 0.64}};

    private YetiPixels() {}

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double easeOut(double q) {
        double k = 1 - clamp(q);
        return 1 - k * k * k;
    }

    // ---- the swing ----

    /** The ice face a texel sits on: {index, position across it 0..1, its width}. Faces are cut slanted. */
    private static double[] facet(double a, double dpx, int sd) {
        double u = a + SLANT * dpx, pos = -4;
        for (int i = 0; i < 400; i++) {
            double p = 7 + 4 * h32(i, sd, 5);
            if (u < pos + p) return new double[] {i, (u - pos) / p, p};
            pos += p;
        }
        return new double[] {400, 0, 8};
    }

    /** Three ice prisms raked back off the inner edge: a lit face, a bright ridge, a shaded face, white tips. */
    private static double spike(double a, double dpx, double wFull, double len, DoubleUnaryOperator bodyAt) {
        double ca = Math.cos(RAKE), sa = Math.sin(RAKE);
        for (double[] sp : SPIKES) {
            double a0 = sp[0] * len, k = sp[1], l = wFull * 0.85 * k, hw = Math.max(1.8, wFull * 0.28 * k);
            double root = bodyAt.applyAsDouble(a0) - 1.5, du = a - a0, dv = dpx - root;
            double u = du * sa + dv * ca, v = du * ca - dv * sa;
            if (u < 0 || u > l) continue;
            double f = u / l, half = hw * (1 - f);
            if (Math.abs(v) > half + 0.25) continue;
            if (f > 0.78) return 0;
            if (Math.abs(v) < 0.6 && f > 0.1) return 1;
            if (v < 0) return f < 0.4 ? 3 : 2;
            return v > half - 1 && half > 1.4 ? 7 : f < 0.4 ? 5 : 4;
        }
        return Double.NaN;
    }

    /** Ice motes inside the path: a white texel with a cross of light that drifts inward and twinkles out. */
    private static double spark(double a, double dpx, double tau, double len, DoubleUnaryOperator wAt, int sd) {
        int i = Math.round((float) (a / 13));
        for (int j = i - 1; j <= i + 1; j++) {
            if (h32(j, sd, 21) < 0.45) continue;
            double ac = j * 13 + (h32(j, sd, 22) - 0.5) * 6;
            if (ac < len * 0.08 || ac > len * 0.85) continue;
            double age = tau - 25 - 50 * h32(j, sd, 23);
            if (age < 0 || age > 240) continue;
            double dc = wAt.applyAsDouble(ac) * (0.78 + 0.2 * h32(j, sd, 24)) + 2 + age * 0.016;
            double da = Math.abs(a - ac), dd = Math.abs(dpx - dc);
            if (da < 0.5 && dd < 0.5) return age < 110 ? 0 : age < 190 ? 1 : 3;
            boolean arm = age < 50 || (age < 150 && Math.floor(age / 40) % 2 == 1);
            if (arm && ((da < 1.5 && dd < 0.5) || (dd < 1.5 && da < 0.5))) return age < 50 ? 1 : 2;
        }
        return Double.NaN;
    }

    /** Two broken one-texel lines of cold just inside the band, gone before it. */
    private static double streak(double a, double dpx, double tau, double len, double body, int sd, double life) {
        if (a < len * 0.1 || a > len * 0.8) return Double.NaN;
        double[][] lanes = {{2.2, 0}, {4.6, 1}};
        for (double[] ln : lanes) {
            int lane = (int) ln[1];
            if (Math.abs(dpx - (body + ln[0])) >= 0.5) continue;
            double pos = len * 0.1 + 6 * h32(lane, sd, 31);
            for (int i = 0; pos < a && i < 400; i++) {
                double on = 8 + 16 * h32(i, sd, 32 + lane), gap = 5 + 9 * h32(i, sd, 34 + lane);
                if (a < pos + on) {
                    double q = (a - pos) / on, end = life * (lane == 1 ? 0.45 : 0.6) * (1 - 0.4 * q);
                    if (tau > end) return Double.NaN;
                    return (lane == 1 ? 3 : 2) + 2 * Math.max(0, tau / end - 0.4);
                }
                pos += on + gap;
            }
        }
        return Double.NaN;
    }

    /**
     * The swing: an ice-white edge, a pale band, the blue body cut into slanted faces with short
     * bright ridges, a deep inner rim; prisms, motes and two cold lines inside. The prisms snap off
     * first, the edge breaks into dashes, and each face shrinks to a chip and goes out.
     */
    static float frost(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0) return Float.NaN;
        double w = wAt.applyAsDouble(a);
        if (w <= 0.4) return Float.NaN;
        double tau = (double) t - pass, s = (double) a / len, body = w * 0.66, wFull = st.width() * 32 * (0.55 + 0.45 * h), l0 = st.life();
        int sd = st.seed() * 89;
        double[] fc = facet(a, dpx, sd);
        int fi = (int) fc[0];
        double fq = fc[1], p = fc[2], fh = h32(fi, sd, 1);
        double life = (100 + 80 * h32(fi, sd, 3) + (s < 0.3 ? 60 * (1 - s / 0.3) : 0)) * l0 * clear;
        if (dpx >= body) {
            double sp = spike(a, dpx, wFull, len, x -> wAt.applyAsDouble(x) * 0.66);
            if (Double.isNaN(sp)) {
                double g = spark(a, dpx, tau, len, wAt, sd);
                return (float) (Double.isNaN(g) ? streak(a, dpx, tau, len, body, sd, life) : g);
            }
            double k = clamp(tau / (life * 0.55));
            if (k >= 1) return Float.NaN;
            return (float) (sp + 1.5 * k);
        }
        double d = dpx / body, base;
        if (dpx < 1) {
            base = s < 0.45 ? 0 : 1;
            if (s > 0.55 && ((int) a) % 3 == 0) return Float.NaN;
        } else if (dpx < 2.2) {
            base = s < 0.3 ? 1 : 2;
        } else {
            double bright = Math.max(0.2, 0.44 * (1 - s / 0.6));
            if (d < bright) base = d < bright * 0.5 ? 2 : 3;
            else if (d > 0.88) base = 7;
            else if (d > 0.7) base = 6;
            else {
                base = 4 + (fh > 0.66 ? -1 : fh < 0.3 ? 1 : 0);
                if (fq < 1.3 / p && fh > 0.35 && d > 0.38 && d < 0.62) base = 2;
            }
            base += 1.1 * Math.max(0, s - 0.5);
        }
        if (s < 0.08 && dpx < w * 0.5) base = Math.min(base, 1);
        // A glint runs down the edge from head to tail.
        if (t > cut - 20 && t < cut + 100) {
            double g = len * (0.05 + 0.6 * clamp((t - cut + 20) / 120));
            if (Math.abs(a - g) < 2.5 && dpx < 2.5) base = 0;
        }
        if (dpx < 1) {
            double k = clamp((tau - 40) / (life - 40));
            if (k > 0.4 && (((int) (a / 2)) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
            if (tau > life) return Float.NaN;
            return (float) (base + k);
        }
        if (tau <= life) return (float) (base + 0.6 * clamp((tau - 40) / (life - 40)));
        // Each face shrinks toward its middle and goes out.
        double k = clamp((tau - life) / (80 * l0));
        if (k >= 1) return Float.NaN;
        double half = body / 2, dq = dpx < half ? dpx - 1 : dpx - half, dl = dpx < half ? half - 1 : body - half;
        double toEdge = Math.min(fq, 1 - fq) * p, depthIn = Math.min(dq, dl - dq);
        if (toEdge < k * p * 0.45 + 0.8 || depthIn < k * dl * 0.45 + 0.6) return Float.NaN;
        double idx = base + 0.6 + 1.8 * k;
        return idx < 8.6 ? (float) idx : Float.NaN;
    }

    // ---- the spine: crystal clusters and the ground crack ----

    private static final double[][][] CLUSTERS = {
            {{8, 0, 22, 7}, {4.5, -0.38, 13, 5}, {11.5, 0.42, 11, 5}},
            {{8, 0.08, 18, 7}, {4, -0.5, 10, 4}, {12, 0.3, 14, 5}},
            {{7, -0.1, 20, 6}, {11, 0.5, 12, 5}},
            {{9, 0.1, 15, 6}, {5, -0.3, 17, 6}, {12.5, 0.55, 8, 4}}};

    /**
     * One crystal cluster, {@link #CRYSTAL_W} by {@link #CRYSTAL_H}, {@code age} ms after it broke
     * the ground: two or three prisms grow in 70 ms, hold, then snap in the middle at 230 ms, the
     * top sliding off and the root sinking, gone at {@link #CRYSTAL_LIFE}. A ring of frost at the foot.
     */
    public static void crystal(PixelGrid g, int age, int variant) {
        int t = (int) Math.floor(age / 20.0) * 20;
        if (t < 0 || t >= CRYSTAL_LIFE) return;
        double grow = easeOut(clamp(t / 70.0)), brk = clamp((t - 230) / 130.0);
        for (double[] pr : CLUSTERS[variant & 3]) {
            double bx = pr[0], ang = pr[1], hgt = pr[2], wid = pr[3];
            double ux = Math.sin(ang), uy = Math.cos(ang), hh = hgt * grow, cutAt = 0.45 * hgt;
            for (int gy = 0; gy < CRYSTAL_H; gy++) {
                for (int gx = 0; gx < CRYSTAL_W; gx++) {
                    double y = CRYSTAL_H - gy - 0.5, x = gx + 0.5;
                    double px = x - bx, py = y + brk * hgt * 0.5, u = px * ux + py * uy;
                    int shade = 0;
                    if (brk > 0 && u > cutAt) {
                        px = x - bx - ux * brk * 4 - Math.signum(ang == 0 ? 1 : ang) * brk * 3;
                        py = y + brk * 7;
                        u = px * ux + py * uy;
                        if (u <= cutAt + 1) continue;
                        shade = (int) Math.round(brk * 2.5);
                    } else if (brk > 0) {
                        shade = (int) Math.round(brk * 2);
                    }
                    double v = -px * uy + py * ux;
                    if (u < 0 || u > hh) continue;
                    if (brk > 0 && Math.abs(u - cutAt) < 0.8) continue;
                    double f = u / hgt, hw = Math.max(0.5, wid / 2 * (1 - u / Math.max(hh, 1) * 0.92));
                    if (Math.abs(v) > hw) continue;
                    int c;
                    if (u > hh - 2.2) c = 0;
                    else if (Math.abs(v) < 0.6 && u > 1.5) c = 1;
                    else if (v < 0) c = f < 0.35 ? 3 : 2;
                    else c = v > hw - 1 && hw > 1.6 ? 7 : f < 0.35 ? 5 : 4;
                    if (t < 40) c = Math.max(0, c - 2);
                    g.set(gx, gy, Math.min(8, c + shade));
                }
            }
        }
        if (t < 300) {
            for (int gx = 2; gx < 14; gx++) {
                if (h32(gx, variant, 9) < 0.45) continue;
                g.set(gx, CRYSTAL_H - 1, t < 150 ? 2 : 3);
            }
        }
    }

    private static double zig(double a, int sd) {
        double pos = 0, prev = 0;
        for (int i = 0; i < 300; i++) {
            double l = 4 + 3 * h32(i, sd, 11), next = (h32(i, sd, 12) - 0.5) * 3;
            if (a < pos + l) return prev + (next - prev) * (a - pos) / l;
            prev = next;
            pos += l;
        }
        return 0;
    }

    /**
     * The ground crack, lying flat: {@code a} texels out from the blade, {@code row} across,
     * {@code age} ms after it opened there. A one-texel zigzag line (two and white when fresh) with
     * short forks, sparse frost to either side; it dims, breaks into dashes and goes.
     */
    public static float crack(double a, int row, double age, double t, int sd) {
        if (age < 0) return Float.NaN;
        double mid = (CRACK_ROWS - 1) / 2.0, y0 = mid + zig(a, sd), off = row - y0, ao = Math.abs(off);
        double life = 520 + 220 * h32((int) Math.floor(a / 6), sd, 13), k = age / life;
        if (k >= 1) return Float.NaN;
        if (ao < (age < 60 ? 1 : 0.6)) {
            if (k > 0.6 && (((int) (a / 2)) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
            return age < 50 ? 0 : k < 0.25 ? 1 : k < 0.5 ? 2 : k < 0.75 ? 4 : 6;
        }
        double pos = 5;
        for (int i = 0; pos < a + 4 && i < 300; i++) {
            double l = 9 + 4 * h32(i, sd, 14);
            if (Math.abs(a - pos) < 4) {
                double side = h32(i, sd, 15) > 0.5 ? 1 : -1, d = a - pos;
                if (d >= 0 && Math.abs(off - side * (d * 0.8 + 0.8)) < 0.55 && k < 0.7) return k < 0.3 ? 2 : 4;
            }
            pos += l;
        }
        if (ao < 3.6 && k < 0.55) {
            double n = h32((int) Math.floor(a), row, sd);
            if (n > 0.5 + ao * 0.12) return ao < 2 ? 3 : 5;
        }
        return Float.NaN;
    }

    // ---- the mark: a frost jaw on the target ----

    private static final double[][] UP_TEETH = {{-7.5, 5}, {-2.5, 5.5}, {2.5, 5.5}, {7.5, 4.5}};
    private static final double[][] LO_TEETH = {{-5, 4}, {0, 4.5}, {5, 4}};

    private static double jaw(double x, double y, boolean lower) {
        double cy = lower ? -7 + 0.045 * x * x : 7.5 - 0.05 * x * x, th = lower ? 2.6 : 3.2, inner = lower ? y - cy : cy - y;
        if (Math.abs(x) > 11) return Double.NaN;
        if (Math.abs(inner) <= th / 2) {
            double q = inner / th + 0.5;
            return q < 0.3 ? 6 : q < 0.7 ? 4 : 2;
        }
        for (double[] tooth : lower ? LO_TEETH : UP_TEETH) {
            double tx = tooth[0], l = tooth[1];
            double base = lower ? -7 + 0.045 * tx * tx + th / 2 : 7.5 - 0.05 * tx * tx - th / 2, d = lower ? y - base : base - y;
            if (d < 0 || d > l) continue;
            double f = d / l, hw = 1.6 * (1 - f) + 0.4, v = x - tx;
            if (Math.abs(v) > hw) continue;
            return f > 0.7 ? 0 : v < -0.2 ? 2 : v > hw - 1 && hw > 1.2 ? 6 : v > 0.3 ? 4 : 1;
        }
        return Double.NaN;
    }

    /**
     * Frame {@code t} of the frost jaw on a 64-texel board centred at 32: upper and lower jaws bite
     * shut over 90 ms and flash white, a glint runs along the upper jaw every 700 ms, frost motes
     * rise; over the last 350 ms of {@code life} it breaks into columns that fall and darken.
     */
    public static void mark(PixelGrid g, int t, int life, int seed) {
        if (t < 0 || t >= life) return;
        double close = easeOut(clamp(t / 90.0)), gapY = (1 - close) * 5, end = clamp((t - (life - 350)) / 350.0);
        boolean flash = t >= 80 && t < 140;
        double glint = t > 200 ? -14 + ((t - 200) % 700) / 700.0 * 34 : -99;
        for (int gy = -16; gy < 16; gy++) {
            for (int gx = -16; gx < 16; gx++) {
                double x = gx + 0.5, y = gy + 0.5;
                int col = (int) Math.floor((x + 12) / 5);
                double drop = end > 0 ? end * end * (5 + 7 * h32(col, seed, 4)) : 0;
                if (end > 0 && (((x + 12) % 5) < 0.8 || h32(col, seed, 5) < end * 0.7)) continue;
                for (int side = 0; side < 2; side++) {
                    boolean lower = side == 1;
                    double c = jaw(x, y + drop + (lower ? -gapY : gapY), lower);
                    if (Double.isNaN(c)) continue;
                    if (t < 20 && c > 2) continue;
                    double k = c;
                    if (flash) k = Math.min(k, 1);
                    if (!lower && Math.abs(x - glint) < 1.6 && k < 6) k = 0;
                    k = Math.min(8, k + Math.round(end * 3));
                    g.set(32 + gx, 32 - gy - 1, (int) Math.round(k));
                    break;
                }
            }
        }
        if (t > 150 && end < 1) {
            for (int i = 0; i < 3; i++) {
                double ph = ((t + i * 233) % 600) / 600.0;
                double x0 = -9 + 18 * h32(i, (t + i * 233) / 600, seed), y0 = -4 + ph * 16;
                g.set(32 + x0, 32 - y0 - 1, ph < 0.6 ? 1 : 3);
            }
        }
    }
}
