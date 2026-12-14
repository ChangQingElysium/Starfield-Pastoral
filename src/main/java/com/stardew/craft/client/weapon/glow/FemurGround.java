package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelGrid.easeOut;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.BonePixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What the femur's slam leaves on the ground, a 96 by 96 pixel board lying flat around the feet,
 * 16 texels a block:
 * <ol>
 *   <li>the swept fan: a band eight texels deep along the 3-block, 120 degree edge (three at its
 *   ends), one texel of white outside and streaks of the bone's whites and greys within, swept right
 *   to left with the bone in 64 ms; two sparse speed lines inside that are gone within 80 ms; each
 *   column clears from the inside out in 120 to 220 ms and the white edge ends dashed;</li>
 *   <li>a ring of one-texel light grey dashes that spreads from the feet to 3 blocks in 300 ms once
 *   the sweep is done;</li>
 *   <li>five cracks along the arc, in the ground's own dark, that grow in 50 ms, stay half a second
 *   and crumble;</li>
 * </ol>
 * and loose squares of the ground thrown up along the arc that dither away within half a second.
 * Nothing is drawn outside the slam's reach. While a slam charges, a few squares rise at the feet
 * on each step of the charge.
 *
 * <p>Mirrors {@code paintSlamGround}, {@code slamDust} and {@code chargeDust} in
 * {@code build/work/weapon-vfx-craft/preview/femur_paint.js}.
 */
public final class FemurGround {
    static final int SIZE = 96, C = 48, R = 46, SWEEP = 64;
    private static final double ARC = Math.PI * 2 / 3, HALF = Math.PI / 3;
    private static final int MAX = 6;
    private static final List<FemurGround> ACTIVE = new ArrayList<>();
    private static final PixelGrid GRID = new PixelGrid(SIZE, SIZE, 9);
    private static final List<Crack> CRACKS = cracks(3);
    private static final List<Dust> DUST = dust(3);

    private final Vec3 center;
    private final Vector3f forward, right;
    private final double start;
    private final int[] palette, shades;
    @Nullable private PixelCanvas canvas;

    private FemurGround(Vec3 center, Vector3f forward, double start, int ground) {
        this.center = center;
        this.forward = forward;
        this.right = new Vector3f(forward).cross(0, 1, 0).normalize();
        this.start = start;
        this.shades = shades(ground);
        this.palette = new int[BonePixels.PAL.length + 2];
        System.arraycopy(BonePixels.PAL, 0, palette, 0, BonePixels.PAL.length);
        palette[9] = scale(ground, 0.46);
        palette[10] = scale(ground, 0.73);
    }

