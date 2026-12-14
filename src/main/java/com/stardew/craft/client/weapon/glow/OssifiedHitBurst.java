package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.OssifiedPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the ossified blade lands, bone is hacked: a V notch bites in along the cut, its lips bone
 * white, and chips of bone (ivory on top, ochre beneath) spray out and fall with a little dust; a
 * crit bites a second notch across it and throws pale rose sparks. The mark's bonus blow carves the
 * three notches again, larger, flaring white then splitting into chips. The execution's pulses crush:
 * two curved ribs close in from either side and snap, the pieces dropping. Under the pixels: a small
 * warm flash and a rose glow.
 */
public final class OssifiedHitBurst extends KnifeBoard {
    public enum Kind { CUT, BONUS, PULSE }

    private static final int MAX = 24;
    private static final List<OssifiedHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private OssifiedHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new OssifiedHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return kind == Kind.BONUS ? 820 : 700;
    }

    @Override
    float scale() {
        return kind == Kind.BONUS ? 1.4f : 1;
    }

    @Override
    int[] palette() {
        return OssifiedPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = kind == Kind.BONUS ? 1.5f : kind == Kind.PULSE ? 1.2f : crit ? 1.15f : 1;
        if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.22f * k, 0, 0xFFF4E6,
                (crit || kind != Kind.CUT ? 0.65f : 0.4f) * (float) Math.exp(-age / 20));
        if (kind == Kind.BONUS && age < 260) {
            // The three notches light along their strokes
            float px = scale() / 16;
            Vector3f view = new Vector3f(right).cross(up);
            for (int i = 0; i < 3; i++) {
                float o = (i - 1) * 5 * px;
                Vector3f a = new Vector3f(right).mul(-6 * px + o).add(new Vector3f(up).mul(7 * px)).add(at);
                Vector3f b = new Vector3f(right).mul(6 * px + o).add(new Vector3f(up).mul(-7 * px)).add(at);
                float aa = 0.45f * (1 - age / 260f) * Math.min(1, Math.max(0, (age - 25 * i) / 40f));
                SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add()), m, a, b, view, 0.1f, 0xFFC0D8, aa);
            }
        }
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(glow, m, at, right, up, 0.26f * k, 0, 0xFFE8D8, 0.32f * (float) Math.exp(-age / 30));
        if (age < 240) SoftFx.billboard(glow, m, at, right, up, 0.4f * k, 0, 0xE07898, 0.2f * (1 - age / 240f));
    }

    private void line(PixelGrid g, double x0, double y0, double x1, double y1, double reach, int col, int lip) {
        double len = Math.hypot(x1 - x0, y1 - y0), nx = -(y1 - y0) / len, ny = (x1 - x0) / len;
        for (double s = 0; s <= len * reach; s += 0.5) {
            double f = s / len, px = x0 + (x1 - x0) * f, py = y0 + (y1 - y0) * f;
            if (lip >= 0) g.set(x(px + nx), y(py + ny), lip);
            g.set(x(px), y(py), col);
        }
    }

    /** A V notch centred at (cx, cy) along (ux, uy), opening to the normal; drawn as far as {@code reach}. */
    private void notch(PixelGrid g, double cx, double cy, double ux, double uy, double half, double depth, double reach, int col, int lip) {
        double nx = -uy, ny = ux;
        double ax = cx - ux * half, ay = cy - uy * half, bx = cx + ux * half, by = cy + uy * half, vx = cx + nx * depth, vy = cy + ny * depth;
        line(g, ax, ay, vx, vy, Math.min(1, reach * 2), col, lip);
        if (reach > 0.5) line(g, vx, vy, bx, by, (reach - 0.5) * 2, col, lip);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        // Bone white as it bites, ivory, tan, then ochre going
        int col = t < 60 ? 0 : t < 160 ? 1 : t < 260 ? 2 : 3, lip = t < 200 ? 4 : 6;
        if (kind == Kind.BONUS) {
            // The three notches of the mark, carved again and splitting
            for (int i = 0; i < 3; i++) {
                double tt = t - 25 * i;
                if (tt < 0 || tt > 380) continue;
                double reach = Math.min(1, tt / 45), o = (i - 1) * 5;
                int c = tt < 50 ? 0 : tt < 140 ? 9 : tt < 240 ? 1 : 2;
                if (tt > 180) {
                    // Splitting: every other pixel gone, and a gap at the middle
                    double sp = (tt - 180) / 40;
                    line(g, -6 + o - sp, 7 + sp, -1 + o - sp, 1 + sp, 1, c, -1);
                    line(g, 1 + o + sp, -1 - sp, 6 + o + sp, -7 - sp, 1, c, -1);
                } else line(g, -6 + o, 7, 6 + o, -7, reach, c, tt < 100 ? 7 : 6);
            }
            // A rose ring of ticks
            if (t >= 30 && t < 300) {
                double q = (t - 30) / 270.0, rr = 6 + 8 * Math.sqrt(q);
                for (int e = 0; e < 12; e++) {
                    double a = Math.PI / 6 * e;
                    g.set(x(Math.cos(a) * rr), y(Math.sin(a) * rr), q < 0.3 ? 9 : q < 0.6 ? 8 : 6);
                    if (q < 0.5) g.set(x(Math.cos(a) * (rr + 1)), y(Math.sin(a) * (rr + 1)), 8);
                }
            }
        } else if (kind == Kind.PULSE) {
            // Two ribs close in from either side, then snap
            if (t < 340) {
                double close = Math.min(1, t / 90.0), gap = 9 - 7 * close;
                int c = t < 70 ? 0 : t < 170 ? 1 : 2;
                for (int sd = -1; sd <= 1; sd += 2) {
                    for (double a = -1; a <= 1; a += 0.06) {
                        if (t > 140 && Math.abs(a) < 0.18) continue;
                        double px = sd * (gap + 3 * (1 - a * a)), py = a * 9;
                        g.set(x(px), y(py), c);
                        g.set(x(px + sd), y(py), t < 120 ? 3 : 4);
                    }
                }
            }
        } else if (t < 300) {
            double reach = Math.min(1, t / 40.0), half = crit ? 7 : 5;
            notch(g, 0, 0, ux, uy, half, 3, reach, col, lip);
            if (crit && t >= 20) notch(g, 0, 0, nx, ny, half - 1, 2.5, Math.min(1, (t - 20) / 40.0), t < 90 ? 9 : col, lip);
        }
        // Chips of bone, ivory on top and ochre under; the pulse's fall straight down
        int ns = kind == Kind.BONUS ? 12 : kind == Kind.PULSE ? 9 : crit ? 8 : 6;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 50 + q);
            double ms = t - (kind == Kind.PULSE ? 120 : 10) * r.applyAsDouble(0), life = 380 + 220 * r.applyAsDouble(1);
            if (kind == Kind.PULSE) ms -= 110;
            if (ms < 0 || ms >= life) continue;
            double vx, vy;
            if (kind == Kind.PULSE) {
                vx = (r.applyAsDouble(2) - 0.5) * 4;
                vy = 1 + 2 * r.applyAsDouble(3);
            } else {
                double spread = (r.applyAsDouble(2) - 0.5) * (kind == Kind.BONUS ? 3.6 : 1.8);
                double dx = ux + nx * spread, dy = uy + ny * spread, dl = Math.hypot(dx, dy);
                double sp = 4 + 4 * r.applyAsDouble(3);
                vx = dx / dl * sp;
                vy = dy / dl * sp + 2.5;
            }
            PixelGrid.Bit b = new PixelGrid.Bit(vx, vy, 0, 2.4, 11, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            boolean big = i % 3 == 0;
            g.set(x(px), y(py), f < 0.4 ? 0 : f < 0.75 ? 1 : 10);
            g.set(x(px), y(py - 1), f < 0.5 ? 3 : 4);
            if (big) {
                g.set(x(px + 1), y(py), f < 0.5 ? 1 : 2);
                g.set(x(px + 1), y(py - 1), 4);
            }
        }
        // Dust puffs: a few slow grey-tan pixels drifting off
        int nd = kind == Kind.CUT ? 4 : 7;
        for (int i = 0; i < nd; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 70 + q);
            double ms = t - 30 * r.applyAsDouble(0), life = 300 + 200 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double ang = Math.PI * 2 * r.applyAsDouble(2), sp = 2.5 + 2 * r.applyAsDouble(3);
            PixelGrid.Bit b = new PixelGrid.Bit(Math.cos(ang) * sp, Math.sin(ang) * sp + 1, 0, 3, -1, 0, 0);
            double f = ms / life;
            g.set(x(b.x(ms)), y(b.y(ms)), f < 0.3 ? 10 : f < 0.7 ? 5 : 4);
        }
        // Pale rose sparks on crits and the bonus
        if (crit || kind == Kind.BONUS) {
            for (int i = 0; i < 5; i++) {
                final int ii = i;
                java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 80 + q);
                double ms = t - 8 * r.applyAsDouble(0), life = 160 + 120 * r.applyAsDouble(1);
                if (ms < 0 || ms >= life) continue;
                double ang = Math.PI * 2 * r.applyAsDouble(2), sp = 7 + 4 * r.applyAsDouble(3);
                PixelGrid.Bit b = new PixelGrid.Bit(Math.cos(ang) * sp, Math.sin(ang) * sp, 0, 4, 4, 0, 0);
                g.set(x(b.x(ms)), y(b.y(ms)), ms / life < 0.4 ? 0 : 9);
            }
        }
        // The hit point, over everything
        if (t < 80) {
            g.set(x(0), y(0), 0);
            if (t < 50) {
                g.set(x(1), y(0), 1);
                g.set(x(-1), y(0), 1);
                g.set(x(0), y(1), 1);
                g.set(x(0), y(-1), 1);
            }
        }
    }
}
