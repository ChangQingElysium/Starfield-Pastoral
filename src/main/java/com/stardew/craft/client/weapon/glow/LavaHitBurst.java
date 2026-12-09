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
import java.util.function.Predicate;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the lava katana lands, as pixel art at the grain of the slash: a four-point star laid
 * along the cut that hollows into its tips, a hairline flare that breaks from the middle, a
 * broken shock ring, sparks thrown along the cut, lava drops that fall and cool, rising embers
 * and lumpy smoke. A crit or a brand crosses the star. Under it a smooth heat bloom is the only
 * soft light.
 *
 * <p>Painted on a 64 by 64 grid every 20 ms; mirrors {@code paintHit} in
 * {@code build/work/weapon-vfx-craft/preview/fx.html}. The local player's own hits in first
 * person are drawn in the hand pass, over the cut that landed them and under the arm.
 */
public final class LavaHitBurst {
    private static final int SIZE = 64, C = 32, MAX = 24;
    private static final float LIFE_MS = 1700;
    private static final List<LavaHitBurst> ACTIVE = new ArrayList<>();
    private static final PixelGrid STAR = new PixelGrid(SIZE, SIZE);

    private final Vec3 origin;
    private final double start;
    private final float scale;
    private final Vector3f cut;
    private final int seed;
    private final boolean own, cross;
    private final List<PixelGrid.Bit> sparks = new ArrayList<>(), drops = new ArrayList<>(),
            embers = new ArrayList<>(), smoke = new ArrayList<>();
    private boolean thrown;
    @Nullable private PixelCanvas canvas;

    /** {@code cut}: unit world direction the blade was travelling, roughly in the view plane. */
    private LavaHitBurst(Vec3 origin, double start, float scale, Vector3f cut, long seed, boolean own, boolean cross) {
        this.origin = origin;
        this.start = start;
        this.scale = scale;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.own = own;
        this.cross = cross;
    }

