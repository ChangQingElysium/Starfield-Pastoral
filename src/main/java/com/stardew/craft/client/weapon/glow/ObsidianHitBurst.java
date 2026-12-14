package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.ObsidianPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the obsidian edge lands, glass breaks: a star of violet-lit cracks spreads from the hit,
 * each ray kinked once, and black glass splinters (their top edge catching lilac) spray along the
 * cut and fall; crits ring the star with a lilac hexagon. The resonance's extra blow forks: one long
 * crack runs across the target and splits twice as it goes, with a violet hexagon ringing out and
 * more splinters. A target the crack hits splits on a vertical line and its splinters burst upward.
 * Under the pixels: a small lilac flash and a violet glow; the forked crack also lights along its line.
 */
public final class ObsidianHitBurst extends KnifeBoard {
    public enum Kind { CUT, RESONANCE, CRACK }

    private static final int MAX = 24;
    private static final List<ObsidianHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private ObsidianHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new ObsidianHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return kind == Kind.RESONANCE ? 820 : 720;
    }

    @Override
    float scale() {
        return kind == Kind.RESONANCE ? 1.4f : kind == Kind.CRACK ? 1.2f : 1;
    }

    @Override
    int[] palette() {
        return ObsidianPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = kind == Kind.RESONANCE ? 1.6f : kind == Kind.CRACK ? 1.3f : crit ? 1.15f : 1;
        if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.22f * k, 0, 0xEEE4FF,
                (crit || kind != Kind.CUT ? 0.7f : 0.45f) * (float) Math.exp(-age / 20));
        if (kind == Kind.RESONANCE && age < 300) {
            float px = scale() / 16, L = 14 * px * Math.min(1, age / 60f);
            Vector3f u = new Vector3f(cut).normalize();
            Vector3f view = new Vector3f(right).cross(up);
            Vector3f a = new Vector3f(u).mul(-L).add(at), b = new Vector3f(u).mul(L).add(at);
            SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add()), m, a, b, view, 0.14f, 0xB070FF, 0.55f * (1 - age / 300f));
        }
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(glow, m, at, right, up, 0.28f * k, 0, 0xE0D0FF, 0.35f * (float) Math.exp(-age / 30));
        if (age < 260) SoftFx.billboard(glow, m, at, right, up, 0.42f * k, 0, 0x8A50E0, 0.26f * (1 - age / 260f));
    }

    /** A crack from (x0, y0) along (dx, dy) for {@code len} board pixels, drawn as far as {@code reach}; one kink partway. */
    private void crack(PixelGrid g, double x0, double y0, double dx, double dy, double len, double reach, int salt, int col) {
        double nx = -dy, ny = dx;
        double kinkAt = 0.35 + 0.3 * h32(salt, seed, 91), kink = (h32(salt, seed, 92) - 0.5) * 2.4;
        double px = x0, py = y0;
        for (double s = 0; s <= len * reach; s += 0.5) {
            double f = s / len;
            double side = f < kinkAt ? kink * f / kinkAt : kink * (1 - (f - kinkAt) / (1 - kinkAt) * 0.6);
            px = x0 + dx * s + nx * side;
            py = y0 + dy * s + ny * side;
            g.set(x(px), y(py), col);
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        // Cracks: hot violet as they open, lilac, then violet, then gone
        int crackCol = t < 50 ? 9 : t < 140 ? 2 : t < 260 ? 3 : 4;
        if (kind == Kind.RESONANCE) {
            if (t < 420) {
                double reach = Math.min(1, t / 70.0);
                // The main crack across, splitting twice as it runs
                crack(g, -ux * 13, -uy * 13, ux, uy, 26, reach, 1, crackCol);
                for (int b = 0; b < 3; b++) {
                    double at = 0.3 + 0.22 * b, side = b % 2 == 0 ? 1 : -1;
                    double bx = -ux * 13 + ux * 26 * at, by = -uy * 13 + uy * 26 * at;
                    double ang = 0.6 + 0.3 * h32(b, seed, 93);
                    double dx = ux * Math.cos(ang) + nx * side * Math.sin(ang), dy = uy * Math.cos(ang) + ny * side * Math.sin(ang);
                    double br = Math.max(0, Math.min(1, (t - 20 - 15 * b) / 60.0));
                    if (br <= 0) continue;
                    crack(g, bx, by, dx, dy, 7, br, 10 + b, crackCol);
                    double fx = bx + dx * 4, fy = by + dy * 4;
                    double tw = Math.max(0, Math.min(1, (t - 60 - 15 * b) / 50.0));
                    if (tw > 0) crack(g, fx, fy, dx * 0.7 - nx * side * 0.7, dy * 0.7 - ny * side * 0.7, 4, tw, 20 + b, crackCol);
                }
            }
            // A violet hexagon ringing out
            if (t >= 20 && t < 320) {
                double q = (t - 20) / 300.0, rr = 5 + 9 * Math.sqrt(q);
                int col = q < 0.25 ? 1 : q < 0.6 ? 3 : 4;
                for (int e = 0; e < 6; e++) {
                    double a0 = Math.PI / 3 * e + Math.PI / 6, a1 = a0 + Math.PI / 3;
                    for (double f = 0; f <= 1; f += 0.06) {
                        if (q > 0.5 && ((int) (f * 16) + e) % 3 == 0) continue;
                        g.set(x(rr * (Math.cos(a0) * (1 - f) + Math.cos(a1) * f)), y(rr * (Math.sin(a0) * (1 - f) + Math.sin(a1) * f)), col);
                    }
                }
            }
        } else if (kind == Kind.CRACK) {
            if (t < 380) {
                double reach = Math.min(1, t / 50.0);
                crack(g, 0, -12, 0, 1, 24, reach, 2, crackCol);
                crack(g, 0, -4, 0.7, 0.7, 6, Math.max(0, Math.min(1, (t - 30) / 50.0)), 3, crackCol);
                crack(g, 0, 3, -0.7, 0.7, 5, Math.max(0, Math.min(1, (t - 45) / 50.0)), 4, crackCol);
            }
        } else if (t < 300) {
            // The star: five kinked rays
            int rays = 5;
            double len = crit ? 9 : 6, reach = Math.min(1, t / 45.0);
            for (int i = 0; i < rays; i++) {
                double ang = Math.PI * 2 * i / rays + h32(i, seed, 94) * 0.5 + Math.atan2(uy, ux);
                crack(g, 0, 0, Math.cos(ang), Math.sin(ang), len * (0.7 + 0.5 * h32(i, seed, 95)), reach, 30 + i, crackCol);
            }
            if (crit && t >= 15 && t < 200) {
                double rr = len + 2;
                int col = t < 80 ? 1 : 2;
                for (int e = 0; e < 6; e++) {
                    double a0 = Math.PI / 3 * e, a1 = a0 + Math.PI / 3;
                    for (double f = 0; f <= 1; f += 0.08)
                        g.set(x(rr * (Math.cos(a0) * (1 - f) + Math.cos(a1) * f)), y(rr * (Math.sin(a0) * (1 - f) + Math.sin(a1) * f)), col);
                }
            }
        }
        // Splinters: black glass with a lilac top pixel, sprayed and falling (the crack's burst up)
        int ns = kind == Kind.RESONANCE ? 11 : kind == Kind.CRACK ? 10 : crit ? 8 : 6;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 50 + q);
            double ms = t - 12 * r.applyAsDouble(0), life = 360 + 220 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double vx, vy;
            if (kind == Kind.CRACK) {
                vx = (r.applyAsDouble(2) - 0.5) * 6;
                vy = 7 + 5 * r.applyAsDouble(3);
            } else {
                double spread = (r.applyAsDouble(2) - 0.5) * (kind == Kind.RESONANCE ? 3.2 : 1.8);
                double dx = ux + nx * spread, dy = uy + ny * spread, dl = Math.hypot(dx, dy);
                double sp = 4.5 + 4 * r.applyAsDouble(3);
                vx = dx / dl * sp;
                vy = dy / dl * sp + 2;
            }
            PixelGrid.Bit b = new PixelGrid.Bit(vx, vy, 0, 2.6, 10, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            boolean big = i % 3 == 0;
            g.set(x(px), y(py + 1), f < 0.5 ? 2 : 5);
            g.set(x(px), y(py), f < 0.3 ? 6 : 7);
            if (big) {
                g.set(x(px + 1), y(py), 8);
                g.set(x(px + 1), y(py + 1), f < 0.5 ? 5 : 6);
            }
        }
        // Violet sparks
        int nk = kind == Kind.CUT ? 4 : 7;
        for (int i = 0; i < nk; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 70 + q);
            double ms = t - 8 * r.applyAsDouble(0), life = 180 + 140 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double ang = Math.PI * 2 * r.applyAsDouble(2), sp = 6 + 4 * r.applyAsDouble(3);
            PixelGrid.Bit b = new PixelGrid.Bit(Math.cos(ang) * sp, Math.sin(ang) * sp, 0, 4, 4, 0, 0);
            double f = ms / life;
            g.set(x(b.x(ms)), y(b.y(ms)), f < 0.3 ? 0 : f < 0.6 ? 9 : 3);
        }
        // The hit point, over everything
        if (t < 90) {
            int c = t < 40 ? 0 : 1;
            g.set(x(0), y(0), c);
            if (t < 60) {
                g.set(x(1), y(0), 1);
                g.set(x(-1), y(0), 1);
                g.set(x(0), y(1), 1);
                g.set(x(0), y(-1), 1);
            }
        }
    }
}
