package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.ForgePixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the tempered broadsword lands, like a hammer on hot iron. A short hot cut (white, then
 * orange, red, iron) and a fan of sparks thrown along the cut that arc down and go out, with a flake
 * or two of black scale knocked off. The quench cut opens one long glowing seam and throws more
 * sparks. The quench blast bursts sparks all round and lets off steam: pale puffs that swell and
 * rise. A billet hits with a heavy cross and sparks; the fire ring licks a target with a few embers.
 * Under the pixels: a short warm flash and an orange glow.
 */
public final class ForgeHitBurst extends KnifeBoard {
    public enum Kind { CUT, QUENCH, BLAST, BILLET, RING }

    /** The blade's heat colours, then steam: white, grey, dark grey. */
    private static final int[] PAL = new int[ForgePixels.PAL.length + 3];
    static {
        System.arraycopy(ForgePixels.PAL, 0, PAL, 0, ForgePixels.PAL.length);
        PAL[12] = 0xF4F0EA;
        PAL[13] = 0xC8C2BC;
        PAL[14] = 0x8E8884;
    }

    private static final int MAX = 24;
    private static final List<ForgeHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private ForgeHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new ForgeHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return kind == Kind.BLAST ? 1100 : kind == Kind.RING ? 520 : 760;
    }

    @Override
    float scale() {
        return kind == Kind.BLAST ? 1.45f : kind == Kind.QUENCH || kind == Kind.BILLET ? 1.2f : kind == Kind.RING ? 0.8f : 1;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        boolean big = kind == Kind.BLAST || kind == Kind.QUENCH || kind == Kind.BILLET;
        float k = kind == Kind.BLAST ? 1.5f : big ? 1.25f : kind == Kind.RING ? 0.7f : crit ? 1.15f : 1;
        if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.22f * k, 0,
                0xFFF0C8, (crit || big ? 0.65f : 0.42f) * (float) Math.exp(-age / 20));
        if (kind == Kind.QUENCH && age < 220) {
            float px = scale() / 16, L = 12 * px * Math.min(1, age / 50f);
            Vector3f u = new Vector3f(cut).normalize();
            Vector3f view = new Vector3f(right).cross(up);
            Vector3f a = new Vector3f(u).mul(-L).add(at), b = new Vector3f(u).mul(L).add(at);
            SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add()), m, a, b, view, 0.12f, 0xFFB040, 0.5f * (1 - age / 220f));
        }
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 90) SoftFx.billboard(glow, m, at, right, up, 0.26f * k, 0, 0xFFD890, 0.3f * (float) Math.exp(-age / 30));
        float gl = kind == Kind.BLAST ? 420 : 260;
        if (age < gl) SoftFx.billboard(glow, m, at, right, up, 0.44f * k, 0, 0xFF7A20, (big ? 0.3f : 0.18f) * (1 - age / gl));
    }

    private void line(PixelGrid g, double x0, double y0, double x1, double y1, double reach, int col, int under) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        for (double s = 0; s <= len * reach; s += 0.5) {
            double f = s / len, px = x0 + (x1 - x0) * f, py = y0 + (y1 - y0) * f;
            if (under >= 0) g.set(x(px), y(py - 1), under);
            g.set(x(px), y(py), col);
        }
    }

    /** A heat colour by how far it has cooled, 0 hot to 1 cold. */
    private static int heat(double f) {
        return f < 0.12 ? 0 : f < 0.3 ? 1 : f < 0.5 ? 2 : f < 0.68 ? 3 : f < 0.84 ? 4 : 5;
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux;
        // Steam off the quench: pale puffs that swell, rise and thin out (drawn first, under the sparks)
        if (kind == Kind.BLAST) {
            for (int i = 0; i < 7; i++) {
                final int ii = i;
                java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 90 + q);
                double ms = t - 60 - 120 * r.applyAsDouble(0), life = 600 + 300 * r.applyAsDouble(1);
                if (ms < 0 || ms >= life) continue;
                double f = ms / life, cx = (r.applyAsDouble(2) - 0.5) * 12 + Math.sin(f * 3 + i) * 1.5, cy = -2 + f * 14 + r.applyAsDouble(3) * 3;
                double rad = 1.2 + f * 2.6;
                int col = f < 0.35 ? 12 : f < 0.7 ? 13 : 14;
                for (int dy = -3; dy <= 3; dy++) {
                    for (int dx = -3; dx <= 3; dx++) {
                        double d = Math.hypot(dx, dy * 1.15);
                        if (d > rad) continue;
                        if (f > 0.55 && h32(dx + 9 * i, dy, seed + (int) (f * 6)) < (f - 0.55) * 1.8) continue;
                        g.set(x(cx + dx), y(cy + dy), d > rad - 1 && col < 14 ? col + 1 : col);
                    }
                }
            }
        }
        if (kind == Kind.QUENCH) {
            // One long glowing seam: white lip, orange core, red beneath; it cools as it closes
            if (t < 460) {
                double reach = Math.min(1, t / 50.0), L = 12;
                int lip = t < 70 ? 0 : t < 180 ? 1 : 2, core = t < 130 ? 1 : t < 280 ? 2 : 3, under = t < 220 ? 4 : 5;
                for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                    double f = (s + L) / (2 * L), thick = Math.sin(f * Math.PI) * 1.5;
                    double px = ux * s, py = uy * s;
                    g.set(x(px + nx * thick), y(py + ny * thick), lip);
                    g.set(x(px), y(py), core);
                    g.set(x(px - nx * thick), y(py - ny * thick), under);
                }
            }
        } else if (kind == Kind.BILLET) {
            // A heavy square cross where the billet struck, cooling
            if (t < 300) {
                double reach = Math.min(1, t / 30.0), L = 5;
                int c = heat(t / 300.0);
                line(g, -L, -L, L, L, reach, c, -1);
                line(g, -L, L, L, -L, reach, c, -1);
                line(g, -L + 1, -L, L + 1, L, reach, t < 120 ? 2 : 5, -1);
            }
        } else if (kind == Kind.CUT && t < 280) {
            // The short hot cut, a shorter stroke across
            double reach = Math.min(1, t / 35.0), L = crit ? 7 : 5;
            int c = heat(t / 280.0);
            line(g, -ux * L, -uy * L, ux * L, uy * L, reach, c, t < 150 ? 5 : -1);
            double r2 = Math.max(0, Math.min(1, (t - 15) / 35.0)), L2 = L * 0.55;
            if (r2 > 0) line(g, -nx * L2, -ny * L2, nx * L2, ny * L2, r2, c, -1);
        }
        // Sparks: a hot head with a short tail, thrown and pulled down, cooling as they go
        int ns = kind == Kind.BLAST ? 18 : kind == Kind.QUENCH || kind == Kind.BILLET ? 12 : kind == Kind.RING ? 4 : crit ? 10 : 7;
        for (int i = 0; i < ns; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 50 + q);
            double ms = t - 10 * r.applyAsDouble(0), life = 260 + 260 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            double vx, vy;
            if (kind == Kind.BLAST) {
                double ang = Math.PI * 2 * (i + r.applyAsDouble(2) * 0.6) / ns, sp = 9 + 6 * r.applyAsDouble(3);
                vx = Math.cos(ang) * sp;
                vy = Math.sin(ang) * sp + 3;
            } else if (kind == Kind.RING) {
                vx = (r.applyAsDouble(2) - 0.5) * 4;
                vy = 5 + 4 * r.applyAsDouble(3);
            } else {
                double spread = (r.applyAsDouble(2) - 0.5) * (kind == Kind.CUT ? 2.0 : 3.0);
                double dx = ux + nx * spread, dy = uy + ny * spread, dl = Math.hypot(dx, dy);
                double sp = 7 + 7 * r.applyAsDouble(3);
                vx = dx / dl * sp;
                vy = dy / dl * sp + 4;
            }
            PixelGrid.Bit b = new PixelGrid.Bit(vx, vy, 0, 1.6, 16, 0, 0);
            double f = ms / life, px = b.x(ms), py = b.y(ms);
            int head = f < 0.25 ? 0 : f < 0.55 ? 1 : f < 0.8 ? 2 : 3;
            for (int j = 2; j >= 1; j--) {
                double back = Math.max(0, ms - j * 18);
                g.set(x(b.x(back)), y(b.y(back)), Math.min(5, head + j + 1));
            }
            g.set(x(px), y(py), head);
        }
        // Black scale knocked off the iron, tumbling down
        int nf = kind == Kind.CUT ? (crit ? 3 : 2) : kind == Kind.RING ? 0 : 4;
        for (int i = 0; i < nf; i++) {
            final int ii = i;
            java.util.function.IntToDoubleFunction r = q -> h32(ii, seed, 70 + q);
            double ms = t - 20 - 30 * r.applyAsDouble(0), life = 420 + 200 * r.applyAsDouble(1);
            if (ms < 0 || ms >= life) continue;
            PixelGrid.Bit b = new PixelGrid.Bit((r.applyAsDouble(2) - 0.5) * 6 + nx * 3, 3 + 3 * r.applyAsDouble(3), 0, 2.4, 22, 0, 0);
            double px = b.x(ms), py = b.y(ms);
            g.set(x(px), y(py), 7);
            if (((int) (ms / 70) + i) % 2 == 0) g.set(x(px + 1), y(py), 6);
            else g.set(x(px), y(py + 1), 6);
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
