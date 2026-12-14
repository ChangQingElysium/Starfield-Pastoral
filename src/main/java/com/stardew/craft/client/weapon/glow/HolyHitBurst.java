package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.HolyPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the holy blade lands, a vertical cut of light opens on the target: a white line drawn up
 * and down from the hit, crossed for a moment by a short bar, that narrows to gold and closes from
 * both ends. Gold flecks fly off the way the blade went and float up as they slow; a moment later
 * two or three small sparkles blink around it. Crits and the smite add an eight-point star and a
 * thin ring that breaks up as it grows; the sanctuary's pulse is a shorter line with no bar. Under
 * the pixels: a warm breath, and a soft gold streak along the line while it is open.
 */
public final class HolyHitBurst extends KnifeBoard {
    public enum Kind { CUT, SMITE, PULSE }

    private static final int MAX = 20;
    private static final List<HolyHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private HolyHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit || kind == Kind.SMITE;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new HolyHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.FLASH.add());
        buffers.endBatch(SoftFx.Sprite.STREAK.add());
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
        return 760;
    }

    @Override
    float scale() {
        return kind == Kind.SMITE ? 1.25f : 1;
    }

    @Override
    int[] palette() {
        return HolyPixels.PAL;
    }

    /** Half the line's length in board pixels. */
    private float reach() {
        return kind == Kind.SMITE ? 13 : kind == Kind.PULSE ? 7 : crit ? 11 : 9;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = kind == Kind.SMITE ? 1.5f : crit ? 1.2f : 1;
        // One kind of buffer at a time: asking for another ends the one before it.
        if (crit && age < 70)
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.24f * k, 0, 0xFFFFFF,
                    0.6f * (float) Math.exp(-age / 20));
        if (age < 220) {
            float px = scale() / 16, L = reach() * px * (age < 30 ? age / 30f : 1) * (age > 90 ? Math.max(0, 1 - (age - 90) / 130f) : 1);
            if (L > 0.01f) {
                Vector3f view = new Vector3f(right).cross(up);
                SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add()), m, new Vector3f(up).mul(-L).add(at),
                        new Vector3f(up).mul(L).add(at), view, 0.16f * k, 0xFFE68A, 0.55f * (1 - age / 220f));
            }
        }
        if (age < 110)
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.34f * k, 0, 0xFFE9A0,
                    0.45f * (float) Math.exp(-age / 34));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        float R = reach();
        // Sparkles blinking around the cut, lowest
        int ns = kind == Kind.PULSE ? 1 : crit ? 3 : 2;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 70 + q);
            double born = 70 + 60 * i + 40 * r.applyAsDouble(0), life = 260 + 120 * r.applyAsDouble(1), ms = t - born;
            if (ms < 0 || ms >= life || (int) Math.floor(ms / 40) % 4 == 3) continue;
            double sx = (r.applyAsDouble(2) - 0.5) * 2 * (R + 4), sy = (r.applyAsDouble(3) - 0.2) * (R + 6) + ms / 60;
            double q = ms / life;
            g.set(x(sx), y(sy), q < 0.5 ? 0 : 3);
            if (q < 0.5) {
                int arm = q < 0.25 ? 2 : 1;
                for (int s = 1; s <= arm; s++) {
                    int c = s == 1 ? 3 : 4;
                    g.set(x(sx + s), y(sy), c);
                    g.set(x(sx - s), y(sy), c);
                    g.set(x(sx), y(sy + s), c);
                    g.set(x(sx), y(sy - s), c);
                }
            }
        }
        // Flecks: off the way the blade went, slowing, then drifting up as light does
        int nf = kind == Kind.PULSE ? 3 : (crit ? 7 : 5);
        for (int i = 0; i < nf; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 40 + q);
            double ms = t - 6 * i * r.applyAsDouble(0), life = 280 + 160 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            int side = i % 3 == 0 ? 0 : i % 3 == 1 ? 1 : -1;
            double sp = (3.6 + 2.4 * r.applyAsDouble(2)) * (kind == Kind.SMITE ? 1.3 : 1);
            double dx = ux * (side != 0 ? 0.4 : 1) + nx * side * 0.9 + (r.applyAsDouble(3) - 0.5) * 0.5,
                    dy = uy * (side != 0 ? 0.4 : 1) + ny * side * 0.9 + (r.applyAsDouble(4) - 0.5) * 0.5;
            double dl = Math.hypot(dx, dy);
            if (dl == 0) dl = 1;
            PixelGrid.Bit b = new PixelGrid.Bit(dx / dl * sp, dy / dl * sp, 0, 3.6, -2.5, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            int c = f < 0.2 ? 1 : f < 0.45 ? 2 : f < 0.7 ? 3 : f < 0.88 ? 4 : 5;
            g.set(x(px), y(py), c);
            if (f < 0.3) g.set(x(px - dx / dl), y(py - dy / dl), c + 2);
        }
        // Crits and the smite: a ring that breaks into dashes as it grows
        if (crit && t >= 30 && t < 260) {
            double q = (t - 30) / 230.0, rad = 4 + (R + 2) * (1 - Math.pow(1 - q, 2));
            int n = (int) Math.ceil(rad * 6.3);
            for (int i = 0; i < n; i++) {
                if (q > 0.35 && (i + (int) (t / 30)) % 4 >= (q > 0.7 ? 1 : 2)) continue;
                double a = 6.2832 * i / n;
                g.set(x(Math.cos(a) * rad), y(Math.sin(a) * rad * 0.85), q < 0.3 ? 2 : q < 0.6 ? 3 : 5);
            }
        }
        // The vertical line: opens up and down, white with lemon flanks, narrows and closes from both ends
        if (t < 240) {
            double open = 1 - Math.pow(1 - Math.max(0, Math.min(1, t / 30.0)), 3);
            double close = t < 90 ? 1 : Math.max(0, 1 - (t - 90) / 150.0);
            double half = R * open * close;
            for (int s = (int) -Math.floor(half); s <= (int) Math.floor(half); s++) {
                double e = Math.abs(s) / Math.max(1, half);
                int core = t < 50 ? (e > 0.8 ? 1 : 0) : t < 110 ? (e > 0.7 ? 2 : 1) : t < 170 ? 3 : 4;
                g.set(x(0), y(s), core);
                if (t < 70 && e < 0.75) {
                    g.set(x(1), y(s), 3);
                    g.set(x(-1), y(s), 3);
                } else if (t < 130 && e < 0.4 && kind != Kind.PULSE) {
                    g.set(x(1), y(s), 4);
                }
            }
            // The bar across it, for a moment
            if (kind != Kind.PULSE && t < 100) {
                int bar = (int) Math.round((kind == Kind.SMITE ? 5 : 3) * open * (t < 60 ? 1 : 1 - (t - 60) / 40.0));
                for (int s = -bar; s <= bar; s++) if (s != 0) g.set(x(s), y(R * 0.35), Math.abs(s) == bar ? 3 : 1);
            }
        }
        // Crits: an eight-point star at the hit
        if (crit && t >= 10 && t < 140) {
            int a = t < 60 ? 5 : t < 100 ? 3 : 1;
            for (int s = 1; s <= a; s++) {
                int c = s < 2 ? 0 : s < 4 ? 2 : 3;
                g.set(x(s), y(0), c);
                g.set(x(-s), y(0), c);
                if (s <= a * 0.6) {
                    g.set(x(s), y(s), c + 1);
                    g.set(x(-s), y(s), c + 1);
                    g.set(x(s), y(-s), c + 1);
                    g.set(x(-s), y(-s), c + 1);
                }
            }
        }
    }
}
