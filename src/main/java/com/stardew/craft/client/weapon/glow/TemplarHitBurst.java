package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.TemplarPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the templar's blade lands, armour gives: a short steel cross flashes at the hit, white
 * sparks spray the way the blade went and fall in arcs, sapphire chips tumble off to the sides, and
 * a small gold lozenge (the order's mark) rings the hit for a moment. Crits raise the outline of a
 * kite shield behind it, which swells and breaks up. The vow's counter cuts a gold and a sapphire
 * arc across the target at once; a shared judgement wound is a small sapphire link and a few
 * sparks; the final verdict scores two long parallel lines, gold and sapphire, under a collapsing
 * shield. Under the pixels: a steel-white breath, a sapphire glow, and light along the scored lines.
 */
public final class TemplarHitBurst extends KnifeBoard {
    public enum Kind { CUT, STRIKE, SHARE, VERDICT }

    private static final int MAX = 24;
    private static final List<TemplarHitBurst> ACTIVE = new ArrayList<>();
    /** The kite shield's outline, corner to corner (board pixels, y up). */
    private static final double[][] SHIELD = {{-6, 7}, {6, 7}, {6, 1}, {0, -9}, {-6, 1}, {-6, 7}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private TemplarHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new TemplarHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.FLASH.add());
        buffers.endBatch(SoftFx.Sprite.STREAK.add());
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs, float fovScale) {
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
        return kind == Kind.VERDICT ? 900 : 760;
    }

    @Override
    float scale() {
        return kind == Kind.VERDICT ? 1.45f : kind == Kind.STRIKE ? 1.25f : kind == Kind.SHARE ? 0.8f : 1;
    }

    @Override
    int[] palette() {
        return TemplarPixels.PAL;
    }

    private boolean big() {
        return kind == Kind.STRIKE || kind == Kind.VERDICT;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = kind == Kind.VERDICT ? 1.7f : kind == Kind.STRIKE ? 1.35f : kind == Kind.SHARE ? 0.7f : crit ? 1.15f : 1;
        if ((crit || big()) && age < 70)
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.24f * k, 0, 0xF4F8FF,
                    0.7f * (float) Math.exp(-age / 20));
        if (big() && age < 260) {
            // Light along the scored lines
            float px = scale() / 16, L = 11 * px * Math.min(1, age / 40f);
            Vector3f u = new Vector3f(right).mul(-0.7f).add(new Vector3f(up).mul(-0.7f)).normalize(),
                    n = new Vector3f(u).cross(new Vector3f(right).cross(up)).normalize();
            Vector3f view = new Vector3f(right).cross(up);
            var out = buffers.getBuffer(SoftFx.Sprite.STREAK.add());
            float a = 0.5f * (1 - age / 260f);
            for (int side = -1; side <= 1; side += 2) {
                Vector3f o = new Vector3f(n).mul(side * 2.5f * px).add(at);
                SoftFx.streak(out, m, new Vector3f(u).mul(-L).add(o), new Vector3f(u).mul(L).add(o), view, 0.12f * k,
                        side < 0 ? 0xFFD880 : 0x7FA8FF, a);
            }
        }
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(glow, m, at, right, up, 0.3f * k, 0, 0xE4ECFF, 0.4f * (float) Math.exp(-age / 28));
        if (age < 220) SoftFx.billboard(glow, m, at, right, up, 0.42f * k, 0, 0x5A8CF0, 0.22f * (1 - age / 220f));
    }

    private void line(PixelGrid g, double x0, double y0, double x1, double y1, int c) {
        double l = Math.hypot(x1 - x0, y1 - y0);
        int n = Math.max(1, (int) Math.ceil(l * 2));
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            g.set(x(x0 + (x1 - x0) * f), y(y0 + (y1 - y0) * f), c);
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        boolean shield = crit || big();
        // The kite shield behind, swelling and breaking up (the verdict's collapses instead)
        if (shield && t >= 20 && t < 300) {
            double q = (t - 20) / 280.0;
            double sc = kind == Kind.VERDICT ? 1.0 - 0.45 * q : 1 + 0.3 * Math.sqrt(q);
            int col = kind == Kind.VERDICT ? (q < 0.3 ? 7 : 8) : q < 0.2 ? 6 : q < 0.55 ? 7 : 8;
            for (int e = 0; e < SHIELD.length - 1; e++) {
                double[] a = SHIELD[e], b = SHIELD[e + 1];
                double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
                for (double s = 0; s <= len; s += 0.5) {
                    if (q > 0.35 && ((int) (s * 2) + e * 3 + t / 30) % 5 < (q > 0.7 ? 3 : 1)) continue;
                    double f = s / len;
                    g.set(x((a[0] + (b[0] - a[0]) * f) * sc), y((a[1] + (b[1] - a[1]) * f) * sc), col);
                }
            }
        }
        // Sparks: white hot, spraying along the cut and falling in arcs
        int ns = kind == Kind.SHARE ? 4 : kind == Kind.CUT ? (crit ? 10 : 7) : 13;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 40 + q);
            double ms = t - 10 * r.applyAsDouble(0), life = 220 + 160 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double spread = (r.applyAsDouble(2) - 0.5) * 1.6;
            double dx = ux + nx * spread, dy = uy + ny * spread, dl = Math.hypot(dx, dy);
            double sp = (5 + 4 * r.applyAsDouble(3)) * (big() ? 1.3 : 1);
            PixelGrid.Bit b = new PixelGrid.Bit(dx / dl * sp, dy / dl * sp + 1.5, 0, 3.4, 9, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            int c = f < 0.25 ? 0 : f < 0.5 ? (i % 3 == 0 ? 10 : 1) : f < 0.75 ? (i % 3 == 0 ? 11 : 2) : 3;
            g.set(x(px), y(py), c);
            if (f < 0.6) g.set(x(b.x(Math.max(0, ms - 18))), y(b.y(Math.max(0, ms - 18))), Math.min(5, c + 1));
        }
        // Sapphire chips tumbling off to the sides
        int nc = kind == Kind.SHARE ? 1 : kind == Kind.CUT ? 3 : 6;
        for (int i = 0; i < nc; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 70 + q);
            double ms = t - 15 * r.applyAsDouble(0), life = 380 + 160 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            int side = i % 2 == 0 ? 1 : -1;
            double sp = 3 + 2.5 * r.applyAsDouble(2);
            PixelGrid.Bit b = new PixelGrid.Bit(nx * side * sp + ux, ny * side * sp + uy + 2, 0, 2.4, 8, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            boolean flip = ((int) (ms / 70) + i) % 2 == 0;
            int a = f < 0.4 ? 6 : 7, c2 = f < 0.4 ? 7 : 8;
            g.set(x(px), y(py), flip ? a : c2);
            g.set(x(px + 1), y(py), flip ? c2 : a);
            if (f < 0.6) g.set(x(px), y(py - 1), 8);
        }
        // The order's lozenge ringing the hit
        if (kind != Kind.SHARE && t >= 10 && t < 110) {
            int rr = t < 50 ? 4 : 5;
            int c = t < 60 ? 10 : 11;
            for (int s = -rr; s <= rr; s++) {
                int o = rr - Math.abs(s);
                g.set(x(s), y(o), c);
                g.set(x(s), y(-o), c);
            }
        }
        if (kind == Kind.SHARE && t < 140) {
            // A sapphire link
            int c = t < 50 ? 6 : t < 100 ? 7 : 8;
            for (int s = -2; s <= 2; s++) {
                g.set(x(-1), y(s), c);
                g.set(x(1), y(s), c);
            }
            g.set(x(0), y(3), c);
            g.set(x(0), y(-3), c);
        }
        // The vow's counter: a gold arc and a sapphire arc across the target at once
        if (kind == Kind.STRIKE && t < 300) {
            double L = 15, reach = 1 - Math.pow(1 - Math.min(1, t / 40.0), 3);
            for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                double bow = (1 - Math.pow(s / L, 2)) * 3;
                if (t >= 140 && Math.abs(s) > L * (1 - (t - 140) / 160.0)) continue;
                for (int lane = 0; lane < 2; lane++) {
                    double off = bow + (lane == 0 ? 2 : -1.5);
                    int c = lane == 0 ? (t < 50 ? 10 : t < 160 ? 11 : 12) : (t < 50 ? 6 : t < 160 ? 7 : 8);
                    g.set(x(ux * s + nx * off), y(uy * s + ny * off), c);
                }
            }
        }
        // The verdict: two long parallel lines scored down across the target, one after the other
        if (kind == Kind.VERDICT && t < 420) {
            double vx = -0.6, vy = -0.8, wx = 0.8, wy = -0.6, L = 14;
            for (int lane = 0; lane < 2; lane++) {
                double t0 = lane * 45, tt = t - t0;
                if (tt < 0) continue;
                double reach = Math.min(1, tt / 35), off = lane == 0 ? 3 : -3;
                double gone = t < 220 ? 0 : (t - 220) / 200.0;
                for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                    if (gone > 0 && ((int) (s * 2) + lane) % 4 < gone * 4) continue;
                    double f = Math.abs(s) / L;
                    int c = tt < 70 ? (f < 0.7 ? 0 : 1) : lane == 0 ? (tt < 200 ? 10 : 11) : (tt < 200 ? 6 : 7);
                    g.set(x(vx * s + wx * off), y(vy * s + wy * off), c);
                    if (tt < 120 && f < 0.6) g.set(x(vx * s + wx * (off + (lane == 0 ? 1 : -1))), y(vy * s + wy * (off + (lane == 0 ? 1 : -1))),
                            lane == 0 ? 11 : 7);
                }
            }
        }
        // The steel cross at the hit, over everything
        if (t < 120) {
            int a = (int) Math.round((kind == Kind.SHARE ? 2 : big() ? 6 : crit ? 5 : 4) * (t < 60 ? 1 : 1 - (t - 60) / 60.0));
            for (int s = -a; s <= a; s++) {
                int c = Math.abs(s) < 2 ? 0 : t < 60 ? 1 : 2;
                line(g, ux * s, uy * s, ux * s, uy * s, c);
                line(g, nx * s * 0.7, ny * s * 0.7, nx * s * 0.7, ny * s * 0.7, c);
            }
        }
    }
}
