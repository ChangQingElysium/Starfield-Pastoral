package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.astroid;
import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelGrid.easeOut;
import static com.stardew.craft.client.weapon.glow.PixelGrid.lump;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Where the carving knife lands, a cold flash in pixels: a long four-point star along the cut,
 * white at the heart through ice blue with a navy rim, hollowing into its tips; a hairline that
 * runs past it and breaks from the middle; a broken shock ring wider across the cut; steel sparks
 * thrown along the cut, a few chips that fall, and glints that wink as it clears. A stab's star
 * is shorter; a crit crosses it and doubles the hairline. The skill's quick stabs use a lite hit
 * that leaves room for the carve marks. No soft light.
 *
 * <p>Mirrors {@code paintKnifeHit} in {@code build/work/weapon-vfx-craft/preview/knife_paint.js}.
 */
public final class KnifeHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<KnifeHitBurst> ACTIVE = new ArrayList<>();
    private static final PixelGrid STAR = new PixelGrid(SIZE, SIZE);

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean stab, crit, lite;
    private final List<PixelGrid.Bit> sparks = new ArrayList<>(), chips = new ArrayList<>(), glints = new ArrayList<>();
    private boolean thrown;

    private KnifeHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean stab, boolean crit,
            boolean lite) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.stab = stab;
        this.crit = crit;
        this.lite = lite;
    }

    /**
     * {@code cut}: unit world direction the blow crossed the view. {@code own}: landed by the
     * local player, so it may be drawn in the hand pass.
     */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean stab,
            boolean crit, boolean lite) {
        if (ACTIVE.size() >= MAX) ACTIVE.remove(0).close();
        ACTIVE.add(new KnifeHitBurst(origin, nowMs, cut, seed, own, stab, crit, lite));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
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
        return 800;
    }

    /** Throws the pieces once, along the cut as it first showed on screen. */
    private void throwBits(double ux, double uy) {
        if (thrown) return;
        thrown = true;
        int[] n = {0};
        DoubleSupplier r = () -> h32(seed, n[0]++, 61);
        // Sparks along the cut, both ways, most of them forward.
        for (int i = 0; i < (stab ? 11 : 15) + (crit ? 6 : 0); i++) {
            int back = i % 5 == 4 ? -1 : 1;
            double[] j = disc(r, 0.45);
            double sp = (8 + 10 * r.getAsDouble()) * (back < 0 ? 0.6 : 1);
            double vx = ux * back + j[0], vy = uy * back + j[1], l = len(vx, vy);
            double life = 150 + 170 * r.getAsDouble(), delay = r.getAsDouble() * 20;
            sparks.add(new PixelGrid.Bit(vx / l * sp, vy / l * sp, life, 7, 9, delay, 0));
        }
        for (int i = 0; i < (stab ? 4 : 6); i++) {
            double sp = 2 + 3 * r.getAsDouble();
            double[] j = disc(r, 0.9);
            double vx = ux * 0.6 + j[0], vy = uy * 0.6 + j[1] + 0.55, l = len(vx, vy);
            double life = 480 + 260 * r.getAsDouble(), delay = 10 + r.getAsDouble() * 30;
            chips.add(new PixelGrid.Bit(vx / l * sp, vy / l * sp, life, 1.8, 15, delay, r.getAsDouble() > 0.5 ? 1 : 0));
        }
        for (int i = 0; i < 3; i++) {
            double[] j = disc(r, 0.9);
            double side = i % 2 == 1 ? -1 : 1;
            double gx = (ux * (0.6 + 0.6 * r.getAsDouble()) * side + j[0]) * 12;
            double gy = (uy * (0.6 + 0.6 * r.getAsDouble()) * side + j[1]) * 12;
            // A glint stays put: its "velocity" fields hold its texel position.
            glints.add(new PixelGrid.Bit(gx, gy, 110, 1, 0, 90 + 70 * i + 30 * r.getAsDouble(), 0));
        }
        if (lite) {
            while (sparks.size() > 5) sparks.remove(sparks.size() - 1);
            chips.clear();
            glints.clear();
        }
    }

    private static double[] disc(DoubleSupplier r, double radius) {
        double a = r.getAsDouble() * 6.2832, m = Math.sqrt(r.getAsDouble()) * radius;
        return new double[] {Math.cos(a) * m, Math.sin(a) * m};
    }

    private static double len(double x, double y) {
        double l = Math.hypot(x, y);
        return l == 0 ? 1 : l;
    }

    @Override
    void paint(PixelGrid g, int t, double ux, double uy) {
        throwBits(ux, uy);
        double k = crit ? 1.2 : lite ? 0.7 : 1;
        // Star: a long thin four-point star along the cut and a small one across it, hollowing
        // into four tips as it fades from white to ice.
        if (t < 120) {
            double q = t / 120.0, grow = 1 + 0.2 * easeOut(q), thin = 1 - 0.72 * q;
            double hole = q < 0.35 ? -1 : (q - 0.35) / 0.65 * 0.9, cool = q * 3.5;
            List<double[]> stars = new ArrayList<>();
            stars.add(new double[] {ux, uy, (stab ? 12 : 17) * k * grow, (stab ? 4.6 : 5.6) * k * thin});
            stars.add(new double[] {-uy, ux, (stab ? 7 : 8) * k * grow, 3 * k * thin});
            if (crit) {
                stars.add(new double[] {(ux - uy) * 0.7071, (ux + uy) * 0.7071, 10 * grow, 2.6 * thin});
                stars.add(new double[] {(ux + uy) * 0.7071, (uy - ux) * 0.7071, 10 * grow, 2.6 * thin});
            }
            STAR.clear();
            for (int yy = -C; yy < C; yy++) {
                for (int xx = -C; xx < C; xx++) {
                    double m = 9;
                    for (double[] s : stars) m = Math.min(m, astroid(xx + 0.5, yy + 0.5, s[0], s[1], s[2], s[3]));
                    if (m > 1 || m < hole) continue;
                    int base = m < 0.3 ? 0 : m < 0.55 ? 1 : m < 0.8 ? 3 : 5;
                    STAR.set(x(xx), y(yy) - 1, (int) Math.min(6, Math.round(base + cool)));
                }
            }
            g.rimmed(STAR, q < 0.5 ? 7 : 6);
        }
        // Hairline: longer than the star, breaking from the middle out to both ends.
        if (t < 160) {
            double q = t / 160.0, l = (11 + 19 * easeOut(Math.min(1, t / 60.0))) * k;
            double gap = q < 0.25 ? 0 : (q - 0.25) / 0.75;
            flare(g, ux, uy, l, q, gap, t);
            if (crit) flare(g, -uy, ux, l, q, gap, t);
        }
        // Shock ring: a broken oval wider across the cut, thick then thin, crumbling at the end;
        // it waits 20 ms so it does not pile onto the star.
        if (!lite && t >= 20 && t < 260) {
            double q = (t - 20) / 240.0, r = 5 + 13 * easeOut(q), keep = 1 - clamp((q - 0.25) / 0.75);
            int w = q < 0.35 ? 2 : 1, c = (int) Math.round(2 + q * 4);
            double offset = h32(seed, 5);
            for (int i = 0; i < Math.ceil(r * 9); i++) {
                double an = i / (r * 9) * 6.2832, dash = (an / 6.2832 * 11 + offset) % 1;
                if (dash > 0.72) continue;
                double ca = Math.cos(an), sa = Math.sin(an);
                double ex = ux * ca * 0.8 - uy * sa * 1.15, ey = uy * ca * 0.8 + ux * sa * 1.15;
                for (int d = 0; d < w; d++) {
                    double px = x(ex * (r + d)), py = y(ey * (r + d)) - 1;
                    if (lump(px, py, seed + 3, keep * 1.05)) g.set(px, py, Math.min(6, c + d));
                }
            }
        }
        // Steel sparks: short streaks along their flight, white at the head.
        for (PixelGrid.Bit s : sparks) {
            double ms = t - s.delay();
            if (ms <= 0 || ms > s.life()) continue;
            double f = ms / s.life(), px = s.x(ms), py = s.y(ms), vx = s.velX(ms), vy = s.velY(ms);
            double sp = Math.hypot(vx, vy);
            if (sp == 0) sp = 1;
            double l = Math.max(1, Math.min(7, sp * 0.5)), tx = px - vx / sp * l, ty = py - vy / sp * l;
            PixelGrid.line(x(px), y(py), x(tx), y(ty),
                    (gx, gy, a) -> g.set(gx, gy, (int) Math.min(6, Math.round(f * 4 + a * 3))));
        }
        // Chips: bright steel grains that fall, a darker texel trailing.
        for (PixelGrid.Bit d : chips) {
            double ms = t - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life(), dx = d.x(ms), dy = d.y(ms), vx = d.velX(ms), vy = d.velY(ms);
            int c = f < 0.45 ? 8 : 9;
            g.set(x(dx), y(dy), c);
            if (d.extra() > 0 && f < 0.6) {
                g.set(x(dx) + 1, y(dy), c);
                g.set(x(dx), y(dy) + 1, c + 1);
            }
            double sp = Math.hypot(vx, vy);
            if (sp > 1) g.set(x(dx - vx / sp * 1.5), y(dy - vy / sp * 1.5), 10);
        }
        // Glints: a few winks as it clears.
        for (PixelGrid.Bit glint : glints) {
            double ms = t - glint.delay();
            if (ms < 0 || ms > glint.life()) continue;
            double q = ms / glint.life();
            int arm = q < 0.3 || q > 0.7 ? 1 : 2;
            long cx = Math.round(x(glint.vx())), cy = Math.round(y(glint.vy()) - 1);
            g.set(cx, cy, 0);
            for (int i = 1; i <= arm; i++) {
                int c = i == 1 ? 2 : 4;
                g.set(cx + i, cy, c);
                g.set(cx - i, cy, c);
                g.set(cx, cy + i, c);
                g.set(cx, cy - i, c);
            }
        }
    }

    private static void flare(PixelGrid g, double ux, double uy, double l, double q, double gap, int t) {
        PixelGrid.line(-ux * l, -uy * l, ux * l, uy * l, (px, py, s) -> {
            double m = Math.abs(s - 0.5) * 2;
            if (m < gap || m > 1 - q * 0.25) return;
            g.set(x(px), y(py) - 1, (int) Math.min(6, Math.round(m * 2 + q * 5)));
            if (t < 40) g.set(x(px) + Math.round(-uy), y(py) - 1 - Math.round(ux), (int) Math.round(2 + m * 3));
        });
    }
}
