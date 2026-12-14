package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.ElfPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the elf blade lands, dew breaks: on a flick a thin moon-white arc nicks across the target
 * first (a thrust already brought its own dew point); then a few hand-drawn dew drops burst out,
 * more of them the way the blade went, slow and sink as they shrink; a little later two or three
 * fireflies lift off and drift up, blinking, a small cross while they are bright. Crits flash a
 * moon-white star and throw more of both; a leaf's hit has no nick and an extra firefly. Under the
 * pixels: a short mint breath and one small yellow light per lit firefly.
 *
 * <p>Mirrors {@code paintElfHit}, {@code elfFireflies} and {@code elfHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/elf_paint.js}.
 */
public final class ElfHitBurst extends KnifeBoard {
    public enum Kind { STAB, CUT, LEAF }

    private static final int MAX = 16;
    private static final List<ElfHitBurst> ACTIVE = new ArrayList<>();
    /** A dew drop: a white point at the upper left, jade body, deep jade lower right; the point fades after a while. */
    private static final int[][] DROP = {{0, 3}, {3, 4}}, DROP_LATE = {{2, 3}, {3, 4}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private final Kind kind;
    private List<Firefly> flies;

    private ElfHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, boolean big, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit || big;
        this.big = big;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new ElfHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, big, kind));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        buffers.endBatch(SoftFx.Sprite.FLASH.add());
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
        return 900;
    }

    @Override
    int[] palette() {
        return ElfPixels.PAL;
    }

    public record Firefly(int i, double born, double life, double x0, double y0, double rise, double drift, double ph) {
        double x(double ms) {
            double q = ms / life;
            return x0 + drift * q + Math.sin(ms / 130 + ph) * 2 * q;
        }

        double y(double ms) {
            return y0 + rise * (1 - Math.pow(1 - ms / life, 1.6));
        }
    }

    private List<Firefly> flies() {
        if (flies != null) return flies;
        int n = (kind == Kind.LEAF ? 3 : 2) + (crit ? 1 : 0) + (big ? 1 : 0);
        List<Firefly> o = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 60 + q);
            o.add(new Firefly(i, 50 + 40 * i + 30 * r.applyAsDouble(0), 520 + 200 * r.applyAsDouble(1),
                    (r.applyAsDouble(2) - 0.5) * 12, (r.applyAsDouble(3) - 0.5) * 6, 8 + 6 * r.applyAsDouble(4),
                    (r.applyAsDouble(5) - 0.5) * 8, r.applyAsDouble(6) * 6.28));
        }
        return flies = o;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = big ? 1.3f : crit ? 1.15f : 1;
        // The flash first: asking a buffer source for another kind of buffer ends the one before it.
        if (crit && age < 60)
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.22f * k, 0, 0xFFFDF0,
                    0.55f * (float) Math.exp(-age / 18));
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 80) SoftFx.billboard(glow, m, at, right, up, 0.32f * k, 0, 0xC8F0C0, 0.42f * (float) Math.exp(-age / 26));
        // A small yellow light under each firefly while it is lit
        float px = scale() / 16;
        for (Firefly f : flies()) {
            double ms = age - f.born;
            if (ms < 0 || ms >= f.life || !ElfPixels.lit(ms, f.i, seed)) continue;
            Vector3f p = new Vector3f(right).mul((float) f.x(ms) * px).add(new Vector3f(up).mul((float) f.y(ms) * px)).add(at);
            SoftFx.billboard(glow, m, p, right, up, 0.14f * scale(), 0, 0xF6EE8A, 0.5f * (float) (1 - ms / f.life));
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        // Fireflies, lowest
        for (Firefly f : flies()) {
            double ms = t - f.born;
            if (ms < 0 || ms >= f.life) continue;
            double q = ms / f.life;
            if (!ElfPixels.lit(ms, f.i, seed)) continue;
            double x = f.x(ms), y = f.y(ms);
            g.set(x(x), y(y), q < 0.7 ? 6 : 7);
            if (q < 0.45 && (int) Math.floor(ms / 20) % 3 != 2) {
                g.set(x(x + 1), y(y), 7);
                g.set(x(x - 1), y(y), 7);
                g.set(x(x), y(y + 1), 7);
                g.set(x(x), y(y - 1), 7);
            }
        }
        // Dew drops
        int nd = (kind == Kind.STAB ? 4 : 5) + (crit ? 2 : 0) + (big ? 2 : 0);
        for (int i = 0; i < nd; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 40 + q);
            double ms = t - 4 * i * r.applyAsDouble(0), life = (260 + 120 * r.applyAsDouble(1)) * (big ? 1.2 : 1);
            if (ms < 0 || ms >= life) continue;
            int side = i % 3 == 0 ? 0 : i % 3 == 1 ? 1 : -1;
            double sp = (3.2 + 2.2 * r.applyAsDouble(2)) * (big ? 1.3 : 1);
            double dx = ux * (side != 0 ? 0.35 : 1) + nx * side * 0.95 + (r.applyAsDouble(3) - 0.5) * 0.5,
                    dy = uy * (side != 0 ? 0.35 : 1) + ny * side * 0.95 + (r.applyAsDouble(4) - 0.5) * 0.5;
            double dl = Math.hypot(dx, dy);
            if (dl == 0) dl = 1;
            PixelGrid.Bit b = new PixelGrid.Bit(dx / dl * sp, dy / dl * sp + 0.6, 0, 3.2, 7, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            if (f < 0.45) {
                int[][] D = f < 0.18 ? DROP : DROP_LATE;
                for (int rr = 0; rr < 2; rr++) for (int cc = 0; cc < 2; cc++) g.set(x(px + cc), y(py - rr), D[rr][cc]);
            } else g.set(x(px), y(py), f < 0.75 ? 2 : f < 0.9 ? 3 : 4);
        }
        // The moon nick across the target
        if (kind == Kind.CUT && t < 140) {
            double L = 11 * (big ? 1.3 : 1), reach = 1 - Math.pow(1 - Math.max(0, Math.min(1, t / 30.0)), 3);
            for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                double f = (s + L) / (2 * L), bow = (1 - Math.pow(s / L, 2)) * 2.2;
                if (t >= 80 && ((int) Math.floor(s) + t / 20) % 3 == 0) continue;
                if (t >= 60 && Math.abs(s) > L * (1 - (t - 60) / 80.0)) continue;
                g.set(x(ux * s + nx * bow), y(uy * s + ny * bow), t < 40 ? (f > 0.8 ? 0 : 1) : t < 80 ? 2 : 3);
            }
        }
        // Crits: a moon-white four-point star
        if (crit && t >= 20 && t < 120) {
            int a = t < 60 ? 4 : t < 90 ? 2 : 1;
            for (int s = -a; s <= a; s++) {
                int c = Math.abs(s) < 1 ? 0 : Math.abs(s) < 2 ? 1 : 2;
                g.set(x(s), y(0), c);
                g.set(x(0), y(s), c);
            }
            if (t < 60) {
                g.set(x(1), y(1), 1);
                g.set(x(-1), y(1), 1);
                g.set(x(1), y(-1), 1);
                g.set(x(-1), y(-1), 1);
            }
        }
    }
}
