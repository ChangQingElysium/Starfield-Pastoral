package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.ForestPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the forest sword lands, a branch lashes through a clump of leaves: a cream midrib whips
 * across the target along the cut and dries to a broken gold-and-green welt; a handful of
 * hand-drawn leaves fly off the way the blade went, slow down and tumble (a new facing every 60 ms,
 * big leaves showing their dark backs), turning yellow and brown before they go; a few green chips
 * scatter first. Crits flash a cream cross; crits and skill blows throw more and bigger leaves.
 * The soft light under it is the only smooth part.
 *
 * <p>Mirrors {@code paintForestHit} and {@code forestHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/forest_paint.js}. Unlike the other boards, later paint
 * covers earlier paint, as in the preview.
 */
public final class ForestHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<ForestHitBurst> ACTIVE = new ArrayList<>();
    /** Leaves, tip to the upper right (rows run down): 7 outline, 1 vein, 2/3 lit half, 4/5 shaded half, 6 stalk. */
    private static final String[] LEAF_H = {"..7777...", ".7233377.", "611111117", ".7445577.", "..7777..."};
    private static final String[] LEAF_D = {"....777", "...7217", "..72147", ".72147.", ".7147..", "6177...", "6......"};
    private static final String[] LEAF_E = {".7777..", "6111117", ".7557.."};
    private static final String[][] TUMBLE = {LEAF_H, LEAF_D, LEAF_E, reversed(LEAF_D)};
    /** Big leaves: face up, edge on, back up (dark half on top), edge on. */
    private static final String[] BIG_H = {"....77777....", "..772233377..", ".72213313377.", "6111111111117",
            ".74414514577.", "..774455577..", "....77777...."};
    private static final String[] BIG_E = {"..777777777..", "6111111111117", "..775555577.."};
    private static final String[][] BIG_TUMBLE = {BIG_H, BIG_E, reversed(BIG_H), BIG_E};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private ForestHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    private static String[] reversed(String[] rows) {
        String[] out = new String[rows.length];
        for (int i = 0; i < rows.length; i++) out[i] = rows[rows.length - 1 - i];
        return out;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: a skill's or a heavy cut's hit. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new ForestHitBurst(origin, nowMs, cut, seed, own, crit, big));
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
        return 720;
    }

    @Override
    int[] palette() {
        return ForestPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        if (age >= 260) return;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        float k = big ? 1.3f : crit ? 1.15f : 1;
        // A wide green breath of light, then the cream core of the lash
        SoftFx.billboard(out, m, at, right, up, 0.8f * k, 0, 0x86C858, 0.3f * (float) Math.exp(-age / 70));
        if (age < 90) SoftFx.billboard(out, m, at, right, up, 0.34f * k, 0, 0xE6F4A0, 0.6f * (float) Math.exp(-age / 26));
    }

    /** Writes {@code i} at (x, y) over whatever is there. */
    static void put(PixelGrid g, double x, double y, int i) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        if (xi < 0 || yi < 0 || xi >= g.w || yi >= g.h || i < 0) return;
        g.put(xi, yi, i);
    }

    private record Leaf(boolean big, double off, int side, double sp, double spread, double life, int phase, double sway,
            double delay) {}

    private record Chip(double off, double an, double sp, double life) {}

    private record Bits(List<Leaf> leaves, List<Chip> chips) {}

    private Bits bits() {
        if (bits != null) return bits;
        int[] c = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, c[0]++, 151);
        int n = big ? 10 : crit ? 8 : 6, nb = big ? 3 : 2;
        List<Leaf> leaves = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean b = i < nb;
            double off = (r.getAsDouble() - 0.5) * (b ? 10 : 18);
            double sp = (7 + 6 * r.getAsDouble()) * (b ? 0.75 : 1);
            double spread = (r.getAsDouble() - 0.5) * 1.4;
            double life = (380 + 200 * r.getAsDouble()) * (b ? 1.15 : 1);
            int phase = (int) Math.floor(r.getAsDouble() * 4);
            double sway = 1.5 + 2 * r.getAsDouble();
            double delay = r.getAsDouble() * 30;
            leaves.add(new Leaf(b, off, i % 2 == 1 ? -1 : 1, sp, spread, life, phase, sway, delay));
        }
        List<Chip> chips = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            double off = (r.getAsDouble() - 0.5) * 20, an = r.getAsDouble() * Math.PI * 2, sp = 6 + 8 * r.getAsDouble(),
                    life = 110 + 90 * r.getAsDouble();
            chips.add(new Chip(off, an, sp, life));
        }
        return bits = new Bits(leaves, chips);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, nx = -uy, ny = ux, L = 16 * (big ? 1.25 : 1);
        Bits b = bits();
        // The chips, lowest
        for (Chip p : b.chips) {
            if (t >= p.life) continue;
            double q = t / p.life, d = p.sp * (1 - Math.pow(1 - q, 2)) * 1.4;
            put(g, x(ux * p.off + Math.cos(p.an) * d), y(uy * p.off + Math.sin(p.an) * d), q < 0.5 ? 3 : 5);
        }
        // The leaves: thrown along the cut, slowing, then tumbling down
        for (int i = b.leaves.size() - 1; i >= 0; i--) {
            Leaf v = b.leaves.get(i);
            double ms = t - v.delay;
            if (ms < 0 || ms >= v.life) continue;
            double q = ms / v.life;
            double an = Math.atan2(uy, ux) + v.side * (0.15 + 0.75 * Math.abs(v.spread)), ax = Math.cos(an), ay = Math.sin(an);
            PixelGrid.Bit fly = new PixelGrid.Bit(ax * v.sp, ay * v.sp + 2.5, 0, 4.5, 9, 0, 0);
            double x0 = ux * v.off + fly.x(ms) * 0.55 + Math.sin(ms / 90 + v.phase) * v.sway * q, y0 = uy * v.off + fly.y(ms) * 0.55;
            String[] S = (v.big ? BIG_TUMBLE : TUMBLE)[(v.phase + (int) Math.floor(ms / (v.big ? 75 : 60))) % 4];
            boolean flip = ax < 0;
            int cx = v.big ? 6 : 4, cy = S.length / 2;
            for (int r = 0; r < S.length; r++) {
                for (int c = 0; c < S[r].length(); c++) {
                    char ch = S[r].charAt(c);
                    if (ch == '.') continue;
                    int k = ch - '0';
                    int col = q < 0.55 ? k : q < 0.75 ? ForestPixels.YELLOW[k] : q < 0.9 ? ForestPixels.DRY[k] : k < 4 ? 11 : 12;
                    put(g, x(x0 + (flip ? -(c - cx) : c - cx)), y(y0 - (r - cy)), col);
                }
            }
        }
        // The lash
        if (t < 140) {
            double reach = Math.min(1, t / 30.0);
            for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                double f = (s + L) / (2 * L);
                if (t < 40) {
                    put(g, x(ux * s), y(uy * s), f > 0.75 ? 0 : 1);
                    put(g, x(ux * s + nx), y(uy * s + ny), f > 0.75 ? 1 : 9);
                    continue;
                }
                if (((int) Math.floor(s) + t / 20) % 4 == 0 && t > 80) continue;
                if (Math.abs(s) > L * (1 - (t - 40) / 110.0)) continue;
                put(g, x(ux * s), y(uy * s), t < 90 ? 9 : 10);
                put(g, x(ux * s + nx), y(uy * s + ny), t < 90 ? 6 : 7);
            }
        }
        // Crits: a cream cross
        if (crit && t >= 20 && t < 100) {
            int a = t < 60 ? 4 : 2;
            for (int s = -a; s <= a; s++) {
                int c = Math.abs(s) < 1 ? 0 : 1;
                put(g, x(s), y(0), c);
                put(g, x(0), y(s), c);
            }
        }
    }
}