    /**
     * {@code own}: landed by the local player, so it may be drawn in the hand pass.
     * {@code cross}: a crit or a brand, which crosses the star.
     */
    public static void spawn(Vec3 origin, double nowMs, float scale, Vector3f cut, long seed, boolean own,
            boolean cross) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new LavaHitBurst(origin, nowMs, scale, cut, seed, own, cross));
    }

    public static void clear() {
        ACTIVE.forEach(LavaHitBurst::close);
        ACTIVE.clear();
    }

    private void close() {
        if (canvas != null) canvas.release();
        canvas = null;
    }

    /**
     * Draws the bursts in world space; the pose must hold the view rotation only.
     * {@code ownInHand}: the local player's bursts are being drawn in the hand pass instead.
     */
    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        ACTIVE.removeIf(burst -> {
            boolean done = nowMs - burst.start > LIFE_MS;
            if (done) burst.close();
            return done;
        });
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Predicate<LavaHitBurst> which = burst -> !(ownInHand && burst.own);
        // Light first, under the pixels.
        drawLight(m, buffers, eye, new Matrix3f(), right, up, nowMs, false, which);
        buffers.endBatch(SoftFx.Sprite.GLOW.add(false));
        drawPixels(m, buffers, eye, new Matrix3f(), right, up, nowMs, which);
        for (LavaHitBurst burst : ACTIVE) {
            if (burst.canvas != null) buffers.endBatch(burst.canvas.type());
        }
    }

    /**
     * Draws the local player's bursts in the hand pass. Positions go into camera space (x right,
     * y up, -z ahead) and are spread by {@code fovScale}, the hand projection's tangent over the
     * world's, so each burst lands on the same pixels as its target.
     */
    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs,
            float fovScale) {
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f back = new Vector3f(camera.getLookVector()).negate();
        // Rows: right, up, back. The projection correction scales the drawing, sizes included.
        Matrix3f toCamera = new Matrix3f(right.x, up.x, back.x, right.y, up.y, back.y, right.z, up.z, back.z);
        pose.pushPose();
        pose.scale(fovScale, fovScale, 1);
        Matrix4f m = pose.last().pose();
        Vector3f x = new Vector3f(1, 0, 0), y = new Vector3f(0, 1, 0);
        drawLight(m, buffers, camera.getPosition(), toCamera, x, y, nowMs, true, burst -> burst.own);
        drawPixels(m, buffers, camera.getPosition(), toCamera, x, y, nowMs, burst -> burst.own);
        pose.popPose();
    }

    private static void drawLight(Matrix4f m, MultiBufferSource buffers, Vec3 eye, Matrix3f map, Vector3f right,
            Vector3f up, double nowMs, boolean top, Predicate<LavaHitBurst> which) {
        for (LavaHitBurst burst : ACTIVE) {
            float age = (float) (nowMs - burst.start);
            // Kept small and short: three cuts land in quick succession and must not strobe the screen.
            if (age < 0 || age >= 200 || !which.test(burst)) continue;
            Vector3f c = burst.at(eye, map);
            var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add(top));
            float q = age / 200;
            SoftFx.billboard(glow, m, c, right, up, burst.scale * (0.5f + 0.35f * (float) easeOut(q)), 0, 0xFF7A26,
                    0.4f * (1 - q) * (1 - q));
            if (age < 90) {
                float k = age / 90;
                SoftFx.billboard(glow, m, c, right, up, burst.scale * (0.22f + 0.14f * (float) easeOut(k)), 0,
                        0xFFE6BC, 0.5f * (float) Math.pow(1 - k, 1.5));
            }
        }
    }

    private static void drawPixels(Matrix4f m, MultiBufferSource buffers, Vec3 eye, Matrix3f map, Vector3f right,
            Vector3f up, double nowMs, Predicate<LavaHitBurst> which) {
        for (LavaHitBurst burst : ACTIVE) {
            float age = (float) (nowMs - burst.start);
            if (age < 0 || !which.test(burst)) continue;
            if (burst.canvas == null) burst.canvas = PixelCanvas.obtain(SIZE, SIZE);
            int frame = (int) Math.floor(age / 20) * 20;
            if (frame != burst.canvas.frame) {
                // The cut as it crosses the screen, x right and y up.
                Vector3f onScreen = new Vector3f(burst.cut).mul(map);
                double cx = onScreen.dot(right), cy = onScreen.dot(up), len = Math.hypot(cx, cy);
                if (len < 1.0E-4) {
                    cx = -0.8;
                    cy = -0.6;
                } else {
                    cx /= len;
                    cy /= len;
                }
                burst.canvas.frame = frame;
                burst.paint(burst.canvas.grid, frame, cx, cy);
                burst.canvas.upload();
            }
            burst.canvas.billboard(buffers, m, burst.at(eye, map), right, up);
        }
    }

    private Vector3f at(Vec3 eye, Matrix3f map) {
        return new Vector3f((float) (origin.x - eye.x), (float) (origin.y - eye.y), (float) (origin.z - eye.z))
                .mul(map);
    }

    private static double x(double v) {
        return C + v;
    }

    private static double y(double v) {
        return C - v;
    }

    /** Throws the pieces once, along the cut as it first showed on screen. */
    private void throwBits(double cx, double cy) {
        if (thrown) return;
        thrown = true;
        int[] n = {0};
        DoubleSupplier r = () -> h32(seed, n[0]++, 77);
        for (int i = 0; i < Math.round(14 * scale); i++) {
            double sp = (5 + 8 * r.getAsDouble()) * (0.8 + 0.2 * scale);
            double[] j = disc(r, 0.75);
            double vx = cx * 0.85 + j[0], vy = cy * 0.85 + j[1], l = len(vx, vy);
            double life = 200 + 180 * r.getAsDouble();
            sparks.add(new PixelGrid.Bit(vx / l * sp, vy / l * sp, life, 6.5, 11, r.getAsDouble() * 25, 0));
        }
        for (int i = 0; i < Math.round(6 * scale); i++) {
            double sp = 2 + 3 * r.getAsDouble();
            double[] j = disc(r, 0.9);
            double vx = cx * 0.6 + j[0], vy = cy * 0.6 + j[1] + 0.55, l = len(vx, vy);
            double life = 520 + 300 * r.getAsDouble(), delay = 10 + r.getAsDouble() * 30;
            drops.add(new PixelGrid.Bit(vx / l * sp, vy / l * sp, life, 1.8, 15, delay, r.getAsDouble() > 0.5 ? 1 : 0));
        }
        for (int i = 0; i < Math.round(5 * scale); i++) {
            double[] j = disc(r, 0.7);
            double vy = j[1] + 0.5 + 0.4 * r.getAsDouble(), life = 900 + 500 * r.getAsDouble();
            double delay = 60 + r.getAsDouble() * 140;
            embers.add(new PixelGrid.Bit(j[0], vy, life, 1.4, -0.5, delay, r.getAsDouble() * 6));
        }
        for (int i = 0; i < 3; i++) {
            double[] j = disc(r, 0.25);
            double life = 650 + 250 * r.getAsDouble();
            smoke.add(new PixelGrid.Bit(j[0], j[1] + 0.45, life, 2.2, -0.3, 70 + 40 * i,
                    (4 + 2 * r.getAsDouble()) * scale));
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

    /** Paints frame {@code t}; {@code (cx, cy)} is the cut on screen, x right and y up. */
    private void paint(PixelGrid g, int t, double cx, double cy) {
        throwBits(cx, cy);
        g.clear();
        double k = scale * (cross ? 1.25 : 1);
        // Impact star: long along the cut and short across it; hollows from the middle into its tips.
        if (t < 120) {
            double q = t / 120.0, grow = 1 + 0.18 * easeOut(q), thin = 1 - 0.75 * q;
            double hole = q < 0.35 ? -1 : (q - 0.35) / 0.65 * 0.9, heat = q * 4;
            List<double[]> stars = new ArrayList<>();
            stars.add(new double[] {cx, cy, 15 * k * grow, 5.5 * k * thin});
            stars.add(new double[] {-cy, cx, 7 * k * grow, 2.6 * k * thin});
            if (cross) {
                stars.add(new double[] {(cx - cy) * 0.7071, (cx + cy) * 0.7071, 9 * k * grow, 3 * k * thin});
                stars.add(new double[] {(cx + cy) * 0.7071, (cy - cx) * 0.7071, 9 * k * grow, 3 * k * thin});
            }
            STAR.clear();
            for (int yy = -C; yy < C; yy++) {
                for (int xx = -C; xx < C; xx++) {
                    double m = 9;
                    for (double[] s : stars) m = Math.min(m, astroid(xx + 0.5, yy + 0.5, s[0], s[1], s[2], s[3]));
                    if (m > 1 || m < hole) continue;
                    int base = m < 0.3 ? 0 : m < 0.55 ? 1 : m < 0.8 ? 3 : 5;
                    STAR.set(x(xx), y(yy) - 1, Math.min(7, (int) Math.round(base + heat)));
                }
            }
            g.rimmed(STAR, q < 0.5 ? 9 : 8);
        }
        // Flare: a hairline that runs out past the star and breaks from the middle.
        if (t < 160) {
            double q = t / 160.0, l = (9 + 17 * easeOut(Math.min(1, t / 60.0))) * k;
            double gap = q < 0.25 ? 0 : (q - 0.25) / 0.75;
            flare(g, cx, cy, l, q, gap, t);
            if (cross) flare(g, -cy, cx, l, q, gap, t);
        }
        // Shock: a broken oval ring wider across the cut, thick at first, then crumbling.
        if (t >= 20 && t < 280) {
            double q = (t - 20) / 260.0, r = (5 + 14 * easeOut(q)) * scale, keep = 1 - clamp((q - 0.25) / 0.75);
            int w = q < 0.35 ? 2 : 1, c = (int) Math.round(2 + q * 6);
            double offset = h32(seed, 5);
            for (int i = 0; i < Math.ceil(r * 9); i++) {
                double an = i / (r * 9) * 6.2832, dash = (an / 6.2832 * 11 + offset) % 1;
                if (dash > 0.72) continue;
                double ca = Math.cos(an), sa = Math.sin(an);
                double ex = cx * ca * 0.8 - cy * sa * 1.15, ey = cy * ca * 0.8 + cx * sa * 1.15;
                for (int d = 0; d < w; d++) {
                    double px = x(ex * (r + d)), py = y(ey * (r + d)) - 1;
                    if (lump(px, py, seed + 3, keep * 1.05)) g.set(px, py, c + d);
                }
            }
        }
        // Sparks: short pixel streaks along their travel.
        for (PixelGrid.Bit s : sparks) {
            double ms = t - s.delay();
            if (ms <= 0 || ms > s.life()) continue;
            double f = ms / s.life(), px = s.x(ms), py = s.y(ms), vx = s.velX(ms), vy = s.velY(ms);
            double sp = Math.hypot(vx, vy);
            if (sp == 0) sp = 1;
            double l = Math.max(1, Math.min(5, sp * 0.45)), tx = px - vx / sp * l, ty = py - vy / sp * l;
            PixelGrid.line(x(px), y(py), x(tx), y(ty),
                    (gx, gy, a) -> g.set(gx, gy, Math.min(9, (int) Math.round(f * 6 + a * 3))));
        }
        // Drops: fat hot pixels with a cooling tail, falling.
        for (PixelGrid.Bit d : drops) {
            double ms = t - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life(), dx = d.x(ms), dy = d.y(ms), vx = d.velX(ms), vy = d.velY(ms);
            int c = (int) Math.round(1 + f * 7);
            g.set(x(dx), y(dy), c);
            if (d.extra() > 0 && f < 0.6) {
                g.set(x(dx) + 1, y(dy), c + 1);
                g.set(x(dx), y(dy) + 1, c + 1);
            }
            double sp = Math.hypot(vx, vy);
            if (sp > 1) g.set(x(dx - vx / sp * 1.5), y(dy - vy / sp * 1.5), Math.min(9, c + 2));
        }
        // Embers: single pixels that rise and flicker.
        for (PixelGrid.Bit e : embers) {
            double ms = t - e.delay();
            if (ms <= 0 || ms > e.life()) continue;
            double f = ms / e.life();
            int flicker = Math.sin(ms * 0.045 + e.extra()) > 0 ? 0 : 1;
            g.set(x(e.x(ms) + Math.sin(ms / 160 + e.extra()) * 1.5), y(e.y(ms)),
                    Math.min(9, (int) Math.round(3 + f * 5 + flicker)));
        }
        // Smoke: lumpy puffs behind everything, crumbling away.
        for (PixelGrid.Bit p : smoke) {
            double ms = t - p.delay();
            if (ms <= 0 || ms > p.life()) continue;
            double f = ms / p.life(), r = p.extra() * (1 + 1.2 * easeOut(f));
            double keep = 0.6 * Math.min(1, f / 0.12) * (1 - f * f), px = p.x(ms), py = p.y(ms);
            int rise = (int) Math.floor(ms / 60);
            for (int yy = -(int) Math.ceil(r); yy <= r; yy++) {
                for (int xx = -(int) Math.ceil(r); xx <= r; xx++) {
                    double d = Math.hypot(xx, yy) / r;
                    if (d > 1) continue;
                    double gx = x(px + xx), gy = y(py + yy);
                    if (lump(gx, gy - rise, seed + 11, keep * (1 - d * d * 0.7))) {
                        g.under(gx, gy, f < 0.35 ? PixelGrid.SMOKE : PixelGrid.ASH);
                    }
                }
            }
        }
    }

    private static void flare(PixelGrid g, double ux, double uy, double l, double q, double gap, int t) {
        PixelGrid.line(-ux * l, -uy * l, ux * l, uy * l, (px, py, s) -> {
            double m = Math.abs(s - 0.5) * 2;
            if (m < gap || m > 1 - q * 0.25) return;
            g.set(x(px), y(py) - 1, (int) Math.round(m * 2 + q * 5));
            if (t < 40) g.set(x(px) + Math.round(-uy), y(py) - 1 - Math.round(ux), (int) Math.round(2 + m * 3));
        });
    }
}