    /**
     * {@code center}: on top of the ground under the feet; {@code forward}: unit horizontal facing;
     * {@code start}: when the sweep began, in ms; {@code ground}: the ground's map colour.
     */
    public static void spawn(Vec3 center, Vector3f forward, double start, int ground) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new FemurGround(center, forward, start, ground));
    }

    public static void clear() {
        ACTIVE.forEach(FemurGround::close);
        ACTIVE.clear();
    }

    /** Light, mid and dark of a ground colour, for the dust. */
    public static int[] shades(int ground) {
        if ((ground & 0xFFFFFF) == 0) ground = 0xA8916F;
        return new int[] {ground, scale(ground, 0.83), scale(ground, 0.64)};
    }

    private static int scale(int rgb, double k) {
        int r = (int) Math.round((rgb >> 16 & 255) * k), g = (int) Math.round((rgb >> 8 & 255) * k);
        int b = (int) Math.round((rgb & 255) * k);
        return r << 16 | g << 8 | b;
    }

    private void close() {
        if (canvas != null) canvas.release();
        canvas = null;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs) {
        ACTIVE.removeIf(g -> {
            boolean done = nowMs - g.start > 900;
            if (done) g.close();
            return done;
        });
        if (ACTIVE.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f cr = new Vector3f(camera.getLeftVector()).negate(), cu = new Vector3f(camera.getUpVector());
        for (FemurGround g : ACTIVE) g.draw(buffers, m, eye, cr, cu, nowMs);
        for (FemurGround g : ACTIVE) {
            if (g.canvas != null) buffers.endBatch(g.canvas.type());
        }
        buffers.endBatch(PixelCanvas.squares());
    }

    private void draw(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f camRight, Vector3f camUp, double nowMs) {
        double g = nowMs - start;
        if (g < 0) return;
        if (canvas == null) canvas = PixelCanvas.obtain(SIZE, SIZE);
        int frame = (int) Math.floor(g / 20) * 20;
        if (frame != canvas.frame) {
            canvas.frame = frame;
            GRID.clear();
            paint(GRID, frame, 3);
            canvas.upload(GRID, palette);
        }
        Vector3f c = new Vector3f((float) (center.x - eye.x), (float) (center.y + 0.02 - eye.y), (float) (center.z - eye.z));
        float half = SIZE / PixelCanvas.TEXELS_PER_BLOCK / 2;
        canvas.quad(buffers, m, c, new Vector3f(right).mul(half), new Vector3f(forward).mul(-half), 1);
        for (Dust d : DUST) {
            double ms = g - d.t0;
            if (ms < 0 || ms > d.life) continue;
            double s = ms / 1000, f = ms / d.life;
            if (f > 0.5 && (Math.floor(ms / 40) * 7 + d.k * 13) % 3 < (f - 0.5) * 6) continue;
            double y = Math.max(0, d.vy * s - 6 * s * s) + d.size / 2;
            double size = d.size * (f < 0.7 ? 1 : 1 - (f - 0.7) / 0.3 * 0.5);
            Vector3f p = new Vector3f(c).add(new Vector3f(right).mul((float) (d.x + d.vx * s)))
                    .add(new Vector3f(forward).mul((float) (d.z + d.vz * s))).add(0, (float) y - 0.02f, 0);
            PixelCanvas.square(buffers, m, p, camRight, camUp, (float) size, shades[d.shade]);
        }
    }

    /**
     * Squares rising at the feet while a slam charges, {@code t} ms into the charge of
     * {@code charge}; {@code feet} on the ground, relative to the camera.
     */
    public static void chargeDust(MultiBufferSource.BufferSource buffers, Matrix4f m, Vector3f feet, Vector3f forward,
            Vector3f camRight, Vector3f camUp, double t, double charge, int[] shades) {
        Vector3f right = new Vector3f(forward).cross(0, 1, 0).normalize();
        boolean any = false;
        double[] starts = {charge / 3, charge * 2 / 3, charge};
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < 3; i++) {
                double ms = t - starts[k] - i * 25;
                if (ms < 0 || ms > 420) continue;
                int base = k * 9 + i * 3;
                double a = (h32(4, base, 71) - 0.5) * 1.6, rr = 1.1 + 0.5 * h32(4, base + 1, 71), s = ms / 1000;
                double y = Math.max(0, 1.6 * s - 4 * s * s);
                if (ms > 280 && (((int) (ms / 40)) + i) % 2 != 0) continue;
                Vector3f p = new Vector3f(feet).add(new Vector3f(right).mul((float) (-Math.sin(a) * rr)))
                        .add(new Vector3f(forward).mul((float) (Math.cos(a) * rr))).add(0, (float) (y + 0.04), 0);
                PixelCanvas.square(buffers, m, p, camRight, camUp, (1 + (i % 2) * 0.5f) / 16, shades[(k + i) % 3]);
                any = true;
            }
        }
        if (any) buffers.endBatch(PixelCanvas.squares());
    }

    private static double passAt(double th) {
        return (th + HALF) / ARC * SWEEP;
    }

    /** Frame {@code t} (ms since the sweep began). */
    static void paint(PixelGrid g, int t, int seed) {
        // The swept fan
        for (int j = 0; j < SIZE; j++) {
            for (int i = 0; i < SIZE; i++) {
                double x = i + 0.5 - C, y = C - (j + 0.5), r = Math.hypot(x, y), th = Math.atan2(-x, y);
                if (Math.abs(th) > HALF || r > R + 0.5) continue;
                double pass = passAt(th);
                if (t < pass) continue;
                double tau = t - pass, e = Math.abs(th) / HALF, arcp = th * R;
                double w = 8 - 5 * Math.pow(e, 3), dpx = R - r;
                double life = (120 + 100 * vnoise((float) (arcp / 10), 1, seed)) * (1 - 0.3 * e);
                double k = clamp((tau - 20) / life);
                if (dpx >= 0 && dpx < w + 1.5 * vnoise((float) (arcp / 3), 2, seed)) {
                    if (k >= 1) continue;
                    if (dpx > 0.5 && dpx / w < k * 1.3) continue;
                    if (dpx < 1) {
                        if (k > 0.55 && Math.floorMod((long) Math.floor(arcp / 2), 3) == 0) continue;
                        g.set(i, j, k < 0.5 ? 0 : 1);
                        continue;
                    }
                    double st = vnoise((float) (arcp / 6), (float) (dpx / 0.7), seed + 2);
                    g.set(i, j, (int) Math.min(6, (dpx < 3 ? 1 : 3) + (st > 0.66 ? -1 : st < 0.3 ? 1 : 0) + Math.floor(k * 3)));
                    continue;
                }
                for (int rr : new int[] {30, 22}) {
                    if (Math.abs(r - rr) < 0.5 && tau < 80 - (R - rr)
                            && vnoise((float) (arcp * rr / R / 5), rr, seed + 4) > 0.55) g.set(i, j, tau < 40 ? 2 : 4);
                }
            }
        }
        // The ring
        if (t >= SWEEP && t < SWEEP + 300) {
            double q = (t - SWEEP) / 300.0, rad = 10 + (R - 10) * easeOut(q);
            float jitter = h32(seed, 9);
            for (int j = 0; j < SIZE; j++) {
                for (int i = 0; i < SIZE; i++) {
                    double x = i + 0.5 - C, y = C - (j + 0.5), d = rad - Math.hypot(x, y);
                    if (d < 0 || d >= 1) continue;
                    double an = Math.atan2(x, y);
                    if (q > 0.5 && ((an * rad / 3 + jitter) % 1 + 1) % 1 < (q - 0.5) * 1.4) continue;
                    if (((an * rad / 2.5) % 2 + 2) % 2 < 0.7) continue;
                    g.set(i, j, (int) Math.min(6, 2 + Math.floor(q * 4)));
                }
            }
        }
        // The cracks
        for (Crack c : CRACKS) {
            double t0 = passAt(c.th) + 10;
            if (t < t0) continue;
            double grow = Math.min(1, (t - t0) / 50), crumble = t < 500 ? 0 : (t - 500) / 300.0;
            if (crumble >= 1) continue;
            for (int[] p : c.pts) {
                double f = p[2] / (double) c.n;
                if (f > grow) break;
                int i = C + p[0], j = C - p[1];
                if (crumble > 0 && h32(i, j, seed + 5) < crumble) continue;
                g.set(i, j, 9);
                if (h32(i, j, seed + 6) < 0.6) g.set(i + c.side, j, 10);
            }
        }
    }

    private record Crack(double th, List<int[]> pts, double n, int side) {}

    private static List<Crack> cracks(int seed) {
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 97);
        List<Crack> out = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            double th = (-48 + 24 * i + (r.getAsDouble() - 0.5) * 10) * Math.PI / 180;
            double rr = 20 + 8 * r.getAsDouble(), a = th, len = 10 + 8 * r.getAsDouble();
            List<int[]> pts = new ArrayList<>();
            for (int s = 0; s < len; s++) {
                a += (r.getAsDouble() - 0.5) * 0.18;
                rr += 1;
                pts.add(new int[] {(int) Math.round(-Math.sin(a) * rr), (int) Math.round(Math.cos(a) * rr), s});
            }
            out.add(new Crack(th, pts, len, r.getAsDouble() < 0.5 ? 1 : -1));
        }
        return out;
    }

    private record Dust(double x, double z, double vx, double vz, double vy, double t0, double life, double size,
            int shade, double k) {}

    private static List<Dust> dust(int seed) {
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 61);
        List<Dust> out = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            double th = (r.getAsDouble() * 2 - 1) * HALF, rr = 1.2 + 1.8 * r.getAsDouble();
            int shade = (int) Math.floor(r.getAsDouble() * 3);
            double x = -Math.sin(th) * rr, z = Math.cos(th) * rr;
            double vx = -Math.sin(th) * (0.6 + 0.8 * r.getAsDouble()), vz = Math.cos(th) * (0.6 + 0.8 * r.getAsDouble());
            double vy = 2 + 1.6 * r.getAsDouble(), t0 = passAt(th) + r.getAsDouble() * 20, life = 380 + 180 * r.getAsDouble();
            double size = (2 + Math.floor(r.getAsDouble() * 2)) / 16;
            out.add(new Dust(x, z, vx, vz, vy, t0, life, size, shade, r.getAsDouble()));
        }
        return out;
    }
}
