package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.DarkPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the dark sword lands: a short cross of pale jade light, and blood. Crimson drops (a hot
 * highlight on each) spray along the cut and fall, with a wisp or two of the blade's pale mist
 * curling off. The blood debt's cut opens one long gash across the target, hot on its upper lip and
 * dark beneath, and throws far more blood. The blood moon's burst cuts a crimson crescent round each
 * target it reaches and sprays outward. Under the pixels: a pale flash for cuts, a crimson glow for
 * the skills.
 */
public final class DarkHitBurst extends KnifeBoard {
    public enum Kind { CUT, DEBT, BURST }

    private static final int MAX = 24;
    private static final List<DarkHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private DarkHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new DarkHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return kind == Kind.CUT ? 700 : 860;
    }

    @Override
    float scale() {
        return kind == Kind.BURST ? 1.4f : kind == Kind.DEBT ? 1.25f : 1;
    }

    @Override
    int[] palette() {
        return DarkPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        boolean skill = kind != Kind.CUT;
        float k = kind == Kind.BURST ? 1.5f : skill ? 1.3f : crit ? 1.15f : 1;
        if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.22f * k, 0,
                skill ? 0xFFD0D0 : 0xEAFFF0, (crit || skill ? 0.65f : 0.42f) * (float) Math.exp(-age / 20));
        if (kind == Kind.DEBT && age < 240) {
            float px = scale() / 16, L = 13 * px * Math.min(1, age / 50f);
            Vector3f u = new Vector3f(cut).normalize();
            Vector3f view = new Vector3f(right).cross(up);
            Vector3f a = new Vector3f(u).mul(-L).add(at), b = new Vector3f(u).mul(L).add(at);
            SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add()), m, a, b, view, 0.12f, 0xFF3048, 0.5f * (1 - age / 240f));
        }
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(glow, m, at, right, up, 0.26f * k, 0, skill ? 0xFF8080 : 0xD8FFE4, 0.3f * (float) Math.exp(-age / 30));
        if (age < 260) SoftFx.billboard(glow, m, at, right, up, 0.42f * k, 0, 0xD0182C, (skill ? 0.3f : 0.16f) * (1 - age / 260f));
    }

    private void line(PixelGrid g, double x0, double y0, double x1, double y1, double reach, int col, int under) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        for (double s = 0; s <= len * reach; s += 0.5) {
            double f = s / len, px = x0 + (x1 - x0) * f, py = y0 + (y1 - y0) * f;
            if (under >= 0) g.set(x(px), y(py - 1), under);
            g.set(x(px), y(py), col);
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        if (kind == Kind.DEBT) {
            // One long gash: hot upper lip, crimson, dark beneath; it darkens as it closes
            if (t < 420) {
                double reach = Math.min(1, t / 50.0), L = 13;
                int lip = t < 60 ? 0 : t < 160 ? 8 : 9, core = t < 120 ? 9 : 10, under = t < 200 ? 10 : 11;
                for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                    double f = (s + L) / (2 * L), thick = Math.sin(f * Math.PI) * 1.6;
                    double px = ux * s, py = uy * s;
                    g.set(x(px + nx * thick), y(py + ny * thick), lip);
                    g.set(x(px), y(py), core);
                    g.set(x(px - nx * thick), y(py - ny * thick), under);
                }
            }
        } else if (kind == Kind.BURST) {
            // A crimson crescent round the target
            if (t < 400) {
                double q = Math.min(1, t / 80.0), r0 = 8 + 3 * Math.min(1, t / 300.0);
                int col = t < 60 ? 8 : t < 200 ? 9 : 10;
                for (double a = -2.4; a <= -2.4 + 4.8 * q; a += 0.05) {
                    double w = Math.sin((a + 2.4) / 4.8 * Math.PI) * 2.5;
                    for (double r = r0; r <= r0 + w; r += 0.7)
                        g.set(x(Math.cos(a + Math.atan2(uy, ux)) * r), y(Math.sin(a + Math.atan2(uy, ux)) * r), r > r0 + w - 0.8 ? 11 : col);
                }
            }
        } else if (t < 260) {
            // The short cross: pale jade along the cut, a shorter stroke across
            double reach = Math.min(1, t / 35.0), L = crit ? 7 : 5;
            int c = t < 50 ? 0 : t < 130 ? 1 : t < 200 ? 3 : 5;
            line(g, -ux * L, -uy * L, ux * L, uy * L, reach, c, t < 140 ? 5 : -1);
            double r2 = Math.max(0, Math.min(1, (t - 15) / 35.0)), L2 = L * 0.6;
            if (r2 > 0) line(g, -nx * L2, -ny * L2, nx * L2, ny * L2, r2, crit && t < 90 ? 8 : c, -1);
        }
        // Blood: crimson drops with a hot highlight, sprayed and falling
        int ns = kind == Kind.DEBT ? 14 : kind == Kind.BURST ? 12 : crit ? 9 : 6;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 50 + q);
            double ms = t - 12 * r.applyAsDouble(0), life = 380 + 240 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double vx, vy;
            if (kind == Kind.BURST) {
                double ang = Math.PI * 2 * r.applyAsDouble(2), sp = 6 + 4 * r.applyAsDouble(3);
                vx = Math.cos(ang) * sp;
                vy = Math.sin(ang) * sp + 2;
            } else {
                double spread = (r.applyAsDouble(2) - 0.5) * (kind == Kind.DEBT ? 3 : 1.8);
                double dx = ux + nx * spread, dy = uy + ny * spread, dl = Math.hypot(dx, dy);
                double sp = 4.5 + 4.5 * r.applyAsDouble(3);
                vx = dx / dl * sp;
                vy = dy / dl * sp + 3;
            }
            PixelGrid.Bit b = new PixelGrid.Bit(vx, vy, 0, 2.2, 12, 0, 0);
            double px = b.x(ms), py = b.y(ms), f = ms / life;
            boolean big = i % 3 == 0;
            g.set(x(px), y(py), f < 0.3 ? 8 : f < 0.7 ? 9 : 10);
            if (big || f < 0.4) g.set(x(px), y(py + 1), f < 0.5 ? 9 : 10);
            if (big) g.set(x(px + 1), y(py), f < 0.6 ? 10 : 11);
        }
        // Pale wisps curling up off the cut
        int nd = kind == Kind.CUT ? 3 : 4;
        for (int i = 0; i < nd; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 70 + q);
            double ms = t - 40 - 40 * r.applyAsDouble(0), life = 320 + 200 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double f = ms / life, sx = (r.applyAsDouble(2) - 0.5) * 8;
            for (int j = 0; j < 3; j++) {
                double ff = Math.max(0, f - j * 0.06);
                g.set(x(sx + Math.sin(ff * 8 + i) * 2), y(2 + ff * 10), ff < 0.3 ? 1 : ff < 0.65 ? 3 : 5);
            }
        }
        // The hit point, over everything
        if (t < 80) {
            g.set(x(0), y(0), kind == Kind.CUT ? 0 : 8);
            if (t < 50) {
                int c = kind == Kind.CUT ? 1 : 9;
                g.set(x(1), y(0), c);
                g.set(x(-1), y(0), c);
                g.set(x(0), y(1), c);
                g.set(x(0), y(-1), c);
            }
        }
    }
}
