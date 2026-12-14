package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelGrid.easeOut;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.CutlassPixels;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the dragontooth cutlass lands, "fang bite", in the cutlass's bone-and-purple palette with
 * no outline: a long thin diamond flash along the blow, white in the middle, breaking from the
 * centre after 40 ms; a one-texel zigzag crack along the blow that goes from white to pink and
 * dims from both ends; three broad-rooted fangs hooked off the crack to one side, bone tips and
 * purple roots, that grow out and then shrink from the root; hairline sparks along the blow;
 * a few bone chips that fall. A crit shows five fangs on both sides; the judgement's hits are a
 * size larger again. A short soft light is the only smooth part.
 *
 * <p>Mirrors {@code paintCutlassHit} and {@code cutlassHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/cutlass_paint.js}.
 */
public final class CutlassHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<CutlassHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private CutlassHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: a hit of the judgement. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new CutlassHitBurst(origin, nowMs, cut, seed, own, crit, big));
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

    @Override
    int[] palette() {
        return CutlassPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = crit ? 1.3f : 1;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(out, m, at, right, up, 0.5f * k, 0, 0xFFF0F6, (float) Math.exp(-age / 30));
        if (age < 260) SoftFx.billboard(out, m, at, right, up, (float) (0.9 + 0.5 * easeOut(age / 200.0)) * k, 0,
                0xB070F0, 0.45f * (float) Math.exp(-age / 90));
    }

    private record Bits(List<PixelGrid.Bit> sparks, List<PixelGrid.Bit> chips, List<double[]> crack) {}

    private Bits bits(double ux, double uy) {
        if (bits != null) return bits;
        int[] n = {0};
        DoubleSupplier r = () -> h32(seed, n[0]++, 71);
        List<PixelGrid.Bit> sparks = new ArrayList<>(), chips = new ArrayList<>();
        List<double[]> crack = new ArrayList<>();
        for (int i = 0; i < (crit ? 14 : 9); i++) {
            double back = i % 4 == 3 ? -1 : 1, an = (r.getAsDouble() - 0.5) * 0.9, c = Math.cos(an), s = Math.sin(an);
            double sp = (9 + 9 * r.getAsDouble()) * (back < 0 ? 0.6 : 1);
            double life = 120 + 140 * r.getAsDouble();
            sparks.add(new PixelGrid.Bit((ux * c - uy * s) * back * sp, (uy * c + ux * s) * back * sp, life, 8, 6,
                    r.getAsDouble() * 15, 0));
        }
        for (int i = 0; i < (crit ? 5 : 3); i++) {
            double an = (r.getAsDouble() - 0.5) * 1.8, sp = 2.5 + 2.5 * r.getAsDouble();
            double vx = (ux * Math.cos(an) - uy * Math.sin(an)) * sp * 0.7, vy = (uy * Math.cos(an) + ux * Math.sin(an)) * sp * 0.7 + 2;
            double life = 420 + 200 * r.getAsDouble();
            chips.add(new PixelGrid.Bit(vx, vy, life, 2, 14, 15 + 20 * r.getAsDouble(), 0));
        }
        // Kinks every 4 to 7 texels along the blow, up to one texel aside.
        double s = -24;
        while (s < 24) {
            crack.add(new double[] {s, (r.getAsDouble() - 0.5) * 2});
            s += 4 + 3 * r.getAsDouble();
        }
        crack.add(new double[] {24, 0});
        return bits = new Bits(sparks, chips, crack);
    }

    /** A hooked fang rooted at (ox, oy) pointing along (dx, dy), {@code len} long and {@code w} wide at the root, missing before {@code cut0}. */
    private static void fang(PixelGrid g, double ox, double oy, double dx, double dy, double len, double w, double cut0) {
        if (len <= 0) return;
        int x0 = (int) Math.floor(Math.min(ox, ox + dx * len) - w), x1 = (int) Math.ceil(Math.max(ox, ox + dx * len) + w);
        int y0 = (int) Math.floor(Math.min(oy, oy + dy * len) - w), y1 = (int) Math.ceil(Math.max(oy, oy + dy * len) + w);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                double px = x + 0.5 - ox, py = y + 0.5 - oy, u = px * dx + py * dy, v = -px * dy + py * dx;
                if (u < cut0 || u > len) continue;
                double f = u / len, hw = Math.max(0.5, w / 2 * (1 - f));
                if (Math.abs(v) > hw) continue;
                g.set(x(x), y(y) - 1, v > hw - 1 && hw > 1.5 && f < 0.75 ? 6 : f < 0.3 ? 5 : f < 0.55 ? 3 : f < 0.8 ? 1 : 0);
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = big ? 1.3 : crit ? 1.25 : 1;
        Bits b = bits(ux, uy);
        // Bone-crack flash
        if (t < 80) {
            double q = t / 80.0, len = (16 + 8 * easeOut(q)) * k, w = (3.2 - 2 * q) * k, gap = t < 40 ? -1 : (t - 40) / 40.0 * 0.8;
            for (int y = -C; y < C; y++) {
                for (int x = -C; x < C; x++) {
                    double xx = x + 0.5, yy = y + 0.5, u = Math.abs(xx * ux + yy * uy) / len, v = Math.abs(xx * px + yy * py) / w;
                    double m = u + v;
                    if (m > 1 || u < gap) continue;
                    g.set(x(x), y(y) - 1, m < 0.35 ? 0 : m < 0.7 ? 1 : 2);
                }
            }
        }
        // Crack
        if (t < 220) {
            double q = t / 220.0, reach = Math.min(1, (t + 20) / 50.0), keep = 1 - clamp((q - 0.3) / 0.7);
            for (int i = 1; i < b.crack.size(); i++) {
                double[] p0 = b.crack.get(i - 1), p1 = b.crack.get(i);
                double m = Math.max(Math.abs(p0[0]), Math.abs(p1[0])) / 24;
                if (m > reach || m > keep + 0.05) continue;
                double ax = ux * p0[0] * k + px * p0[1], ay = uy * p0[0] * k + py * p0[1];
                double bx = ux * p1[0] * k + px * p1[1], by = uy * p1[0] * k + py * p1[1];
                int c = t < 40 ? 0 : (int) Math.min(5, Math.round(1 + q * 3 + m * 1.5));
                if (q > 0.45 && (i + t / 40) % 3 == 0) continue;
                PixelGrid.line(ax, ay, bx, by, (x, y, qq) -> g.set(x(x), y(y) - 1, c));
            }
        }
        // Fangs
        if (t >= 20 && t < 240) {
            double q = (t - 20) / 220.0, grow = easeOut(Math.min(1, q / 0.25)), cut0 = q < 0.3 ? 0 : (q - 0.3) / 0.7;
            double ca = Math.cos(0.75), sa = Math.sin(0.75);
            double[][] fangs = crit ? new double[][] {{-12, 1}, {-4, 1}, {4, 1}, {12, 1}, {0, -1}}
                    : new double[][] {{-10, 1}, {0, 1}, {10, 1}};
            for (double[] fg : fangs) {
                double s0 = fg[0], side = fg[1], ox = ux * s0 * k, oy = uy * s0 * k;
                double dx = px * ca * side + ux * sa, dy = py * ca * side + uy * sa;
                double len = (side < 0 ? 10 : 13) * k * grow * (1 - 0.2 * Math.abs(s0) / 12);
                fang(g, ox, oy, dx, dy, len, 7.5 * k, cut0 * len);
            }
        }
        // Sparks
        for (PixelGrid.Bit s : b.sparks) {
            double ms = t - s.delay();
            if (ms <= 0 || ms > s.life()) continue;
            double f = ms / s.life(), x0 = s.x(ms), y0 = s.y(ms), vx = s.velX(ms), vy = s.velY(ms);
            double sp = Math.hypot(vx, vy);
            if (sp == 0) sp = 1;
            double len = Math.max(1, Math.min(6, sp * 0.45)), ex = vx / sp * len, ey = vy / sp * len;
            PixelGrid.line(x(x0), y(y0), x(x0 - ex), y(y0 - ey),
                    (x, y, qq) -> g.set(x, y, (int) Math.min(7, Math.round(1 + f * 3 + qq * 3))));
        }
        // Bone chips
        for (PixelGrid.Bit d : b.chips) {
            double ms = t - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life();
            if (f > 0.8 && (t / 40) % 2 != 0) continue;
            double cx = x(d.x(ms)), cy = y(d.y(ms));
            g.set(cx, cy, f < 0.5 ? 0 : 1);
            g.set(cx + 1, cy, f < 0.5 ? 1 : 2);
            g.set(cx, cy + 1, 6);
        }
    }
}
