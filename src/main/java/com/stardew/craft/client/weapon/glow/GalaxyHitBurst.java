package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.GalaxyPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the galaxy sword lands, an eclipse in the swing's own language: along the cut a lens of
 * night opens on the target, rimmed white to ice cyan with a small four-point star across the cut,
 * and shuts to a bright seam that breaks; a tilted orbit ring spreads out with a white planet
 * riding it, front half ice and back half violet, breaking into dashes; star dust drifts off,
 * blinking, every fourth one a cross. Crits and skill hits add a constellation of four stars lit
 * one after another and joined into an open line. Skill hits are a size larger. The soft light
 * under it is the only smooth part.
 *
 * <p>Mirrors {@code paintGalaxyHit} and {@code galaxyHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/galaxy_paint.js}.
 */
public final class GalaxyHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<GalaxyHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private GalaxyHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: a skill's hit. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new GalaxyHitBurst(origin, nowMs, cut, seed, own, crit, big));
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
        return 480;
    }

    @Override
    int[] palette() {
        return GalaxyPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = crit ? 1.25f : 1;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 80) SoftFx.billboard(out, m, at, right, up, 0.45f * k, 0, 0xF4FAFF, (float) Math.exp(-age / 28));
        if (age < 200) SoftFx.billboard(out, m, at, right, up, 0.3f * k, 0, 0x7FD8FF, 0.4f * (float) Math.exp(-age / 60));
        if (age < 340) SoftFx.billboard(out, m, at, right, up, (float) (0.8 + 0.5 * easeOut(age / 240.0)) * k, 0, 0x8A62F0,
                0.45f * (float) Math.exp(-age / 120));
    }

    /** The preview's clamped ease. */
    private static double easeOut(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    private record Dust(PixelGrid.Bit bit, boolean cross) {}

    private record Bits(List<Dust> dust, double[][] nodes, double bead) {}

    private Bits bits() {
        if (bits != null) return bits;
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 97);
        List<Dust> dust = new ArrayList<>();
        int nd = crit ? 14 : 10;
        for (int i = 0; i < nd; i++) {
            double an = (i + r.getAsDouble() * 0.8) / nd * 6.2832, sp = 4 + 5 * r.getAsDouble();
            double life = 240 + 180 * r.getAsDouble(), delay = 10 + 30 * r.getAsDouble();
            dust.add(new Dust(new PixelGrid.Bit(Math.cos(an) * sp, Math.sin(an) * sp + 0.4, life, 3.2, 1, delay, 0), i % 4 == 0));
        }
        // The constellation: an open line round one side, near and far in turn.
        double[][] nodes = new double[4][];
        double an = r.getAsDouble() * 6.2832;
        for (int i = 0; i < 4; i++) {
            double m = i % 2 != 0 ? 17 + 5 * r.getAsDouble() : 10 + 4 * r.getAsDouble();
            nodes[i] = new double[] {Math.cos(an) * m, Math.sin(an) * m};
            an += 0.75 + 0.5 * r.getAsDouble();
        }
        return bits = new Bits(dust, nodes, r.getAsDouble() * 6.2832);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = big ? 1.3 : crit ? 1.15 : 1;
        Bits b = bits();
        // The eye of the rift
        if (t < 200) {
            double lh = (11 + 5 * easeOut(t / 60.0)) * k, wm = 5 * k;
            double open = t < 30 ? t / 30.0 : t < 90 ? 1 : Math.max(0, 1 - (t - 90) / 70.0), tip = 6 * k * (1 - t / 200.0);
            for (int y = -C; y < C; y++) {
                for (int x = -C; x < C; x++) {
                    double xx = x + 0.5, yy = y + 0.5, u = xx * ux + yy * uy, v = xx * px + yy * py, au = Math.abs(u), av = Math.abs(v);
                    int c = -1;
                    if (au <= lh) {
                        double f = au / lh, wv = open * (1 - f * f) * wm;
                        if (wv >= 0.8) {
                            if (av <= wv) {
                                if (av > wv - 1) c = f < 0.45 ? 0 : f < 0.75 ? 1 : 2;
                                else {
                                    double nv = vnoise((float) ((u + 40) / 3), (float) ((v + 40) / 2), seed + 5);
                                    double st = h32((int) Math.floor(u + 40), (int) Math.floor(v + 40), seed + 9);
                                    c = st > 0.9 ? (st > 0.96 ? 0 : 1) : nv > 0.64 ? 4 : nv > 0.42 ? 5 : 6;
                                }
                            }
                        } else if (av < 0.5 && t < 170 && !(t > 120 && ((int) Math.floor(au) + t / 20) % 3 == 0)) {
                            c = t < 110 ? 1 : 2;
                        }
                    } else if (av < 0.5 && au < lh + tip) {
                        c = au < lh + tip * 0.5 ? 2 : 3;
                    }
                    if (c >= 0) g.set(x(x), y(y) - 1, c);
                }
            }
            // The four-point star across the cut
            if (t < 70) {
                double a = (7 - 6 * t / 70.0) * k, bb = (2.5 - 2 * t / 70.0) * k;
                int ca = (int) Math.ceil(a);
                for (int s = -ca; s <= ca; s++) {
                    double f = Math.abs(s) / a;
                    if (f > 1) continue;
                    g.set(x(px * s), y(py * s) - 1, f < 0.3 ? 0 : 1);
                    if (Math.abs(s) <= bb) g.set(x(ux * s), y(uy * s) - 1, f < 0.5 ? 0 : 1);
                }
            }
        }
        // The orbit ring
        if (t >= 20 && t < 340) {
            double q = (t - 20) / 320.0, r = (7 + 9 * easeOut(q / 0.7)) * k, a = r, bR = r * 0.36;
            int steps = (int) Math.ceil(a * 7);
            for (int i = 0; i < steps; i++) {
                double th = (double) i / steps * 6.2832;
                boolean front = Math.sin(th) > 0;
                if (q > 0.35 && ((int) Math.floor(th / (Math.PI / 9)) + t / 40) % 3 == 0) continue;
                if (q > 0.7 && i % 2 != 0) continue;
                double x = px * Math.cos(th) * a + ux * Math.sin(th) * bR, y = py * Math.cos(th) * a + uy * Math.sin(th) * bR;
                g.set(x(x), y(y) - 1, (int) Math.min(8, (front ? (q < 0.3 ? 1 : 2) : 6) + Math.round(q * 2)));
            }
            if (q < 0.8) {
                double th = b.bead + t / 90.0, x = px * Math.cos(th) * a + ux * Math.sin(th) * bR, y = py * Math.cos(th) * a + uy * Math.sin(th) * bR;
                boolean fr = Math.sin(th) > 0;
                g.set(x(x), y(y) - 1, fr ? 0 : 3);
                g.set(x(x) + 1, y(y) - 1, fr ? 1 : 5);
                g.set(x(x), y(y), fr ? 1 : 5);
            }
        }
        // Star dust
        for (Dust d : b.dust) {
            PixelGrid.Bit bit = d.bit;
            double ms = t - bit.delay();
            if (ms <= 0 || ms > bit.life()) continue;
            double f = ms / bit.life(), cx = x(bit.x(ms)), cy = y(bit.y(ms));
            boolean on = Math.sin(t / 35.0 + bit.delay()) > -0.3;
            if (f > 0.6 && !on) continue;
            g.set(cx, cy, f < 0.35 ? 0 : on ? 1 : 3);
            if (d.cross && f < 0.5) {
                int c = f < 0.25 ? 2 : 5;
                g.set(cx - 1, cy, c);
                g.set(cx + 1, cy, c);
                g.set(cx, cy - 1, c);
                g.set(cx, cy + 1, c);
            }
        }
        // The constellation
        if (crit && t >= 60 && t < 360) {
            double fade = clamp((t - 260) / 100.0);
            for (int i = 0; i < 4; i++) {
                int on = t - 60 - i * 35;
                if (on < 0) continue;
                double nx = b.nodes[i][0] * k, ny = b.nodes[i][1] * k;
                g.set(x(nx), y(ny) - 1, fade > 0.5 ? 3 : on < 40 ? 0 : 1);
                if (on < 60) {
                    g.set(x(nx) - 1, y(ny) - 1, 2);
                    g.set(x(nx) + 1, y(ny) - 1, 2);
                    g.set(x(nx), y(ny) - 2, 2);
                    g.set(x(nx), y(ny), 2);
                }
                if (i > 0) {
                    double ax = b.nodes[i - 1][0] * k, ay = b.nodes[i - 1][1] * k, reach = clamp(on / 40.0);
                    int tt = t;
                    PixelGrid.line(ax, ay, ax + (nx - ax) * reach, ay + (ny - ay) * reach, (x, y, qq) -> {
                        int st = (int) Math.floor(qq * 12);
                        if (fade > 0 && (st + tt / 20) % 2 == 0) return;
                        if (fade > 0.7 && st % 3 != 0) return;
                        g.set(x(x), y(y) - 1, fade > 0.4 ? 6 : 5);
                    });
                }
            }
        }
    }
}
