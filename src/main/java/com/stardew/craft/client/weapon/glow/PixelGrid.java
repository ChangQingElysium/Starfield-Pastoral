package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.Arrays;

/**
 * A palette grid the pixel effects paint into, one byte a texel: -1 is empty, 0 to 9 run from
 * white-hot to maroon, 10 is char, 11 smoke and 12 ash. Mirrors {@code Grid} in
 * {@code build/work/weapon-vfx-craft/preview/fx.html}.
 */
public final class PixelGrid {
    public static final int CHAR = 10, SMOKE = 11, ASH = 12;
    public final int w, h;
    final byte[] a;
    /** First index that is dust (char, smoke): dust never covers colour. */
    private final int dust;

    public PixelGrid(int w, int h) {
        this(w, h, CHAR);
    }

    /** A grid on another palette, whose dust starts at {@code dust}. */
    public PixelGrid(int w, int h, int dust) {
        this.w = w;
        this.h = h;
        this.dust = dust;
        a = new byte[w * h];
        clear();
    }

    public void clear() {
        Arrays.fill(a, (byte) -1);
    }

    /** The index at (x, y), or -1 when empty. */
    public int get(int x, int y) {
        return a[y * w + x];
    }

    /** Writes index {@code i} (or -1 to empty it) at (x, y), whatever was there. */
    public void put(int x, int y, int i) {
        a[y * w + x] = (byte) i;
    }

    /** The hotter colour wins, except that char and smoke never cover colour. */
    public void set(double x, double y, int i) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        if (xi < 0 || yi < 0 || xi >= w || yi >= h || i < 0 || i > 12) return;
        int k = yi * w + xi, o = a[k];
        if (o < 0 || (o >= dust && i < dust) || (i < o && !(i >= dust && o < dust))) a[k] = (byte) i;
    }

    /** Fills only an empty texel. */
    public void under(double x, double y, int i) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        if (xi < 0 || yi < 0 || xi >= w || yi >= h) return;
        int k = yi * w + xi;
        if (a[k] < 0) a[k] = (byte) i;
    }

    /** Copies {@code layer} on top with a one-texel {@code rim} around everything it holds. */
    public void rimmed(PixelGrid layer, int rim) {
        for (int y = 0; y < layer.h; y++) {
            for (int x = 0; x < layer.w; x++) {
                if (layer.a[y * layer.w + x] >= 0) continue;
                if (layer.filled(x - 1, y) || layer.filled(x + 1, y) || layer.filled(x, y - 1) || layer.filled(x, y + 1)) {
                    set(x, y, rim);
                }
            }
        }
        copy(layer);
    }

    /** Copies {@code layer} on top. */
    public void copy(PixelGrid layer) {
        for (int i = 0; i < layer.a.length; i++) {
            if (layer.a[i] >= 0) set(i % layer.w, i / layer.w, layer.a[i]);
        }
    }

    private boolean filled(int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h && a[y * w + x] >= 0;
    }

    public interface Pen {
        void at(double x, double y, double along);
    }

    /** Steps along a segment at half-texel spacing. */
    public static void line(double x0, double y0, double x1, double y1, Pen pen) {
        int n = Math.max(1, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 2));
        for (int s = 0; s <= n; s++) {
            double q = (double) s / n;
            pen.at(x0 + (x1 - x0) * q, y0 + (y1 - y0) * q, q);
        }
    }

    /**
     * A jagged crack from radius {@code r0} to {@code r1} at angle {@code angle}, kinked every
     * three texels.
     */
    public static void crack(double angle, double r0, double r1, int seed, Pen pen) {
        double ux = Math.cos(angle), uy = Math.sin(angle);
        int n = Math.max(1, (int) Math.ceil((r1 - r0) / 3));
        double px = ux * r0, py = uy * r0;
        for (int i = 1; i <= n; i++) {
            double r = r0 + (r1 - r0) * i / n, side = (h32(seed, i) - 0.5) * 2.4 * Math.min(1, i / 2.0);
            double nx = ux * r - uy * side, ny = uy * r + ux * side, a0 = (i - 1.0) / n, ox = px, oy = py;
            int m = Math.max(1, (int) Math.ceil(Math.hypot(nx - ox, ny - oy) * 2));
            for (int s = 0; s <= m; s++) {
                pen.at(ox + (nx - ox) * s / m, oy + (ny - oy) * s / m, a0 + ((double) s / m) / n);
            }
            px = nx;
            py = ny;
        }
    }

    /** A clumpy dissolve: keeps whole lumps rather than a regular dot mesh. */
    public static boolean lump(double x, double y, int seed, double keep) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        return 0.62 * vnoise(xi / 2.6f, yi / 2.6f, seed) + 0.38 * h32(xi, yi, seed) < keep;
    }

    /** A concave four-point star; 0 at the centre, 1 on the edge. */
    public static double astroid(double x, double y, double ux, double uy, double along, double across) {
        double u = Math.abs(x * ux + y * uy) / along, v = Math.abs(-x * uy + y * ux) / across;
        double s = Math.sqrt(u) + Math.sqrt(v);
        return s * s;
    }

    public static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    public static double easeOut(double q) {
        double k = 1 - clamp(q);
        return 1 - k * k * k;
    }

    /**
     * A point thrown in the sprite plane, in blocks a second, under linear drag and gravity;
     * positions come out in texels, y up.
     */
    public record Bit(double vx, double vy, double life, double drag, double gravity, double delay, double extra) {
        public double x(double ms) {
            return vx * e(ms) * 16;
        }

        public double y(double ms) {
            double t = ms / 1000, e = e(ms);
            return (vy * e - gravity * (t - e) / drag) * 16;
        }

        public double velX(double ms) {
            return vx * Math.exp(-drag * ms / 1000);
        }

        public double velY(double ms) {
            double k = Math.exp(-drag * ms / 1000);
            return vy * k - gravity * (1 - k) / drag;
        }

        private double e(double ms) {
            return (1 - Math.exp(-drag * ms / 1000)) / drag;
        }
    }
}
