package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.astroid;
import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelGrid.easeOut;
import static com.stardew.craft.client.weapon.glow.PixelGrid.lump;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A molten brand going off when the reverb closes, as pixel art. The brand first draws in to a
 * dark knot while sparks are sucked into it, then bursts: a white star over a ragged fireball
 * that hollows from the middle into a crumbling ring of fire, lightning cracks thrown out (more
 * of them the hotter the brand), chunks of molten rock flung and falling, and lumpy smoke. On
 * the ground it leaves a char blot with glowing cracks. Smooth blooms under it are the light.
 *
 * <p>Mirrors {@code paintDet} and {@code paintScorch} in
 * {@code build/work/weapon-vfx-craft/preview/fx.html}.
 */
public final class LavaDetonation {
    /** The dark knot before it opens. */
    public static final float GATHER_MS = 45;
    private static final float SCORCH_MS = 1600, LIFE_MS = GATHER_MS + SCORCH_MS;
    private static final int SIZE = 64, C = 32, SCORCH = 32, SC = 16;
    private static final List<LavaDetonation> ACTIVE = new ArrayList<>();
    private static final PixelGrid LAYER = new PixelGrid(SIZE, SIZE);

    private final Vec3 center;
    private final double ground, start;
    private final int heat, seed;
    private final List<PixelGrid.Bit> chunks = new ArrayList<>(), smoke = new ArrayList<>();
    @Nullable private PixelCanvas canvas, scorch;

    private LavaDetonation(Vec3 center, double ground, double start, int heat, long seed) {
        this.center = center;
        this.ground = ground;
        this.start = start;
        this.heat = Math.max(0, heat);
        this.seed = (int) (seed ^ seed >>> 32);
        int[] n = {0};
        DoubleSupplier r = () -> h32(this.seed, n[0]++, 91);
        for (int i = 0; i < 10 + this.heat; i++) {
            double an = r.getAsDouble() * 6.2832, sp = 5 + 6 * r.getAsDouble();
            double life = 450 + 300 * r.getAsDouble(), delay = r.getAsDouble() * 30;
            chunks.add(new PixelGrid.Bit(Math.cos(an) * sp, Math.sin(an) * sp + 2, life, 3, 16, delay,
                    r.getAsDouble() > 0.45 ? 1 : 0));
        }
        for (int i = 0; i < 4; i++) {
            double an = r.getAsDouble() * 6.2832, life = 800 + 300 * r.getAsDouble();
            smoke.add(new PixelGrid.Bit(Math.cos(an) * 1.2, Math.sin(an) * 0.6 + 0.8, life, 2, -0.4, 110 + 35 * i,
                    5 + 2 * r.getAsDouble()));
        }
    }

    /** {@code heat}: the brand's heat when it went off; {@code ground}: the y of the floor under it. */
    public static void spawn(Vec3 center, double ground, double startMs, int heat, long seed) {
        if (ACTIVE.size() >= 16) ACTIVE.removeFirst().close();
        ACTIVE.add(new LavaDetonation(center, ground, startMs, heat, seed));
    }

    public static void clear() {
        ACTIVE.forEach(LavaDetonation::close);
        ACTIVE.clear();
    }

    private void close() {
        if (canvas != null) canvas.release();
        if (scorch != null) scorch.release();
        canvas = scorch = null;
    }

