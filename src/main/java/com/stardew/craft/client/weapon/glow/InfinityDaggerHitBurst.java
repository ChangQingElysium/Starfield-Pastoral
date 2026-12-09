package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.InfinityDaggerPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the infinity dagger lands, "an opening": the space at the target is cut, pulled apart and
 * closed again, in one-pixel lines and empty space rather than blocks of colour.
 *
 * <p>Cut (0-40 ms): a one-pixel white line runs along the blow, a white needle flashes across its
 * middle. Open (30-180 ms): the line parts into a narrow mouth pinned at both ends, the upper lip
 * white-hot to cream, the lower lilac to dark violet, a short core of deep space with a cold star
 * in it between them, a cream and a lilac chip thrown off the ends. Close (180-280 ms): the lips slide
 * back into one cream line, which shrinks to a point and pops four chips that blink out. {@code big}
 * (the last stab of the skill, the backstab's stab) cuts a second seam across the first, a "+", and
 * leaves the joined lines gold; {@code lite} (the skill's early stabs) only cuts and closes.
 *
 * <p>Mirrors {@code paintIDaggerHit} and {@code idaggerHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/idagger_paint.js}.
 */
public final class InfinityDaggerHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<InfinityDaggerHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big, lite;

    private InfinityDaggerHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big,
            boolean lite) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32) & 0xFFFF;
        this.crit = crit || big;
        this.big = big;
        this.lite = lite && !big;
    }

    /** {@code big}: a skill's finishing stab; {@code lite}: an early stab of the singularity stab. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big,
            boolean lite) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new InfinityDaggerHitBurst(origin, nowMs, cut, seed, own, crit, big, lite));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs,
            boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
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
        return lite ? 160 : big ? 560 : 450;
    }

    @Override
    int[] palette() {
        return InfinityDaggerPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = big ? 1.35f : crit ? 1.15f : 1;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 60) SoftFx.billboard(out, m, at, right, up, 0.3f * k, 0, 0xFFFFFF, (float) Math.exp(-age / 22));
        if (age < 260) SoftFx.billboard(out, m, at, right, up, (float) (0.45 + 0.25 * easeOut(age / 180.0)) * k, 0, 0xB084EC,
                0.3f * (float) Math.exp(-age / 110));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double easeOut(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l;
        int H = lite ? 7 : big ? 13 : crit ? 12 : 11;
        seam(g, t, ux, uy, H, 0, seed, lite, big, big ? 60 : 0);
        if (big) seam(g, t, -uy, ux, Math.round(H * 0.8f), 40, seed + 11, false, true, 30);
    }

    /** A chip thrown off one end of the seam ({@code end} -1 or 1), in colour {@code c}. */
    private record Chip(int end, PixelGrid.Bit bit, int c) {}

    private static void seam(PixelGrid g, int t, double ux, double uy, int H, int born, int seed, boolean lite, boolean gold,
            int hold) {
        double px = -uy, py = ux;
        int tt = t - born;
        if (tt < 0) return;
        // The seam's bits, in the order the preview draws them.
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 71);
        List<Chip> chips = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            int side = i != 0 ? 1 : -1;
            double vx = side * (3 + 2 * r.getAsDouble()), vy = (r.getAsDouble() - 0.5) * 2, life = 260 + 160 * r.getAsDouble();
            double delay = 30 + 20 * r.getAsDouble();
            chips.add(new Chip(side, new PixelGrid.Bit(vx, vy, life, 3, 0.8, delay, 0), i != 0 ? 2 : 1));
        }
        List<PixelGrid.Bit> pops = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            double an = (i + 0.5) / 4 * 6.2832 + (r.getAsDouble() - 0.5) * 0.5;
            double life = 120 + 80 * r.getAsDouble();
            pops.add(new PixelGrid.Bit(Math.cos(an) * 3, Math.sin(an) * 3, life, 4, 0.3, 0, r.getAsDouble() * 9));
        }
        java.util.function.BiConsumer<double[], Integer> put = (uv, c) -> g.set(x(ux * uv[0] + px * uv[1]), y(uy * uv[0] + py * uv[1]) - 1, c);
        int split0 = 30, merge0 = (lite ? 60 : 160) + hold, merge1 = merge0 + 40, end = merge1 + (lite ? 40 : 80);
        // Cut
        if (tt < 40) {
            double d = easeOut(tt / 30.0);
            for (int u = -H; u <= -H + 2 * H * d; u++) put.accept(new double[] {u, 0}, 0);
            long P = Math.round((lite ? 4 : 8) * (1 - tt / 40.0)) + 1;
            for (long v = -P; v <= P; v++) {
                double f = Math.abs(v) / (double) P;
                put.accept(new double[] {0, v}, f < 0.35 ? 0 : f < 0.7 ? 1 : 2);
            }
        }
        // Open, then close
        if (tt >= 40 && tt < end) {
            double open = lite ? 0 : tt < merge0 ? easeOut((tt - split0) / 50.0) : 1 - easeOut((tt - merge0) / (double) (merge1 - merge0));
            long gap = Math.round(3 * open);
            double shrink = clamp((tt - merge1) / (double) (end - merge1));
            long L = Math.round(H * (1 - shrink * shrink));
            if (gap < 1) {
                for (long u = -L; u <= L; u++) put.accept(new double[] {u, 0}, gold && tt >= merge1 ? 4 : L < 2 ? 0 : 1);
            } else {
                for (int u = -H; u <= H; u++) {
                    double f = Math.abs(u) / (double) H, v = 3.4 * open * (1 - f * f);
                    put.accept(new double[] {u, Math.round(v)}, f < 0.5 && tt < 110 ? 0 : 1);
                    put.accept(new double[] {u, -Math.round(v * 0.8)}, f > 0.8 ? 5 : 2);
                }
                long C = Math.round(H * 0.35 * open);
                for (long u = -C; u <= C; u++) put.accept(new double[] {u, 0}, 7);
                if (Math.sin(tt / 30.0 + seed) > -0.4) put.accept(new double[] {Math.round((h32(1, 8, seed) - 0.5) * C), 0}, 3);
            }
            if (!lite) {
                for (Chip c : chips) {
                    double ms = tt - c.bit().delay();
                    if (ms <= 0 || ms > c.bit().life()) continue;
                    double f = ms / c.bit().life();
                    if (f > 0.6 && (tt / 40) % 2 != 0) continue;
                    put.accept(new double[] {c.end() * H + c.bit().x(ms), c.bit().y(ms)}, f > 0.5 && c.c() == 1 ? 2 : c.c());
                }
            }
        }
        // The pop
        if (!lite && tt >= end) {
            int ms = tt - end;
            if (ms < 30) put.accept(new double[] {0, 0}, 0);
            for (PixelGrid.Bit p : pops) {
                if (ms > p.life()) continue;
                if (Math.sin(ms / 25.0 + p.extra()) < -0.3) continue;
                g.set(x(p.x(ms)), y(p.y(ms)) - 1, ms < 50 ? 0 : ms < 100 ? 1 : 2);
            }
        }
    }
}
