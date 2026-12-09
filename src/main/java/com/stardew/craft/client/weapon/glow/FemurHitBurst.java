package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.easeOut;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.BonePixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the femur lands, "bone quake" in the colours of the bone sprite and with no outline: a long
 * flash spike across the blow (a blunt hit spreads sideways) with a white heart, breaking from the
 * root after 40 ms; a crescent shock arc ahead of the blow, thick in the middle and pointed at both
 * ends, white outside, grey within and a blue-grey line innermost, widening and shortening until
 * 240 ms; hairline sparks fanned along the blow; two or three triangular shards that tumble up and
 * fall. A short soft light underneath is the only smooth part. A crit adds spikes along the blow,
 * four diagonals and an arc behind; the slam's hits are drawn one size up.
 *
 * <p>Mirrors {@code paintFemurHit} and {@code femurHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/femur_paint.js}.
 */
public final class FemurHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<FemurHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private FemurHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit;
        this.big = big;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: a hit of the slam. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit,
            boolean big) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new FemurHitBurst(origin, nowMs, cut, seed, own, crit, big));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs,
            float fovScale) {
        KnifeBoard.renderHand(ACTIVE, pose, buffers, camera, nowMs, fovScale);
    }

    @Override
    Vec3 origin() {
        return origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return 500;
    }

    @Override
    int[] palette() {
        return BonePixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = crit ? 1.3f : 1;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(out, m, at, right, up, 0.55f * k, 0, 0xF4F4FF, (float) Math.exp(-age / 35));
        if (age < 260) SoftFx.billboard(out, m, at, right, up, (float) (1 + 0.6 * easeOut(age / 200.0)) * k, 0,
                0xC9CCE0, 0.5f * (float) Math.exp(-age / 90));
    }

    private record Spark(double vx, double vy, double life, double drag, double delay) {}

    private record Shard(double vx, double vy, double life, double size, double a0, double w, double delay) {}

    private record Bits(List<Spark> sparks, List<Shard> shards) {}

    private Bits bits(double ux, double uy) {
        if (bits != null) return bits;
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 83);
        List<Spark> sparks = new ArrayList<>();
        List<Shard> shards = new ArrayList<>();
        for (int i = 0; i < (crit ? 11 : 7); i++) {
            double side = i < 2 ? (i != 0 ? -1 : 1) * 1.5708 + (r.getAsDouble() - 0.5) * 0.25
                    : (r.getAsDouble() - 0.5) * 2.3;
            double speed = (i < 2 ? 260 : 200) + 120 * r.getAsDouble();
            double vx = (ux * Math.cos(side) - uy * Math.sin(side)) * speed;
            double vy = (uy * Math.cos(side) + ux * Math.sin(side)) * speed;
            sparks.add(new Spark(vx, vy, 90 + 80 * r.getAsDouble(), 10, r.getAsDouble() * 10));
        }
        for (int i = 0; i < (crit ? 5 : 3); i++) {
            double an = (r.getAsDouble() - 0.5) * 1.6, speed = 90 + 60 * r.getAsDouble();
            double vx = (ux * Math.cos(an) - uy * Math.sin(an)) * speed;
            double vy = (uy * Math.cos(an) + ux * Math.sin(an)) * speed;
            double life = 300 + 120 * r.getAsDouble(), size = 1.7 + 1.2 * r.getAsDouble(), a0 = r.getAsDouble() * 6.28;
            double w = (r.getAsDouble() < 0.5 ? -1 : 1) * (10 + 8 * r.getAsDouble());
            shards.add(new Shard(vx, vy + 70, life, size, a0, w, 25 + r.getAsDouble() * 20));
        }
        return bits = new Bits(sparks, shards);
    }

    /** A spike from the centre along (dx, dy), {@code len} long and {@code w} wide at the root, missing before {@code from}. */
    public static void spike(PixelGrid g, double dx, double dy, double len, double w, double from, int shade) {
        if (len <= 0 || w <= 0) return;
        int x0 = (int) Math.floor(Math.min(0, dx * len) - w), x1 = (int) Math.ceil(Math.max(0, dx * len) + w);
        int y0 = (int) Math.floor(Math.min(0, dy * len) - w), y1 = (int) Math.ceil(Math.max(0, dy * len) + w);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                double px = x + 0.5, py = y + 0.5, s = px * dx + py * dy, p = Math.abs(-px * dy + py * dx);
                if (s < from || s > len) continue;
                double f = s / len, hw = Math.max(0.5, w / 2 * Math.pow(1 - f, 0.75));
                if (p > hw) continue;
                g.set(C + x, C - 1 - y, Math.min(8, (f < 0.55 ? 0 : f < 0.82 ? 1 : 3) + shade));
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = crit || big ? 1.3 : 1;
        Bits b = bits(ux, uy);
        // Flash
        if (t < 80) {
            int i = t / 20;
            double grow = new double[] {0.7, 1, 1.08, 1.12}[i], w = new double[] {3.4, 3, 1.8, 1.2}[i];
            double from = new double[] {0, 0, 6, 15}[i] * k;
            int sh = t < 40 ? 0 : 1;
            spike(g, px, py, 21 * k * grow, w, from, sh);
            spike(g, -px, -py, 21 * k * grow, w, from, sh);
            if (crit) {
                spike(g, ux, uy, 15 * k * grow, w * 0.9, from * 0.7, sh);
                spike(g, -ux, -uy, 8 * k * grow, w * 0.7, from * 0.5, sh + 1);
            }
            for (int[] ab : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                double dx = (ux * ab[0] + px * ab[1]) * 0.7071, dy = (uy * ab[0] + py * ab[1]) * 0.7071;
                if (crit && t < 40) spike(g, dx, dy, 11 * grow, 1.6, 0, 1);
                if (crit && t >= 20 && t < 60) spike(g, dx, dy, 13 * grow, 1.4, 5, 2);
            }
            double r = new double[] {4.5, 3.5, 0, 0}[i] * k;
            for (int y = -12; y < 12; y++) {
                for (int x = -12; x < 12; x++) {
                    double xx = x + 0.5, yy = y + 0.5, u = Math.abs(xx * ux + yy * uy), v = Math.abs(xx * px + yy * py);
                    double m = u / 1.1 + v;
                    if (m < r) g.set(C + x, C - 1 - y, m < r * 0.55 ? 0 : 1);
                }
            }
        }
        // Shock arcs
        double[][] arcs = crit ? new double[][] {{1, 1.75, 0}, {-1, 1.4, 0}} : new double[][] {{1, 1.4, 0}};
        for (double[] arc : arcs) {
            double dir = arc[0], tt = t - 20 - arc[2];
            if (tt < 0 || tt >= 220) continue;
            double q = tt / 220, R = (6 + 15 * easeOut(q)) * k * (dir < 0 ? 0.8 : 1), span = arc[1] * (1 - 0.55 * q);
            double T = (dir < 0 ? 2.6 : 3.6) * (1 - 0.65 * q) * k;
            int cs = (int) Math.min(4, Math.floor(q * 4.5));
            for (int y = -C; y < C; y++) {
                for (int x = -C; x < C; x++) {
                    double xx = x + 0.5, yy = y + 0.5, u = (xx * ux + yy * uy) * dir, v = (xx * px + yy * py) / 1.15;
                    double rho = Math.hypot(u, v), phi = Math.atan2(v, u);
                    if (Math.abs(phi) > span) continue;
                    double th = T * (1 - Math.pow(phi / span, 2));
                    if (th < 0.6) continue;
                    double dd = R - rho;
                    if (dd < 0 || dd > th) continue;
                    g.set(C + x, C - 1 - y, Math.min(8, (dd < 1 ? 0 : dd < th - 1 || th < 2.2 ? 2 : 6) + cs));
                }
            }
        }
        // Sparks
        for (Spark s : b.sparks) {
            double ms = t - s.delay;
            if (ms <= 0 || ms > s.life) continue;
            double f = ms / s.life, e = (1 - Math.exp(-s.drag * ms / 1000)) / s.drag, kv = Math.exp(-s.drag * ms / 1000);
            double hx = s.vx * e, hy = s.vy * e, sp = Math.hypot(s.vx, s.vy), len = Math.max(1, sp * kv * 0.04 * (1 - f * 0.4));
            double dx = s.vx / sp, dy = s.vy / sp, r0 = 4 * k;
            double fx = f;
            PixelGrid.line(C + hx + dx * r0, C - 1 - (hy + dy * r0), C + hx + dx * r0 - dx * len, C - 1 - (hy + dy * r0 - dy * len),
                    (x, y, qq) -> g.set(x, y, (int) Math.min(8, Math.round(qq * 3 + fx * 3))));
        }
        // Shards
        for (Shard d : b.shards) {
            double ms = t - d.delay;
            if (ms <= 0 || ms > d.life) continue;
            double f = ms / d.life, s = ms / 1000, e = (1 - Math.exp(-2 * s)) / 2, dl = Math.hypot(d.vx, d.vy);
            double cx = d.vx * e + d.vx / dl * 5 * k, cy = d.vy * e + d.vy / dl * 5 * k - 300 * s * s;
            double a = d.a0 + d.w * s, sz = d.size * (f < 0.65 ? 1 : 1 - (f - 0.65) / 0.35 * 0.7);
            double[][] v = new double[3][];
            double[] off = {0, 2.1, 4.2};
            for (int i = 0; i < 3; i++) {
                double m = i != 0 ? 1 : 1.5;
                v[i] = new double[] {Math.cos(a + off[i]) * sz * m, Math.sin(a + off[i]) * sz * m};
            }
            boolean any = false;
            int bx = (int) Math.floor(cx), by = (int) Math.floor(cy);
            for (int y = -6; y <= 6; y++) {
                for (int x = -6; x <= 6; x++) {
                    if (!inside(v, x + 0.5, y + 0.5)) continue;
                    any = true;
                    boolean lit = (x + 0.5) * -0.6 + (y + 0.5) * 0.8 > 0;
                    g.set(C + bx + x, C - 1 - by - y, lit ? (f < 0.5 ? 0 : 2) : (f < 0.5 ? 4 : 5));
                }
            }
            if (!any) g.set(C + bx, C - 1 - by, 3);
        }
    }

    private static boolean inside(double[][] v, double x, double y) {
        double sg = 0;
        for (int i = 0; i < 3; i++) {
            double[] p = v[i], q = v[(i + 1) % 3];
            double c = (q[0] - p[0]) * (y - p[1]) - (q[1] - p[1]) * (x - p[0]);
            if (c == 0) continue;
            if (sg == 0) sg = Math.signum(c);
            else if (Math.signum(c) != sg) return false;
        }
        return true;
    }
}
