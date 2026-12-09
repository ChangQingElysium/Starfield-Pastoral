package com.stardew.craft.client.weapon.glow;

import org.joml.Vector3f;

/**
 * The pixel layers of the infinity dagger's skills, beside its models: cracks in the air, cracks
 * in the ground, pixel rings and the arithmetic of thrown debris. Exact ports of
 * {@code build/work/weapon-vfx-craft/preview/idagger_layers.js}; boards are 16 pixels a block.
 */
final class InfinityDaggerSkillPixels {
    /** 0–7 the dagger's colours (as its trail and hit), 8–11 grass and soil thrown up from the ground. */
    static final int[] PAL = {0xFFFFFF, 0xFFF0D8, 0xB084EC, 0xC4D8FF, 0xFFC86A, 0x341668, 0x160A2E, 0x0C061C,
            0x5D9A3D, 0x4F8A35, 0x7A5A3A, 0x5C4128};

    private InfinityDaggerSkillPixels() {}

    static float cl(double x) {
        return (float) Math.max(0, Math.min(1, x));
    }

    static float eo(double q) {
        return 1 - (float) Math.pow(1 - cl(q), 3);
    }

    static float ei(double q) {
        return (float) Math.pow(cl(q), 3);
    }

    static float eio(double q) {
        float x = cl(q);
        return x < 0.5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    /** The preview's hash. */
    static float h32(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 2147483647;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        return (float) (Integer.toUnsignedLong(h) / 4294967296.0);
    }

    /** Freshly cracked white-hot, then cream, lilac, and at last deep violet. */
    static int cool(double age) {
        return age < 50 ? 0 : age < 140 ? 1 : age < 320 ? 2 : 5;
    }

    /** A piece thrown from {@code o} at {@code v} (blocks a second) under gravity {@code g} and drag {@code k}, {@code ms} later. */
    static Vector3f fly(Vector3f o, Vector3f v, double ms, float g, float k) {
        double t = ms / 1000, e = (1 - Math.exp(-k * t)) / k;
        return new Vector3f((float) (o.x + v.x * e), (float) (o.y + v.y * e - g * (t - e) / k), (float) (o.z + v.z * e));
    }

    static void line(PixelGrid g, double x0, double y0, double x1, double y1, int i) {
        int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        for (int s = 0; s <= n; s++) g.set(x0 + (x1 - x0) * s / n + 0.5, y0 + (y1 - y0) * s / n + 0.5, i);
    }

    // ---------------------------------------------------------------- cracks in the air behind the target

    /** One crack: its wave (which stab opens it, 3 the tear), where on the lips it starts, its side and its polyline. */
    record AirCrack(int wave, float a, int side, float[][] pts, float born) {}

    static AirCrack[] airCracks(int seed) {
        AirCrack[] out = new AirCrack[30];
        float[] lims = {0.34f, 0.64f, 1, 1};
        for (int i = 0; i < 30; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = k -> h32(ii, k, seed);
            int wave = i < 20 ? (r.applyAsDouble(1) < 0.34 ? 0 : r.applyAsDouble(1) < 0.64 ? 1 : 2) : 3;
            float a = (float) ((r.applyAsDouble(2) * 2 - 1) * lims[wave] * (wave < 3 ? 1 : 0.9));
            int side = r.applyAsDouble(3) < 0.5 ? -1 : 1, segs = 4 + (int) Math.floor(r.applyAsDouble(4) * 3);
            double len = (wave < 3 ? 2.2 : 3.4) + r.applyAsDouble(5) * (wave < 3 ? 1.6 : 2.4);
            // Out from the lips: the upper half slanting up, the lower down; zigzagging, shorter towards the tip.
            float[][] pts = new float[segs + 1][];
            pts[0] = new float[] {0, 0};
            double ang = -a * 1.1 + (r.applyAsDouble(6) - 0.5) * 0.5;
            for (int s = 0; s < segs; s++) {
                double turn = (s % 2 == 1 ? 1 : -1) * (0.35 + 0.5 * r.applyAsDouble(7 + s));
                double l = len * (1 - 0.12 * s) * (0.7 + 0.6 * r.applyAsDouble(13 + s));
                float[] p = pts[s];
                pts[s + 1] = new float[] {(float) (p[0] + Math.cos(ang + turn) * l), (float) (p[1] + Math.sin(ang + turn) * l)};
                ang += turn * 0.25;
            }
            out[i] = new AirCrack(wave, a, side, pts, (float) (r.applyAsDouble(21) * 30));
        }
        return out;
    }

    private static double hw(double y) {
        return 13 * Math.max(0, 1 - Math.pow(Math.abs(y) / 40, 1.7));
    }

    /**
     * The air cracks on a 48 × 88 board (the rift's middle at 24, 44): each wave starts at its time
     * in {@code waves} (NaN not yet), from lips {@code open} apart; {@code heal} draws them back in.
     */
    static void airCracks(PixelGrid g, AirCrack[] set, double t, double[] waves, float open, float heal) {
        g.clear();
        for (AirCrack c : set) {
            double w0 = waves[c.wave];
            if (!(t >= w0 + c.born)) continue;
            double age = t - w0 - c.born;
            float grow = eo(age / 45) * (1 - eio(heal));
            if (grow <= 0.02f) continue;
            double yy = c.a * 40, x0 = 24 + c.side * Math.max(0.5, hw(yy) * open), y0 = 44 - yy;
            int col = cool(age);
            double total = 0;
            for (int s = 1; s < c.pts.length; s++) total += Math.hypot(c.pts[s][0] - c.pts[s - 1][0], c.pts[s][1] - c.pts[s - 1][1]);
            double left = total * grow;
            for (int s = 1; s < c.pts.length && left > 0; s++) {
                float ax = c.pts[s - 1][0], ay = c.pts[s - 1][1], bx = c.pts[s][0], by = c.pts[s][1];
                double l = Math.hypot(bx - ax, by - ay), f = Math.min(1, left / l);
                line(g, x0 + c.side * ax, y0 + ay, x0 + c.side * (ax + (bx - ax) * f), y0 + ay + (by - ay) * f,
                        s == 1 ? col : Math.min(5, col + (col < 2 ? 1 : 0)));
                left -= l;
            }
        }
    }

    // ---------------------------------------------------------------- cracks in the ground

    record GroundCrack(float[][] pts, float born, int forkAt, float forkAng, float forkLen) {}

    static GroundCrack[] groundCracks(int n, int seed, float lmin, float lmax) {
        GroundCrack[] out = new GroundCrack[n];
        for (int i = 0; i < n; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = k -> h32(ii, k, seed);
            double ang = (i + r.applyAsDouble(1) * 0.8) / n * 6.2832, len = lmin + (lmax - lmin) * r.applyAsDouble(2), x = 0, y = 0;
            float[][] pts = new float[4][];
            pts[0] = new float[] {0, 0};
            for (int s = 0; s < 3; s++) {
                ang += (r.applyAsDouble(3 + s) - 0.5) * 0.9;
                x += Math.cos(ang) * len / 3;
                y += Math.sin(ang) * len / 3;
                pts[s + 1] = new float[] {(float) x, (float) y};
            }
            boolean fork = r.applyAsDouble(10) > 0.5;
            out[i] = new GroundCrack(pts, (float) r.applyAsDouble(9), fork ? 1 + (int) Math.floor(r.applyAsDouble(11) * 2) : -1,
                    (float) (ang + (r.applyAsDouble(12) < 0.5 ? -1 : 1) * (0.6 + r.applyAsDouble(13) * 0.5)), (float) (len * 0.35));
        }
        return out;
    }

    /**
     * Cracks running out from ({@code cx}, {@code cy}): each born between {@code t0} and
     * {@code t0 + spread}, grown over {@code grow} ms, around a scorch {@code scorch} pixels across;
     * {@code flash} whitens the whole net, {@code fade} dithers it away.
     */
    static void groundCracks(PixelGrid g, GroundCrack[] set, int cx, int cy, double t, double t0, double spread, double grow,
            float scorch, float fade, float flash, int seed) {
        g.clear();
        for (int i = 0; i < set.length; i++) {
            GroundCrack c = set[i];
            double b = t0 + c.born * spread;
            if (t < b) continue;
            double age = t - b;
            float gr = eo(age / grow);
            int col = flash > 0 ? (flash > 0.5f ? 0 : 1) : age < 120 ? cool(age) : age < 500 ? 2 : h32(i, (int) Math.floor(t / 150), 3) < 0.15f ? 2 : 5;
            float[][] pts = c.pts;
            double total = 0;
            for (int s = 1; s < pts.length; s++) total += Math.hypot(pts[s][0] - pts[s - 1][0], pts[s][1] - pts[s - 1][1]);
            double left = total * gr;
            for (int s = 1; s < pts.length && left > 0; s++) {
                float ax = pts[s - 1][0], ay = pts[s - 1][1], bx = pts[s][0], by = pts[s][1];
                double l = Math.hypot(bx - ax, by - ay), f = Math.min(1, left / l);
                int steps = (int) Math.ceil(l * f * 1.5);
                for (int q = 0; q <= steps; q++) {
                    double u = (double) q / Math.max(1, steps) * f, x = cx + ax + (bx - ax) * u, y = cy + ay + (by - ay) * u;
                    if (fade > 0 && h32((int) Math.floor(x), (int) Math.floor(y), seed) < fade) continue;
                    g.set(x, y, col);
                    if (s == 1 && u < 0.5 && !(fade > 0)) g.set(x + 1, y, 6);
                }
                if (c.forkAt == s && f >= 1 && gr > 0.6f) {
                    double fx = cx + bx, fy = cy + by, e = (gr - 0.6) / 0.4;
                    line(g, fx, fy, fx + Math.cos(c.forkAng) * c.forkLen * e, fy + Math.sin(c.forkAng) * c.forkLen * e, Math.min(5, col + 1));
                }
                left -= l;
            }
        }
        // The scorch: deep space at the middle, a dithered edge.
        if (t < t0) return;
        double r = scorch * eo((t - t0) / 120) * (1 - fade);
        for (double y = -r - 1; y <= r + 1; y++) {
            for (double x = -r - 1; x <= r + 1; x++) {
                double d = Math.hypot(x, y);
                if (d > r) continue;
                if (d > r - 2 && ((int) (x + y) & 1) != 0) continue;
                if (fade > 0 && h32((int) Math.floor(x) + 40, (int) Math.floor(y) + 40, seed + 5) < fade) continue;
                g.set(cx + x, cy + y, d < r * 0.5 ? 7 : 6);
            }
        }
    }

    // ---------------------------------------------------------------- rings

    /** A one-pixel ring spreading to {@code rmax} pixels as {@code q} runs 0–1, breaking into dashes in its second half. */
    static void ring(PixelGrid g, float q, float rmax, boolean gold, int thick) {
        g.clear();
        if (q < 0 || q >= 1) return;
        double r = rmax * eo(q), cx = g.w / 2.0, cy = g.h / 2.0;
        int col = gold ? (q < 0.3f ? 0 : 4) : q < 0.2f ? 0 : q < 0.45f ? 1 : q < 0.75f ? 2 : 5;
        int n = Math.max(8, (int) Math.ceil(r * 6.3));
        for (int i = 0; i < n; i++) {
            if (q > 0.4f && (i / 3) % 2 == 1) continue;
            if (q > 0.75f && i % 2 == 1) continue;
            double a = (double) i / n * 6.2832;
            for (int k = 0; k < thick; k++) g.set(cx + Math.cos(a) * (r - k), cy + Math.sin(a) * (r - k), col);
        }
    }
}
