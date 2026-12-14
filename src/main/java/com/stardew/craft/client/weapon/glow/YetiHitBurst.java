package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelGrid.easeOut;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.YetiPixels;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the yeti tooth lands, "ice crack", in the blade's blues with no outline: a thin concave
 * four-point flash along the blow that hollows from the middle after 35 ms; zigzag cracks radiating
 * from the hit, each with a fork, white turning cyan and blue, dimming from the tips; ice prisms
 * thrust out to one side of the blow (five, on both sides, for a crit) that snap into drifting
 * pieces at 160 ms; ice chips that fly and fall; a few cross-shaped motes. A short soft light is
 * the only smooth part. The mark's blow and the spines' hits are a size larger.
 *
 * <p>Mirrors {@code paintYetiHit} and {@code yetiHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/yeti_paint.js}.
 */
public final class YetiHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<YetiHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private YetiHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: a skill's hit. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) ACTIVE.remove(0).close();
        ACTIVE.add(new YetiHitBurst(origin, nowMs, cut, seed, own, crit, big));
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

    /** A size up from the other boards, so the ice reads on a busy target. */
    @Override
    float scale() {
        return 1.3f;
    }

    @Override
    int[] palette() {
        return YetiPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = (crit ? 1.3f : 1) * 1.3f;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(out, m, at, right, up, 0.55f * k, 0, 0xF0FCFF, (float) Math.exp(-age / 32));
        if (age < 360) SoftFx.billboard(out, m, at, right, up, (float) (0.85 + 0.5 * easeOut(age / 220.0)) * k, 0,
                0x2CB4FF, 0.62f * (float) Math.exp(-age / 120));
    }

    private record Crack(List<double[]> pts, double[] twig) {}

    private record Crystal(double dx, double dy, double len, double w, double[] breaks) {}

    private record Star(double x, double y, double delay) {}

    private record Bits(List<Crack> cracks, List<Crystal> crystals, List<PixelGrid.Bit> chips, List<Star> stars) {}

    private Bits bits(double ux, double uy) {
        if (bits != null) return bits;
        int[] n = {0};
        DoubleSupplier r = () -> h32(seed, n[0]++, 83);
        double px = -uy, py = ux;
        List<Crack> cracks = new ArrayList<>();
        int nc = crit ? 7 : 5;
        for (int i = 0; i < nc; i++) {
            double base = (double) i / nc * 6.2832 + r.getAsDouble() * 0.5, len = 13 + 9 * r.getAsDouble(), s = 0, ang = base;
            List<double[]> pts = new ArrayList<>();
            pts.add(new double[] {0, 0});
            while (s < len) {
                s += 3 + 2.5 * r.getAsDouble();
                ang += (r.getAsDouble() - 0.5) * 0.7;
                double[] last = pts.get(pts.size() - 1);
                double stepX = Math.cos(ang) * (3 + 2 * r.getAsDouble());
                double stepY = Math.sin(ang) * (3 + 2 * r.getAsDouble());
                pts.add(new double[] {last[0] + stepX, last[1] + stepY});
            }
            int mid = pts.size() / 2;
            double ta = ang + (r.getAsDouble() > 0.5 ? 1 : -1) * (0.6 + 0.4 * r.getAsDouble());
            double[] m = pts.get(mid);
            double tx = Math.cos(ta) * (3 + 3 * r.getAsDouble());
            double ty = Math.sin(ta) * (3 + 3 * r.getAsDouble());
            cracks.add(new Crack(pts, new double[] {m[0], m[1], m[0] + tx, m[1] + ty}));
        }
        double[][] cr = crit ? new double[][] {{-0.5, 1}, {-0.15, 1}, {0.2, 1}, {0.55, 1}, {0, -1}}
                : new double[][] {{-0.35, 1}, {0, 1}, {0.35, 1}};
        List<Crystal> crystals = new ArrayList<>();
        for (double[] c0 : cr) {
            double sp = c0[0], side = c0[1], ang = sp * 1.9, c = Math.cos(ang), s = Math.sin(ang);
            double dx = px * side * c + ux * s + ux * 0.2, dy = py * side * c + uy * s + uy * 0.2, l = Math.hypot(dx, dy);
            double len = (side < 0 ? 11 : 15) * (1 - 0.3 * Math.abs(sp)) + 3 * r.getAsDouble();
            double w = 6.5 + 1.5 * r.getAsDouble();
            double b0 = 0.35 + 0.1 * r.getAsDouble(), b1 = 0.65 + 0.1 * r.getAsDouble();
            crystals.add(new Crystal(dx / l, dy / l, len, w, new double[] {b0, b1}));
        }
        List<PixelGrid.Bit> chips = new ArrayList<>();
        for (int i = 0; i < (crit ? 9 : 6); i++) {
            double an = (r.getAsDouble() - 0.5) * 2.4, sp = 3 + 4 * r.getAsDouble(), c = Math.cos(an), s = Math.sin(an);
            double vx = (ux * c - uy * s) * sp * 0.8 + px * (r.getAsDouble() - 0.5) * 2, vy = (uy * c + ux * s) * sp * 0.8 + 2.5;
            double life = 360 + 220 * r.getAsDouble(), delay = 10 + 25 * r.getAsDouble();
            chips.add(new PixelGrid.Bit(vx, vy, life, 2.2, 15, delay, Math.floor(r.getAsDouble() * 3)));
        }
        List<Star> stars = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double a = r.getAsDouble() * 6.2832, m = 9 + 9 * r.getAsDouble();
            stars.add(new Star(Math.cos(a) * m, Math.sin(a) * m, 50 + 60 * i + 30 * r.getAsDouble()));
        }
        return bits = new Bits(cracks, crystals, chips, stars);
    }

    /** One prism rooted at the centre pointing along (dx, dy); {@code cuts} break it into pieces each pushed {@code drift} further out. */
    private static void prism(PixelGrid g, double dx, double dy, double len, double w, int shade, double[] cuts, double drift) {
        if (len <= 0) return;
        int rr = (int) Math.ceil(len + w + drift + 2);
        for (int y = -rr; y <= rr; y++) {
            for (int x = -rr; x <= rr; x++) {
                double px = x + 0.5, py = y + 0.5, u = px * dx + py * dy;
                int seg = 0;
                for (double c : cuts) if (u - seg * drift > c * len) seg++;
                u -= seg * drift;
                double v = -px * dy + py * dx;
                if (u < 0 || u > len) continue;
                boolean gap = false;
                for (double c : cuts) if (drift > 0 && Math.abs(u - c * len) < 0.9) gap = true;
                if (gap) continue;
                double f = u / len, hw = Math.max(0.5, w / 2 * (1 - f));
                if (Math.abs(v) > hw) continue;
                int c;
                if (f > 0.8) c = 0;
                else if (Math.abs(v) < 0.6 && f > 0.08) c = 1;
                else if (v < 0) c = f < 0.4 ? 3 : 2;
                else c = v > hw - 1 && hw > 1.6 ? 7 : f < 0.4 ? 5 : 4;
                g.set(x(x), y(y) - 1, Math.min(8, c + shade));
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = big ? 1.3 : crit ? 1.2 : 1;
        Bits b = bits(ux, uy);
        // Ice flash: a concave four-point star along the blow
        if (t < 70) {
            double q = t / 70.0, len = (15 + 7 * easeOut(q)) * k, w = (5 - 2.5 * q) * k, gap = t < 35 ? -1 : (t - 35) / 35.0 * 0.75;
            for (int y = -C; y < C; y++) {
                for (int x = -C; x < C; x++) {
                    double xx = x + 0.5, yy = y + 0.5, u = Math.abs(xx * ux + yy * uy) / len, v = Math.abs(xx * px + yy * py) / w;
                    double m = Math.pow(Math.sqrt(u) + Math.sqrt(v), 2);
                    if (m > 1 || u < gap) continue;
                    g.set(x(x), y(y) - 1, m < 0.3 ? 0 : m < 0.65 ? 1 : 2);
                }
            }
        }
        // Cracks
        if (t < 280) {
            double q = t / 280.0, reach = Math.min(1, (t + 20) / 60.0), keep = 1 - clamp((q - 0.35) / 0.65);
            for (Crack c : b.cracks) {
                int nSeg = c.pts.size() - 1;
                for (int i = 1; i <= nSeg; i++) {
                    double m = (double) i / nSeg;
                    if (m > reach || m > keep + 0.05) continue;
                    if (q > 0.5 && (i + t / 40) % 3 == 0) continue;
                    double[] p0 = c.pts.get(i - 1), p1 = c.pts.get(i);
                    int col = t < 40 ? 0 : (int) Math.min(6, Math.round(1 + q * 3 + m * 2));
                    PixelGrid.line(p0[0] * k, p0[1] * k, p1[0] * k, p1[1] * k, (x, y, qq) -> g.set(x(x), y(y) - 1, col));
                }
                if (reach > 0.6 && keep > 0.4) {
                    double[] tw = c.twig;
                    int col = t < 60 ? 1 : (int) Math.min(6, Math.round(2 + q * 3));
                    PixelGrid.line(tw[0] * k, tw[1] * k, tw[2] * k, tw[3] * k, (x, y, qq) -> g.set(x(x), y(y) - 1, col));
                }
            }
        }
        // Prisms
        if (t >= 20 && t < 300) {
            double q = (t - 20) / 280.0, grow = easeOut(Math.min(1, q / 0.18)), brk = clamp((t - 160) / 140.0);
            double drift = brk * 4 * k;
            int shade = (int) Math.round(brk * 2.5);
            for (Crystal c : b.crystals) {
                if (brk > 0.75 && (t / 20) % 2 != 0) continue;
                prism(g, c.dx, c.dy, c.len * k * grow, c.w * k, shade, brk > 0 ? c.breaks : new double[0], drift);
            }
        }
        // Ice chips
        for (PixelGrid.Bit d : b.chips) {
            double ms = t - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life();
            if (f > 0.7 && (t / 40) % 2 != 0) continue;
            double cx = x(d.x(ms)), cy = y(d.y(ms));
            int lt = f < 0.4 ? 0 : 1, shape = (int) d.extra();
            if (shape == 0) {
                g.set(cx, cy, lt);
                g.set(cx + 1, cy, 2);
                g.set(cx, cy + 1, 5);
            } else if (shape == 1) {
                g.set(cx, cy, lt);
                g.set(cx, cy + 1, 3);
                g.set(cx + 1, cy + 1, 6);
                g.set(cx - 1, cy + 1, 2);
            } else {
                g.set(cx, cy, lt + 1);
                g.set(cx + 1, cy - 1, lt);
                g.set(cx - 1, cy + 1, 5);
            }
        }
        // Motes
        for (Star s : b.stars) {
            double ms = t - s.delay;
            if (ms < 0 || ms > 150) continue;
            double cx = x(s.x * k), cy = y(s.y * k) - 1 + ms * 0.01;
            g.set(cx, cy, ms < 70 ? 0 : 1);
            if (ms < 50 || (ms >= 90 && ms < 120)) {
                g.set(cx - 1, cy, 2);
                g.set(cx + 1, cy, 2);
                g.set(cx, cy - 1, 2);
                g.set(cx, cy + 1, 2);
            }
        }
    }
}
