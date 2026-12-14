package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.TridentPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the broken trident lands, in the language of its trails. A thrust (the tine lines already
 * carried the tines in): two tine points show in their holes, flash white and go aqua, the broken
 * tine leaves a rust print; each hole spurts a thin jet back and out that breaks into falling drops;
 * a few rust flecks chip off and fall last. A swing rakes three one-texel lanes across the target in
 * one stroke, the broken middle one half as long and dashed, then each lane breaks into a row of
 * falling drops and the head flings a few more. Crits spurt more and chip more rust; the last stab of
 * the fish catch and the reel spurt further.
 *
 * <p>Mirrors {@code paintTridentHit} and {@code tridentHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/trident_paint.js}.
 */
public final class TridentHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<TridentHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big, stab;

    private TridentHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big,
            boolean stab) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
        this.stab = stab;
    }

    /**
     * {@code cut}: unit world direction the blow crossed the view; {@code big}: the fish catch's last
     * stab or the reel; {@code stab}: a thrust rather than a swing.
     */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big,
            boolean stab) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new TridentHitBurst(origin, nowMs, cut, seed, own, crit, big, stab));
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
        return 640;
    }

    @Override
    int[] palette() {
        return TridentPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        if (age >= 60) return;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        SoftFx.billboard(out, m, at, right, up, 0.26f * (crit ? 1.2f : 1), 0, 0xCDF4E6, 0.45f * (float) Math.exp(-age / 22));
    }

    private static double eo3(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double k = big ? 1.3 : crit ? 1.15 : 1;
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        if (stab) {
            // The tine holes
            for (int j = -1; j <= 1; j++) {
                double hx = nx * j * 3, hy = ny * j * 3;
                if (j == 0) {
                    if (t < 150) g.set(x(hx), y(hy), t < 40 ? 6 : 7);
                    continue;
                }
                if (t < (crit ? 200 : 160)) {
                    g.set(x(hx), y(hy), t < 40 ? 0 : t < 100 ? 1 : 3);
                    if (t < 60) g.set(x(-ux + hx), y(-uy + hy), t < 20 ? 1 : 2);
                }
            }
            // Jets: back against the cut, out to each side, a little up
            int nj = (crit ? 3 : 2) + (big ? 1 : 0);
            for (int j = -1; j <= 1; j += 2) {
                for (int i = 0; i < nj; i++) {
                    int sd = seed * 7;
                    double born = 10 + 14 * i + 10 * h32(i, j + 5, sd + 1), ms = t - born;
                    double life = (240 + 120 * h32(i, j + 5, sd + 2)) * (big ? 1.25 : 1);
                    if (ms <= 0 || ms > life) continue;
                    double sp = (2.6 + 1.6 * h32(i, j + 5, sd + 3)) * (big ? 1.35 : 1);
                    double dx = -ux * 0.55 + nx * j * 0.85, dy = -uy * 0.55 + ny * j * 0.85 + 0.35, dl = Math.hypot(dx, dy);
                    PixelGrid.Bit b = new PixelGrid.Bit(dx / dl * sp, dy / dl * sp + 0.8, life, 1.6, 14, 0, 0);
                    double x0 = nx * j * 3, y0 = ny * j * 3, f = ms / life;
                    if (f < 0.4) {
                        // The first half still hangs together as a line
                        for (int back : new int[] {8, 16}) {
                            double bm = Math.max(0, ms - back);
                            g.set(x(x0 + b.x(bm)), y(y0 + b.y(bm)), back < 10 ? 2 : 3);
                        }
                    }
                    g.set(x(x0 + b.x(ms)), y(y0 + b.y(ms)), f < 0.25 ? 0 : f < 0.6 ? 1 : f < 0.85 ? 2 : 4);
                }
            }
        } else {
            double L = 9 * k, sweep = eo3(t / 30.0);
            for (int j = -1; j <= 1; j++) {
                double off = j * 3;
                boolean broken = j == 0;
                for (double s = -L; s <= -L + 2 * L * sweep; s += 0.5) {
                    if (broken && s > 0) break;
                    if (broken && (int) Math.floor(s) % 4 == 1) continue; // the broken lane skips
                    int id = (int) Math.floor(s + L), cell = Math.floorDiv(id, 3);
                    double px = ux * s + nx * off, py = uy * s + ny * off;
                    if (t < 60) {
                        g.set(x(px), y(py), Math.min(5, (s > -L + 2 * L * sweep - 1.5 ? 0 : 1) + (broken ? 1 : 0) + (t >= 40 ? 1 : 0)));
                        continue;
                    }
                    // Each lane breaks into drops: one in three stays and falls
                    if (Math.floorMod(id, 3) != 1) continue;
                    double q = (t - 60) / (160 + 60 * h32(cell, j + 3, seed));
                    if (q >= 1) continue;
                    g.set(x(px), y(py - 6 * q * q - 0.5 * q), q < 0.3 ? 2 : q < 0.7 ? 3 : 4);
                }
            }
            for (int i = 0; i < 3; i++) {
                int sd = seed * 5;
                double ms = t - 20 - 8 * i, life = 220 + 100 * h32(i, 4, sd + 1);
                if (ms <= 0 || ms > life) continue;
                double sp = 2.4 + 1.4 * h32(i, 4, sd + 2), side = h32(i, 4, sd + 3) - 0.5;
                PixelGrid.Bit b = new PixelGrid.Bit(ux * sp + nx * side, uy * sp + ny * side + 1, life, 1.6, 14, 0, 0);
                double f = ms / life;
                g.set(x(ux * L + b.x(ms)), y(uy * L + b.y(ms)), f < 0.3 ? 0 : f < 0.65 ? 1 : 3);
            }
        }
        // Rust flecks chipped off the broken tine: a hop, then down; the last to go
        for (int i = 0; i < (crit ? 4 : 2); i++) {
            int sd = seed * 11;
            double born = 25 + 15 * h32(i, 9, sd + 1), ms = t - born, life = 380 + 180 * h32(i, 9, sd + 2);
            if (ms <= 0 || ms > life) continue;
            PixelGrid.Bit b = new PixelGrid.Bit((h32(i, 9, sd + 3) - 0.5) * 3, 2 + 1.5 * h32(i, 9, sd + 4), life, 1.2, 14, 0, 0);
            double f = ms / life;
            g.set(x(b.x(ms)), y(b.y(ms)), f < 0.25 ? 6 : f < 0.7 ? 7 : 8);
        }
    }
}
