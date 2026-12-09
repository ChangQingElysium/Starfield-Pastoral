package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.InfinityPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the infinity blade lands, the mark of infinity: everything draws in, then an ∞ is drawn on
 * the target. A thin flash along the cut with a four-point star; a blinking cross-star sets out from
 * the centre and draws a lying ∞ (top half in front and bright, bottom half behind and dim) with a
 * fading wake, lights whole for a beat, breaks into dashes and shrinks into the core; a ring of dust
 * spirals in; a void cross with a blinking rim sits at the crossing; at the end the core bursts into
 * a star along the cut and a dotted ring. Crits send two stars opposite ways (one gold) and spark a
 * gold cross at each end of the ∞; skill hits are a size larger.
 *
 * <p>Mirrors {@code paintInfinityHit} and {@code infinityHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/infinity_paint.js}.
 */
public final class InfinityHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final int LOOP = 240, DRAW_END = 20 + LOOP, LIT_END = DRAW_END + 30, POP = LIT_END + 50;
    private static final List<InfinityHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;

    private InfinityHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) ACTIVE.remove(0).close();
        ACTIVE.add(new InfinityHitBurst(origin, nowMs, cut, seed, own, crit, big));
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
        return POP + 120;
    }

    @Override
    int[] palette() {
        return InfinityPixels.PAL;
    }

    private static double easeO(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    /** The lemniscate at {@code th}, half-width {@code a}. */
    private static double[] lem(double th, double a) {
        double s = Math.sin(th), c = Math.cos(th), den = 1 + s * s;
        return new double[] {a * c / den, a * s * c / den};
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = big ? 1.3f : crit ? 1.12f : 1;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 80) SoftFx.billboard(out, m, at, right, up, 0.42f * k, 0, 0xFFF4FA, (float) Math.exp(-age / 26));
        if (age < 260) SoftFx.billboard(out, m, at, right, up, 0.85f * k, 0, 0xB050E8, 0.3f * (float) Math.exp(-age / 110));
        if (age >= 40 && age < POP) SoftFx.billboard(out, m, at, right, up, 0.16f * k, 0, 0xF07ADC,
                0.3f + 0.3f * (float) clamp((age - LIT_END) / (double) (POP - LIT_END)));
        if (age >= 20 && age < DRAW_END) {
            double run = (age - 20) / LOOP, a = (9 + 2 * easeO(age / 200)) * k;
            for (int hh = 0; hh < (crit ? 2 : 1); hh++) {
                double[] p = lem(Math.PI / 2 + (hh != 0 ? -1 : 1) * run * 6.2832, a);
                Vector3f c = new Vector3f(at).add(new Vector3f(right).mul((float) p[0] / 16))
                        .add(new Vector3f(up).mul((float) (p[1] * 1.25 / 16)));
                SoftFx.billboard(out, m, c, right, up, 0.13f * k, 0, hh != 0 ? 0xFFD27A : 0xFFB0EC, 0.55f);
            }
        }
        if (age >= DRAW_END && age < LIT_END) SoftFx.billboard(out, m, at, right, up, 0.75f * k, 0, 0xF07ADC, 0.22f);
        if (age >= POP && age < POP + 110) SoftFx.billboard(out, m, at, right, up, 0.6f * k, 0, 0xFFE6F6,
                0.75f * (float) Math.exp(-(age - POP) / 40));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = big ? 1.3 : crit ? 1.12 : 1;
        // set(a, b): a along the cut, b across it.
        java.util.function.BiConsumer<double[], Integer> set = (ab, c) -> {
            double x = ux * ab[0] + px * ab[1], y = uy * ab[0] + py * ab[1];
            g.set(C + x, C - y - 1, c);
        };
        // ① The flash along the cut, and a four-point star.
        if (t < 90) {
            double len = (10 + 12 * easeO(t / 40.0)) * k;
            for (int s = -(int) Math.ceil(len); s <= Math.ceil(len); s++) {
                double f = Math.abs(s) / len;
                if (f > 1) continue;
                if (t > 50 && (Math.floor(Math.abs(s) / 2.0) + t / 20.0) % 2 == 0) continue;
                set.accept(new double[] {s, 0}, f < 0.3 ? (t < 40 ? 0 : 1) : f < 0.7 ? 1 : 2);
            }
            if (t < 70) {
                double q = t / 70.0, la = (7 - 4 * q) * k, lb = (3 - 2 * q) * k;
                for (int s = -(int) Math.ceil(la); s <= Math.ceil(la); s++) {
                    double f = Math.abs(s) / la;
                    if (f <= 1) set.accept(new double[] {s, 0}, f < 0.35 ? 0 : 1);
                }
                for (int s = -(int) Math.ceil(lb); s <= Math.ceil(lb); s++) {
                    double f = Math.abs(s) / lb;
                    if (f <= 1) set.accept(new double[] {0, s}, f < 0.5 ? 0 : 1);
                }
            }
        }
        // ② The ∞ drawn by a travelling star: draw, light whole, shrink into the core.
        double a0 = (9 + 2 * easeO(t / 200.0)) * k;
        int heads = crit ? 2 : 1;
        double shrink = t > LIT_END ? Math.pow(clamp((t - LIT_END) / (double) (POP - LIT_END)), 2) : 0, A = a0 * (1 - shrink);
        int steps = (int) Math.ceil(Math.max(A, 2) * 16);
        if (t >= 20 && t < DRAW_END) {
            double run = (t - 20) / (double) LOOP;
            for (int hh = 0; hh < heads; hh++) {
                int dir = hh != 0 ? -1 : 1;
                double thH = Math.PI / 2 + dir * run * 6.2832, span = Math.min(run, 200.0 / LOOP) * 6.2832;
                int n = (int) Math.ceil(span / 6.2832 * steps);
                List<double[]> pts = new ArrayList<>();
                for (int i = n; i >= 0; i--) {
                    double back = (double) i / Math.max(1, n) * span, th = thH - dir * back, ag = back / 6.2832 * LOOP;
                    double[] p = lem(th, A);
                    boolean front = p[1] >= 0;
                    int j = ag < 14 ? 0 : ag < 45 ? 1 : ag < 90 ? 2 : ag < 140 ? 3 : 4;
                    int c = j == 4 && i % 2 != 0 ? -1 : (front ? new int[] {0, 1, 2, 3, 5} : new int[] {2, 3, 5, 6, 7})[j];
                    pts.add(new double[] {p[0], p[1] * 1.25, c});
                }
                plot(g, pts);
                double[] p = lem(thH, A);
                boolean fr = p[1] >= 0, gold = crit && hh == 1;
                int x0 = (int) Math.round(p[0]), y0 = (int) Math.round(p[1] * 1.25), arm = (t / 20) % 2 != 0 ? 2 : 1;
                g.set(C + x0, C - y0 - 1, gold ? 4 : 0);
                for (int d = 1; d <= arm; d++) {
                    int c = gold ? 4 : d == 1 ? (fr ? 1 : 3) : (fr ? 2 : 5);
                    g.set(C + x0 + d, C - y0 - 1, c);
                    g.set(C + x0 - d, C - y0 - 1, c);
                    g.set(C + x0, C - y0 - 1 - d, c);
                    g.set(C + x0, C - y0 - 1 + d, c);
                }
            }
        } else if (t >= DRAW_END && t < POP) {
            boolean lit = t < LIT_END;
            List<double[]> pts = new ArrayList<>();
            for (int i = 0; i <= steps; i++) {
                double[] p = lem(Math.PI / 2 + (double) i / steps * 6.2832, A);
                boolean front = p[1] >= 0;
                int c;
                if (lit) {
                    boolean sp = (i + (t / 20) * 5) % 11 == 0;
                    c = sp ? 0 : front ? 1 : 3;
                } else {
                    int seg = i / 3 + t / 20;
                    c = seg % 3 == 2 ? -1 : front ? (shrink < 0.5 ? 2 : 1) : (shrink < 0.5 ? 5 : 3);
                }
                pts.add(new double[] {p[0], p[1] * 1.25, c});
            }
            plot(g, pts);
        }
        // ⑤ Crit: a gold cross at each end of the ∞.
        if (crit && t >= 120 && t < LIT_END) {
            for (int sg : new int[] {-1, 1}) {
                double q = (t - 120) / (double) (LIT_END - 120);
                int x = (int) Math.round(sg * (A + 2)), r = q > 0.8 ? 1 : ((t / 40) + (sg > 0 ? 1 : 0)) % 2 != 0 ? 2 : 1;
                g.set(C + x, C - 0 - 1, q < 0.7 ? 0 : 4);
                for (int d = 1; d <= r; d++) {
                    int c = d == 1 ? 4 : 9;
                    g.set(C + x + d, C - 1, c);
                    g.set(C + x - d, C - 1, c);
                    g.set(C + x, C - d - 1, c);
                    g.set(C + x, C + d - 1, c);
                }
            }
        }
        // ③ Dust spiralling in.
        int nd = crit ? 16 : 12;
        for (int i = 0; i < nd; i++) {
            double delay = 120 * h32(seed, i, 1), life = 170 + 80 * h32(seed, i, 2), ms = t - delay;
            if (ms <= 0 || ms >= life) continue;
            double f = ms / life, an0 = (i + h32(seed, i, 3) * 0.7) / nd * 6.2832, r0 = (15 + 6 * h32(seed, i, 4)) * k;
            double sgn = h32(seed, i, 5) < 0.5 ? 1 : -1, rad = r0 * (1 - f) * (1 - f), an = an0 + sgn * 1.1 * f;
            int c = f < 0.4 ? 6 : f < 0.65 ? 5 : f < 0.85 ? 3 : 1;
            g.set(C + Math.cos(an) * rad, C - Math.sin(an) * rad - 1, c);
            if (f > 0.2) {
                double fb = f - 0.07, rb = r0 * (1 - fb) * (1 - fb), ab = an0 + sgn * 1.1 * fb;
                g.set(C + Math.cos(ab) * rb, C - Math.sin(ab) * rb - 1, Math.min(7, c + 2));
            }
        }
        // ④ The core: a void cross with a blinking rim.
        if (t >= 40 && t < POP) {
            boolean sp = (t / 40) % 2 == 0;
            for (int[] ab : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) set.accept(new double[] {ab[0], ab[1]}, 8);
            for (int[] ab : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                boolean axis = ab[0] == 0 || ab[1] == 0;
                set.accept(new double[] {ab[0], ab[1]}, (sp ^ axis) ? 0 : (crit ? 4 : 1));
            }
            if (t >= LIT_END) {
                for (int[] ab : new int[][] {{2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {-1, 2}, {1, -2}, {-1, -2}})
                    set.accept(new double[] {ab[0], ab[1]}, 1);
            }
        }
        if (t >= POP && t < POP + 110) {
            int tp = t - POP;
            if (tp < 40) {
                double la = (7 + 3 * (tp / 40.0)) * k, lb = 3 * k;
                for (int s = -(int) Math.ceil(la); s <= Math.ceil(la); s++) {
                    double f = Math.abs(s) / la;
                    if (f <= 1) set.accept(new double[] {s, 0}, f < 0.25 ? 0 : f < 0.6 ? 1 : 2);
                }
                for (int s = -(int) Math.ceil(lb); s <= Math.ceil(lb); s++) {
                    double f = Math.abs(s) / lb;
                    if (f <= 1) set.accept(new double[] {0, s}, f < 0.4 ? 0 : 1);
                }
                for (int d : new int[] {1, 2}) {
                    for (int[] sab : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}})
                        set.accept(new double[] {sab[0] * d, sab[1] * d}, d == 1 ? 1 : 3);
                }
            } else {
                double q = (tp - 40) / 70.0, r = (4 + 7 * easeO(q)) * k;
                int n = (int) Math.max(12, Math.round(r * 3));
                for (int i = 0; i < n; i += 2) {
                    double th = (double) i / n * 6.2832;
                    g.set(C + Math.cos(th) * r, C - Math.sin(th) * r - 1, q < 0.35 ? 2 : q < 0.7 ? 3 : 6);
                }
                if (q < 0.4) set.accept(new double[] {0, 0}, 1);
            }
        }
    }

    /** A clean one-pixel line through {@code pts} (x, y, colour; colour below 0 is a gap). */
    private static void plot(PixelGrid g, List<double[]> pts) {
        List<int[]> q = new ArrayList<>();
        for (double[] p : pts) {
            int xi = (int) Math.round(p[0]), yi = (int) Math.round(p[1]), c = (int) p[2];
            int[] last = q.isEmpty() ? null : q.get(q.size() - 1);
            if (last != null && last[0] == xi && last[1] == yi) {
                if (c >= 0 && (last[2] < 0 || c < last[2])) last[2] = c;
                continue;
            }
            q.add(new int[] {xi, yi, c});
        }
        boolean[] keep = new boolean[q.size()];
        java.util.Arrays.fill(keep, true);
        for (int i = 1; i < q.size() - 1; i++) {
            int[] u = q.get(i - 1), v = q.get(i + 1);
            if (keep[i - 1] && Math.abs(u[0] - v[0]) == 1 && Math.abs(u[1] - v[1]) == 1) keep[i] = false;
        }
        for (int i = 0; i < q.size(); i++) {
            int[] p = q.get(i);
            if (keep[i] && p[2] >= 0) g.set(C + p[0], C - p[1] - 1, p[2]);
        }
    }
}
