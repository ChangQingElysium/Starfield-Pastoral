package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.CrystalPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the crystal dagger lands. A plain hit pops a small solid crystal that breaks at once into
 * four chips dropping away, with a small glint at the middle. The crystal
 * layer's stab leaves a long thin cross with a little crust of crystal where the lines meet. The
 * burst, when four layers are spent, throws four solid shards out on the diagonals and a ring of
 * fine facets. Under the pixels: a small cold flash.
 */
public final class CrystalHitBurst extends KnifeBoard {
    public enum Kind { CUT, LAYER, BURST }

    private static final int MAX = 24;
    private static final List<CrystalHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private CrystalHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new CrystalHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return kind == Kind.BURST ? 760 : 600;
    }

    @Override
    float scale() {
        return kind == Kind.BURST ? 1.0f : kind == Kind.LAYER ? 0.85f : 0.75f;
    }

    @Override
    int[] palette() {
        return CrystalPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = kind == Kind.BURST ? 1.4f : kind == Kind.LAYER ? 1.15f : crit ? 1.05f : 0.85f;
        if (age < 60) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.18f * k, 0,
                0xF0FFFF, (crit || kind != Kind.CUT ? 0.6f : 0.4f) * (float) Math.exp(-age / 18));
        if (kind == Kind.LAYER && age < 180) {
            float px = scale() / 16, L = 13 * px * Math.min(1, age / 40f);
            Vector3f u = new Vector3f(cut).normalize();
            Vector3f view = new Vector3f(right).cross(up);
            Vector3f a = new Vector3f(u).mul(-L).add(at), b = new Vector3f(u).mul(L).add(at);
            SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add()), m, a, b, view, 0.08f, 0x9CF3EE, 0.45f * (1 - age / 180f));
        }
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        float gl = kind == Kind.BURST ? 320 : 200;
        if (age < gl) SoftFx.billboard(glow, m, at, right, up, 0.3f * k, 0, 0x7CCCE0, (kind == Kind.CUT ? 0.14f : 0.24f) * (1 - age / gl));
    }

    private void line(PixelGrid g, double x0, double y0, double x1, double y1, double reach, int col) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        for (double s = 0; s <= len * reach; s += 0.5) {
            double f = s / len;
            g.set(x(x0 + (x1 - x0) * f), y(y0 + (y1 - y0) * f), col);
        }
    }

    /** A small filled diamond: light on its upper left, dark on its lower right. */
    private void gem(PixelGrid g, double cx, double cy, int r, boolean slim, double fade) {
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                double d = slim ? Math.abs(dx) * 2 + Math.abs(dy) : Math.abs(dx) + Math.abs(dy);
                if (d > r) continue;
                int c = d >= r - 0.5 ? (dx + dy <= 0 ? 1 : 6) : dx - dy < 0 ? 2 : dx - dy == 0 ? 3 : 5;
                if (fade > 0.6) c = Math.min(7, c + 1);
                g.set(x(cx + dx), y(cy + dy), c);
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        if (kind == Kind.CUT) {
            // A small solid crystal that pops, then breaks into four chips that drop away
            int r = crit ? 3 : 2;
            if (t < 55) gem(g, 0, 0, t < 25 ? r - 1 : r, false, 0);
            else if (t < 340) {
                double f = (t - 55) / 285.0, d = 1.5 + 5 * (1 - Math.pow(1 - f, 2));
                int c = f < 0.25 ? 1 : f < 0.55 ? 3 : f < 0.8 ? 5 : 6;
                for (int e = 0; e < 4; e++) {
                    double sx = (e & 1) == 0 ? 1 : -1, sy = (e & 2) == 0 ? 1 : -1;
                    double cx = sx * d, cy = sy * d - f * f * 6;
                    g.set(x(cx), y(cy), c);
                    g.set(x(cx - sx), y(cy), Math.min(7, c + 1));
                    if (crit) g.set(x(cx), y(cy - sy), Math.min(7, c + 1));
                }
            }
        } else if (kind == Kind.LAYER) {
            // The long thin cross, and a crust of crystal where it meets
            if (t < 300) {
                double reach = Math.min(1, t / 35.0), L = 12;
                int c = t < 40 ? 0 : t < 110 ? 3 : t < 200 ? 4 : 6;
                line(g, -ux * L, -uy * L, ux * L, uy * L, reach, c);
                double r2 = Math.max(0, Math.min(1, (t - 20) / 35.0)), L2 = 4;
                if (r2 > 0) line(g, -nx * L2, -ny * L2, nx * L2, ny * L2, r2, c);
            }
            if (t > 30 && t < 460) gem(g, 0, 0, t < 120 ? 2 : 3, false, (t - 30) / 430.0);
        } else {
            // Four solid shards out on the diagonals, turning as they go, and a ring of fine facets
            if (t < 560) {
                double f = t / 560.0, d = 3 + 11 * (1 - Math.pow(1 - f, 2));
                for (int e = 0; e < 4; e++) {
                    double a = Math.PI / 4 + e * Math.PI / 2;
                    gem(g, Math.cos(a) * d, Math.sin(a) * d - f * f * 3, f < 0.7 ? 3 : 2, ((int) (t / 60) + e) % 2 == 0, f);
                }
            }
            if (t < 360) {
                double f = t / 360.0, rr = 4 + 12 * f;
                for (int i = 0; i < 16; i++) {
                    if (f > 0.5 && (i * 5 % 16) < (f - 0.5) * 32) continue;
                    double a = Math.PI * 2 * i / 16 + 0.2;
                    g.set(x(Math.cos(a) * rr), y(Math.sin(a) * rr), f < 0.3 ? 0 : f < 0.6 ? 3 : 5);
                }
            }
        }
        // Chips: single facets falling, cooling from white to blue
        int ns = kind == Kind.BURST ? 8 : kind == Kind.LAYER ? 6 : crit ? 4 : 2;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 50 + q);
            double ms = t - 10 * r.applyAsDouble(0), life = 300 + 220 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double ang = Math.PI * 2 * r.applyAsDouble(2), sp = 5 + 5 * r.applyAsDouble(3);
            PixelGrid.Bit b = new PixelGrid.Bit(Math.cos(ang) * sp + ux * 2, Math.sin(ang) * sp + 3, 0, 1.8, 16, 0, 0);
            double f = ms / life;
            g.set(x(b.x(ms)), y(b.y(ms)), f < 0.3 ? 0 : f < 0.6 ? 2 : 5);
        }
        // The glint at the middle, over everything
        if (t < 80) {
            int arm = kind == Kind.CUT ? 1 : t < 40 ? 3 : 2;
            g.set(x(0), y(0), 0);
            for (int j = 1; j <= arm; j++) {
                int c = j == 1 ? 0 : 1;
                g.set(x(j), y(0), c);
                g.set(x(-j), y(0), c);
                g.set(x(0), y(j), c);
                g.set(x(0), y(-j), c);
            }
        }
    }
}
