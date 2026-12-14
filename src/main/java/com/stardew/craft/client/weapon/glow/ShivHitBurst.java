package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.ShivPixels;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the dragontooth shiv lands, a venom-fang bite in its bone white and dragon purple with no
 * outline: a narrow diamond flash along the stab that hollows from 30 ms; two short side-by-side
 * bone cracks splitting along it, as if two teeth went in together, breaking from the tips; a ring
 * of purple flame licks that shoot out, curl a little and bend upward, then drift off and darken;
 * purple sparks thrown back against the stab and a few bone chips that fall. A short soft light is
 * the only smooth part. The stab skill's hit and a crit are a size larger.
 *
 * <p>Mirrors {@code paintShivHit} and {@code shivHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/shiv_paint.js}.
 */
public final class ShivHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<ShivHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private ShivHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: the stab skill's hit. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new ShivHitBurst(origin, nowMs, cut, seed, own, crit, big));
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
        return 700;
    }

    /** A size up from the other boards, so the bite reads on a busy target. */
    @Override
    float scale() {
        return 1.3f;
    }

    @Override
    int[] palette() {
        return ShivPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = (crit ? 1.25f : 1) * 1.3f;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 70) SoftFx.billboard(out, m, at, right, up, 0.38f * k, 0, 0xFFF0F6, (float) Math.exp(-age / 24));
        if (age < 280) SoftFx.billboard(out, m, at, right, up, (float) (0.7 + 0.45 * easeOut(age / 220.0)) * k, 0,
                0xB070F0, 0.45f * (float) Math.exp(-age / 100));
    }

    /** The preview's ease, which is not clamped. */
    private static double easeOut(double q) {
        return 1 - Math.pow(1 - q, 3);
    }

    private record Lick(double a, double len, double curl, double delay) {}

    private record Bits(List<Lick> licks, List<PixelGrid.Bit> chips, List<PixelGrid.Bit> sparks, List<List<double[]>> cracks) {}

    private Bits bits(double ux, double uy) {
        if (bits != null) return bits;
        int[] n = {0};
        DoubleSupplier r = () -> h32(seed, n[0]++, 91);
        List<Lick> licks = new ArrayList<>();
        int nl = crit ? 8 : 6;
        for (int i = 0; i < nl; i++) {
            double a = (double) i / nl * 6.2832 + (r.getAsDouble() - 0.5) * 0.5, len = 5 + 8 * r.getAsDouble();
            double curl = (r.getAsDouble() - 0.5) * 0.5, delay = r.getAsDouble() * 30;
            licks.add(new Lick(a, len, curl, delay));
        }
        List<PixelGrid.Bit> chips = new ArrayList<>();
        for (int i = 0; i < (crit ? 5 : 3); i++) {
            double an = r.getAsDouble() * 6.2832, sp = 3 + 3 * r.getAsDouble();
            double life = 380 + 180 * r.getAsDouble(), delay = 10 + 20 * r.getAsDouble();
            chips.add(new PixelGrid.Bit(Math.cos(an) * sp, Math.sin(an) * sp + 2.5, life, 2.2, 14, delay, 0));
        }
        List<PixelGrid.Bit> sparks = new ArrayList<>();
        for (int i = 0; i < (crit ? 9 : 6); i++) {
            // Thrown back against the stab.
            double an = (r.getAsDouble() - 0.5) * 1.4, c = Math.cos(an), s = Math.sin(an), sp = 8 + 8 * r.getAsDouble();
            double life = 110 + 120 * r.getAsDouble(), delay = r.getAsDouble() * 15;
            sparks.add(new PixelGrid.Bit(-(ux * c - uy * s) * sp, -(uy * c + ux * s) * sp, life, 7, 5, delay, 0));
        }
        List<List<double[]>> cracks = new ArrayList<>();
        for (int k = 0; k < 2; k++) {
            List<double[]> pts = new ArrayList<>();
            double s = -15;
            while (s < 15) {
                pts.add(new double[] {s, (r.getAsDouble() - 0.5) * 1.6});
                s += 3 + 3 * r.getAsDouble();
            }
            pts.add(new double[] {15, 0});
            cracks.add(pts);
        }
        return bits = new Bits(licks, chips, sparks, cracks);
    }

    private static void set(PixelGrid g, double x, double y, double i) {
        ShivPixels.set(g, x, y, i);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = big ? 1.3 : crit ? 1.2 : 1;
        Bits b = bits(ux, uy);
        // Stab flash
        if (t < 60) {
            double q = t / 60.0, len = (10 + 5 * easeOut(q)) * k, w = (2.6 - 1.4 * q) * k, gap = t < 30 ? -1 : (t - 30) / 30.0 * 0.8;
            for (int y = -C; y < C; y++) {
                for (int x = -C; x < C; x++) {
                    double xx = x + 0.5, yy = y + 0.5, u = Math.abs(xx * ux + yy * uy) / len, v = Math.abs(xx * px + yy * py) / w, m = u + v;
                    if (m > 1 || u < gap) continue;
                    g.set(x(x), y(y) - 1, m < 0.35 ? 0 : m < 0.7 ? 1 : 2);
                }
            }
        }
        // Twin cracks
        if (t < 200) {
            double q = t / 200.0, reach = Math.min(1, (t + 20) / 50.0), keep = 1 - clamp((q - 0.3) / 0.7);
            for (int ci = 0; ci < 2; ci++) {
                List<double[]> cr = b.cracks.get(ci);
                double o0 = ci == 0 ? -3 : 3;
                for (int i = 1; i < cr.size(); i++) {
                    double s0 = cr.get(i - 1)[0], a0 = cr.get(i - 1)[1], s1 = cr.get(i)[0], a1 = cr.get(i)[1];
                    double m = Math.max(Math.abs(s0), Math.abs(s1)) / 15;
                    if (m > reach || m > keep + 0.05) continue;
                    double ax = ux * s0 * k + px * (o0 + a0) * k, ay = uy * s0 * k + py * (o0 + a0) * k;
                    double bx = ux * s1 * k + px * (o0 + a1) * k, by = uy * s1 * k + py * (o0 + a1) * k;
                    int col = t < 40 ? 0 : (int) Math.min(6, Math.round(1 + q * 3 + m * 2));
                    boolean broken = q > 0.45 && (i + ci + t / 40) % 3 == 0;
                    if (broken) continue;
                    PixelGrid.line(ax, ay, bx, by, (x, y, qq) -> g.set(x(x), y(y) - 1, col));
                }
            }
        }
        // Flame licks
        for (Lick lk : b.licks) {
            double ms = t - 30 - lk.delay;
            if (ms < 0 || ms > 250) continue;
            double q = ms / 250, grow = easeOut(Math.min(1, q / 0.35)), cut0 = q < 0.4 ? 0 : (q - 0.4) / 0.6, rise = q * q * 6 * k;
            double r0 = 4.5 * k, r1 = r0 + lk.len * k * grow;
            for (double f = cut0; f <= 1; f += 0.04) {
                double r = r0 + (r1 - r0) * f, th = lk.a + lk.curl * f * f;
                double cx = Math.cos(th) * r, cy = Math.sin(th) * r + rise + f * f * 5 * k * grow, hw = (1.5 * (1 - f) + 0.4) * k * (1 - 0.5 * q);
                double c = Math.min(8, (f < 0.25 ? 2 : f < 0.6 ? 3 : f < 0.85 ? 5 : 6) + q * 2.5);
                for (int yy = (int) Math.floor(cy - hw); yy <= Math.ceil(cy + hw); yy++) {
                    for (int xx = (int) Math.floor(cx - hw); xx <= Math.ceil(cx + hw); xx++) {
                        double d = Math.hypot(xx + 0.5 - cx, yy + 0.5 - cy);
                        if (d <= hw) set(g, x(xx), y(yy) - 1, f < 0.4 && q < 0.3 && d < hw * 0.45 ? 1 : c);
                    }
                }
            }
        }
        // Sparks thrown back, and bone chips
        for (PixelGrid.Bit s : b.sparks) {
            double ms = t - s.delay();
            if (ms <= 0 || ms > s.life()) continue;
            double f = ms / s.life(), x0 = s.x(ms), y0 = s.y(ms), vx = s.velX(ms), vy = s.velY(ms);
            double sp = Math.hypot(vx, vy);
            if (sp == 0) sp = 1;
            double len = Math.max(1, Math.min(5, sp * 0.4)), spd = sp;
            PixelGrid.line(x(x0), y(y0), x(x0 - vx / spd * len), y(y0 - vy / spd * len),
                    (x, y, qq) -> set(g, x, y, Math.min(8, Math.round(2 + f * 4 + qq * 2))));
        }
        for (PixelGrid.Bit d : b.chips) {
            double ms = t - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life();
            if (f > 0.75 && (t / 40) % 2 != 0) continue;
            double cx = x(d.x(ms)), cy = y(d.y(ms));
            g.set(cx, cy, f < 0.5 ? 0 : 1);
            g.set(cx + 1, cy, f < 0.5 ? 1 : 2);
            g.set(cx, cy + 1, 7);
        }
    }
}
