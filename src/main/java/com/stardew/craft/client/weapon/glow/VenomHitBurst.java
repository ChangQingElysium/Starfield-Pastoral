package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the wicked kris lands. A plain hit is a bite: two fangs strike in along the cut and leave
 * punctures that venom beads out of and runs down from. The venom ripple lays a snake's S of venom
 * across each target. Poison ticks bubble. The nest stab winds a dark coil out from the wound; the
 * nest's burst throws a crown of venom up and out with a broken ring at its front. Under the pixels:
 * a small green glow (purple for the nest).
 */
public final class VenomHitBurst extends KnifeBoard {
    public enum Kind { CUT, RIPPLE, DOT, NEST, BURST }

    private static final int MAX = 24;
    private static final List<VenomHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private VenomHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new VenomHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return kind == Kind.BURST ? 820 : kind == Kind.NEST ? 700 : kind == Kind.DOT ? 520 : 620;
    }

    @Override
    float scale() {
        return kind == Kind.BURST ? 1.05f : kind == Kind.DOT ? 0.6f : kind == Kind.CUT ? 0.8f : 0.9f;
    }

    @Override
    int[] palette() {
        return com.stardew.craft.client.weapon.firstperson.VenomPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = kind == Kind.BURST ? 1.5f : kind == Kind.NEST ? 1.2f : kind == Kind.DOT ? 0.6f : crit ? 1.05f : 0.9f;
        if (kind != Kind.DOT && age < 60) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.16f * k, 0,
                0xF0FFD0, (crit || kind == Kind.BURST ? 0.55f : 0.38f) * (float) Math.exp(-age / 18));
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        float gl = kind == Kind.BURST ? 360 : kind == Kind.NEST ? 300 : 200;
        int col = kind == Kind.NEST ? 0x9A6A8E : 0x74C84E;
        if (age < gl) SoftFx.billboard(glow, m, at, right, up, 0.3f * k, 0, col, (kind == Kind.CUT || kind == Kind.DOT ? 0.13f : 0.22f) * (1 - age / gl));
    }

    private void bead(PixelGrid g, double cx, double cy, int c) {
        g.set(x(cx), y(cy), c);
        g.set(x(cx), y(cy - 1), Math.min(8, c + 1));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        int drops = 0;
        if (kind == Kind.CUT) {
            // A bite: two fangs strike in along the cut, leave two punctures, and venom beads out of them and runs
            int fangs = crit ? 3 : 2;
            for (int j = 0; j < fangs; j++) {
                double o = (j - (fangs - 1) / 2.0) * 3;
                double bx = nx * o, by = ny * o;
                if (t < 120) {
                    double reach = Math.min(1, t / 30.0), L = 4;
                    int c = t < 40 ? 0 : t < 80 ? 1 : 2;
                    for (double s = 0; s <= L * reach; s += 0.5) g.set(x(bx - ux * (L - s)), y(by - uy * (L - s)), c);
                }
                if (t > 30 && t < 520) {
                    g.set(x(bx), y(by), 7);
                    double run = Math.max(0, (t - 90) / 430.0) * 5;
                    if (t > 60) bead(g, bx, by - 1 - run, t < 200 ? 1 : t < 360 ? 2 : 3);
                }
            }
            drops = crit ? 5 : 3;
        } else if (kind == Kind.RIPPLE) {
            // A snake's S of venom laid across the target, then droplets thrown off it
            if (t < 460) {
                double reach = Math.min(1, t / 70.0), L = 11;
                int c = t < 50 ? 0 : t < 140 ? 1 : t < 260 ? 2 : t < 360 ? 3 : 5;
                for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                    double w = 2.4 * Math.sin(s / 2.1 + t / 90.0);
                    g.set(x(ux * s + nx * w), y(uy * s + ny * w), c);
                }
                if (t < 70) g.set(x(ux * (-L + 2 * L * reach)), y(uy * (-L + 2 * L * reach)), 0);
            }
            drops = 6;
        } else if (kind == Kind.DOT) {
            // Bubbles of venom rising off the poisoned, each popping into four specks
            for (int j = 0; j < 2; j++) {
                double ms = t - j * 140, bx = (h32(j, seed, 3) - 0.5) * 8;
                if (ms < 0 || ms > 380) continue;
                double by = ms / 40.0;
                if (ms < 260) {
                    int c = ms < 120 ? 1 : 2;
                    g.set(x(bx + 1), y(by), c);
                    g.set(x(bx - 1), y(by), c);
                    g.set(x(bx), y(by + 1), c);
                    g.set(x(bx), y(by - 1), 3);
                } else {
                    double d = 1 + (ms - 260) / 40.0;
                    for (int e = 0; e < 4; e++) {
                        double a = Math.PI / 4 + e * Math.PI / 2;
                        g.set(x(bx + Math.cos(a) * d), y(by + Math.sin(a) * d), ms < 320 ? 0 : 2);
                    }
                }
            }
        } else if (kind == Kind.NEST) {
            // The nest: a coil winds out from the stab and sits, dark, until the nest above it bursts
            if (t < 640) {
                double grow = Math.min(1, t / 160.0), turns = 4 * Math.PI * grow;
                for (double th = 0; th <= turns; th += 0.18) {
                    double r = 1 + th * 0.75;
                    int c = th > turns - 0.9 && t < 300 ? 0 : (int) (th / 1.6) % 2 == 0 ? 5 : 4;
                    if (t > 420) c = Math.min(8, c + 2);
                    g.set(x(Math.cos(th + t / 160.0) * r), y(Math.sin(th + t / 160.0) * r), c);
                }
                g.set(x(0), y(0), 7);
            }
            drops = 4;
        } else {
            // The nest bursts: a crown of venom thrown up and out, its front a broken ring, a dark blot in the middle
            if (t < 620) {
                for (int e = 0; e < 10; e++) {
                    double a = Math.PI * 2 * e / 10 + h32(e, seed, 9) * 0.4;
                    PixelGrid.Bit b = new PixelGrid.Bit(Math.cos(a) * (9 + 5 * h32(e, seed, 11)), Math.sin(a) * 7 + 9, 0, 1.4, 22, 0, 0);
                    double f = t / 620.0;
                    int c = f < 0.2 ? 0 : f < 0.45 ? 1 : f < 0.7 ? 2 : 3;
                    g.set(x(b.x(t)), y(b.y(t)), c);
                    if (f < 0.5) g.set(x(b.x(t - 25)), y(b.y(t - 25)), Math.min(8, c + 1));
                }
            }
            if (t < 380) {
                double f = t / 380.0, rr = 3 + 13 * Math.sqrt(f);
                for (int i = 0; i < 20; i++) {
                    if (f > 0.45 && (i * 7 % 20) < (f - 0.45) * 36) continue;
                    double a = Math.PI * 2 * i / 20 + 0.15;
                    g.set(x(Math.cos(a) * rr), y(Math.sin(a) * rr * 0.8), f < 0.25 ? 0 : f < 0.55 ? 2 : 3);
                }
            }
            drops = 5;
        }
        // Venom droplets thrown off and falling, going from pale to deep green
        for (int i = 0; i < drops; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 50 + q);
            double ms = t - 15 * r.applyAsDouble(0), life = 320 + 240 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double ang = Math.PI * 2 * r.applyAsDouble(2), sp = 4 + 5 * r.applyAsDouble(3);
            PixelGrid.Bit b = new PixelGrid.Bit(Math.cos(ang) * sp + ux * 2, Math.abs(Math.sin(ang)) * sp + 2, 0, 1.6, 20, 0, 0);
            double f = ms / life;
            g.set(x(b.x(ms)), y(b.y(ms)), f < 0.25 ? 0 : f < 0.55 ? 1 : f < 0.8 ? 2 : 3);
        }
        // A pale venom glint at the middle
        if (kind == Kind.CUT && t < 70) {
            g.set(x(0), y(0), 0);
            int arm = 1;
            for (int j = 1; j <= arm; j++) {
                g.set(x(j), y(0), 1);
                g.set(x(-j), y(0), 1);
                g.set(x(0), y(j), 1);
                g.set(x(0), y(-j), 1);
            }
        }
    }
}