    /** World pass; the pose holds the view rotation only. */
    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs) {
        ACTIVE.removeIf(blast -> {
            boolean done = nowMs - blast.start > LIFE_MS;
            if (done) blast.close();
            return done;
        });
        if (ACTIVE.isEmpty()) return;
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m = pose.last().pose();
        for (LavaDetonation blast : ACTIVE) {
            float age = (float) (nowMs - blast.start);
            if (age >= 0) blast.drawLight(buffers, m, eye, right, up, age);
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add(false));
        for (LavaDetonation blast : ACTIVE) {
            float age = (float) (nowMs - blast.start);
            if (age < 0) continue;
            blast.drawPixels(buffers, m, eye, right, up, age);
            if (blast.scorch != null) buffers.endBatch(blast.scorch.type());
            if (blast.canvas != null) buffers.endBatch(blast.canvas.type());
        }
    }

    private static Vector3f at(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    private boolean grounded() {
        return Math.abs(center.y - ground) < 3;
    }

    private void drawLight(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, float age) {
        float a = age - GATHER_MS;
        if (a < 0 || a >= 700) return;
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        Vector3f c = at(center, eye);
        if (a < 90) {
            SoftFx.billboard(glow, m, c, right, up, 0.4f, 0, 0xFFE6BC, 0.5f * (float) Math.pow(1 - a / 90, 1.5));
        }
        if (a < 280) {
            float q = a / 280;
            SoftFx.billboard(glow, m, c, right, up, 0.7f + 0.5f * (float) easeOut(q), 0, 0xFF7A26,
                    0.45f * (1 - q) * (1 - q));
        }
        // The scorch keeps a faint warmth on the floor while its cracks glow.
        if (grounded()) {
            float q = a / 700;
            Vector3f g = at(new Vec3(center.x, ground + 0.03, center.z), eye);
            SoftFx.quad(glow, m, g, new Vector3f(0.7f, 0, 0), new Vector3f(0, 0, 0.7f), 0xE0441A, 0.3f * (1 - q));
        }
    }

    private void drawPixels(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, float age) {
        int frame = (int) Math.floor(age / 20) * 20;
        float a = age - GATHER_MS;
        if (a > 0 && grounded()) {
            if (scorch == null) scorch = PixelCanvas.obtain(SCORCH, SCORCH);
            int scorchFrame = (int) Math.floor(a / 20) * 20;
            if (scorchFrame != scorch.frame) {
                scorch.frame = scorchFrame;
                paintScorch(scorch.grid, scorchFrame);
                scorch.upload();
            }
            float half = SCORCH / PixelCanvas.TEXELS_PER_BLOCK / 2;
            Vector3f g = at(new Vec3(center.x, ground + 0.02, center.z), eye);
            scorch.quad(buffers, m, g, new Vector3f(half, 0, 0), new Vector3f(0, 0, half), 1);
        }
        if (age > GATHER_MS + 1100) return;
        if (canvas == null) canvas = PixelCanvas.obtain(SIZE, SIZE);
        if (frame != canvas.frame) {
            canvas.frame = frame;
            paint(canvas.grid, frame);
            canvas.upload();
        }
        canvas.billboard(buffers, m, at(center, eye), right, up);
    }

    private static double x(double v) {
        return C + v;
    }

    private static double y(double v) {
        return C - v;
    }

    private void paint(PixelGrid g, int t) {
        g.clear();
        // Gather: a dark knot that tightens while sparks are sucked in.
        if (t < GATHER_MS) {
            double q = t / GATHER_MS, r = 5.5 - 2.5 * q;
            LAYER.clear();
            for (int yy = -7; yy <= 7; yy++) {
                for (int xx = -7; xx <= 7; xx++) {
                    double d = Math.hypot(xx + 0.5, yy + 0.5);
                    double rr = r * (0.75 + 0.4 * vnoise((float) (Math.atan2(yy, xx) * 2), t / 20f, seed));
                    if (d < rr * 0.4) LAYER.set(x(xx), y(yy), q < 0.5 ? 7 : 5);
                    else if (d < rr) LAYER.set(x(xx), y(yy), PixelGrid.CHAR);
                }
            }
            g.rimmed(LAYER, 9);
            for (int i = 0; i < 7; i++) {
                double an = h32(seed, i, 4) * 6.2832, r1 = 16 - 12 * q, r0 = r1 + 3 + 2 * h32(seed, i, 5);
                PixelGrid.line(Math.cos(an) * r0, Math.sin(an) * r0, Math.cos(an) * r1, Math.sin(an) * r1,
                        (px, py, s) -> g.set(x(px), y(py), (int) Math.round(5 - s * 3)));
            }
            return;
        }
        double a = t - GATHER_MS, base = h32(seed, 1) * 6.2832, hot = Math.min(1, heat / 8.0);
        // Fireball: a ragged disc that hollows from the middle into a crumbling ring of fire.
        if (a < 220) {
            double q = a / 220, r = (7 + 9 * easeOut(Math.min(1, a / 120))) * (0.9 + 0.2 * hot);
            double hole = a < 40 ? -1 : (a - 40) / 180 * r * 1.05;
            LAYER.clear();
            for (int yy = -C; yy < C; yy++) {
                for (int xx = -C; xx < C; xx++) {
                    double an = Math.atan2(yy, xx), d = Math.hypot(xx + 0.5, yy + 0.5);
                    double rr = r * (0.78 + 0.4 * vnoise((float) (an * 3 + 7), (float) (a / 60), seed));
                    double ho = hole * (0.8 + 0.4 * vnoise((float) (an * 3), (float) (a / 50), seed + 2));
                    if (d > rr || d < ho) continue;
                    if (q > 0.45 && !lump(x(xx), y(yy), seed + 6, 1.25 - q)) continue;
                    LAYER.set(x(xx), y(yy),
                            Math.min(8, (int) Math.round(clamp(a / 60) * 1.5 + Math.pow(d / rr, 1.5) * 4.5 + q * 4)));
                }
            }
            g.rimmed(LAYER, a < 110 ? 9 : PixelGrid.CHAR);
        }
        // Star: the white flash on the first frames.
        if (a < 90) {
            double q = a / 90, ux = Math.cos(base), uy = Math.sin(base), w = 1 - q;
            for (int yy = -C; yy < C; yy++) {
                for (int xx = -C; xx < C; xx++) {
                    double m = Math.min(astroid(xx + 0.5, yy + 0.5, ux, uy, 22 * (0.9 + 0.2 * q), 5 * w + 0.6),
                            astroid(xx + 0.5, yy + 0.5, -uy, ux, 14 * (0.9 + 0.2 * q), 4 * w + 0.6));
                    if (m <= 1) g.set(x(xx), y(yy), (int) Math.round((m < 0.35 ? 0 : 1) + q * 2));
                }
            }
        }
        // Cracks of lightning thrown out, letting go of the middle as they cool.
        if (a < 280) {
            int n = Math.min(8, 4 + heat / 2);
            double q = a / 280;
            for (int i = 0; i < n; i++) {
                double an = base + 0.4 + 6.2832 * i / n + (h32(seed, i, 2) - 0.5) * 0.5;
                double r1 = (12 + 8 * h32(seed, i, 3)) * easeOut(Math.min(1, a / 90)), r0 = Math.max(2, (a - 50) / 230 * r1);
                PixelGrid.crack(an, r0, r1, seed + i * 13,
                        (px, py, s) -> g.set(x(px), y(py), Math.min(9, (int) Math.round(1 + s * 2 + q * 6))));
            }
        }
        // Chunks of molten rock flung out and falling.
        for (PixelGrid.Bit c : chunks) {
            double ms = a - c.delay();
            if (ms <= 0 || ms > c.life()) continue;
            double f = ms / c.life(), px = x(c.x(ms)), py = y(c.y(ms));
            int k = (int) Math.round(2 + f * 7);
            g.set(px, py, k);
            if (c.extra() > 0 && f < 0.55) {
                g.set(px + 1, py, k);
                g.set(px, py + 1, k + 1);
                g.set(px + 1, py + 1, k + 1);
            }
        }
        // Smoke: lumpy and rising, under everything.
        for (PixelGrid.Bit p : smoke) {
            double ms = a - p.delay();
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

    /** The char blot on the floor, {@code t} ms after the burst. */
    private void paintScorch(PixelGrid g, int t) {
        g.clear();
        double keep = t < 100 ? 0.4 + t / 100.0 * 0.75 : 1.15 * clamp(1 - (t - 700) / (SCORCH_MS - 700));
        if (keep <= 0) return;
        // Glowing cracks while it is hot.
        if (t < 900) {
            double q = t / 900.0;
            for (int i = 0; i < 5; i++) {
                double an = h32(seed, i, 8) * 6.2832;
                PixelGrid.crack(an, 1, 7 + 4 * h32(seed, i, 9), seed + i * 7, (px, py, s) -> {
                    if (s > 1 - q * 0.7 || !lump(SC + px, SC - py, seed + 1, keep + 0.3)) return;
                    g.set(SC + px, SC - py, Math.min(9, (int) Math.round(4 + s * 2 + q * 4)));
                });
            }
        }
        // Char blot with a ragged lumpy edge.
        for (int yy = 0; yy < SCORCH; yy++) {
            for (int xx = 0; xx < SCORCH; xx++) {
                double dx = xx + 0.5 - SC, dy = yy + 0.5 - SC, d = Math.hypot(dx, dy);
                double r = 10 * (0.75 + 0.45 * vnoise((float) (Math.atan2(dy, dx) * 2.5 + 5), 0, seed));
                if (d > r) continue;
                double k = 1 - d / r;
                if (!lump(xx, yy, seed + 2, keep * (0.25 + 1.1 * k))) continue;
                g.set(xx, yy, k > 0.45 ? PixelGrid.CHAR : k > 0.2 ? PixelGrid.SMOKE : PixelGrid.ASH);
            }
        }
    }
}
