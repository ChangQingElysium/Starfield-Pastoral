package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the insect head lands (昆虫头/设计.md, 命中), hand-drawn boards from {@link InsectArt}. A blade hit leaves two
 * crossing jaw marks ({@code BITE}), teal and violet, white at the cross, closing in from their tips; a crit throws a ring
 * of hex cells. A dash leaves a long skim mark with wing scales trailing behind it. The eye stance opens a compound eye
 * at the local player's blade tip that shimmers between two frames; its empowered hit flares the eye white and blows a
 * ring of hex cells out and back, and the vulnerability it leaves is a honeycomb of facets laid over the target, lit
 * from the middle out, going out cell by cell in its last second. Drawn for a cut running across; turned for one
 * running up or down.
 */
public final class InsectHitBurst extends KnifeBoard {
    public enum Kind { BITE, EYE, LATTICE, EYE_FLASH, SKIM }

    /** White, mint, teal, mid teal, blue, indigo, violet, dark violet, light rose, rose, dark rose, ink, bone. */
    static final int[] PAL = {0xFFFFFF, 0xB4ECCC, 0x6CC8B4, 0x3E9CA8, 0x3870A0, 0x5A5AB0, 0x8A6FC4, 0x4A2F6E, 0xF0A2A2,
            0xC8587E, 0x8A3062, 0x1A1430, 0xFFE6D8};
    /** Scale flights, (u, v) per 100 ms. */
    private static final int[][] FLIGHTS = {{-5, 2}, {-4, -2}, {-6, 1}, {-3, 3}, {-7, -1}, {-5, -3}};
    private static final int MAX = 24;
    private static final List<InsectHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;
    @Nullable private Supplier<Vec3> follow;
    private float life;
    /** LATTICE: half width and half height in texels. */
    private float hw, hh;

    private InsectHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
        life = switch (kind) {
            case BITE -> 380;
            case EYE_FLASH -> 520;
            case SKIM -> 420;
            default -> 1500;
        };
    }

    private static InsectHitBurst add(InsectHitBurst b) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(b);
        return b;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        add(new InsectHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
    }

    /** The compound eye at the local player's blade tip for {@code ms}; {@code tip} is null while the blade is not drawn. */
    public static void eye(Supplier<Vec3> tip, double nowMs, float ms) {
        ACTIVE.removeIf(b -> {
            if (b.kind != Kind.EYE) return false;
            b.close();
            return true;
        });
        InsectHitBurst b = add(new InsectHitBurst(Vec3.ZERO, nowMs, new Vector3f(1, 0, 0), 7, true, false, Kind.EYE));
        b.follow = tip;
        b.life = ms;
    }

    /** Closes the eye early (the stance ended or was spent). */
    public static void closeEye(double nowMs) {
        for (InsectHitBurst b : ACTIVE) {
            if (b.kind == Kind.EYE && nowMs - b.start < b.life - 160) b.life = (float) (nowMs - b.start + 160);
        }
    }

    /** The facet lattice over a vulnerable target for {@code ms}; {@code follow} gives its box centre, sizes in blocks. */
    public static void lattice(Supplier<Vec3> follow, double nowMs, float ms, float halfWidth, float halfHeight, long seed, boolean own) {
        InsectHitBurst b = add(new InsectHitBurst(follow.get(), nowMs, new Vector3f(1, 0, 0), (int) (seed ^ seed >>> 32), own, false, Kind.LATTICE));
        b.follow = follow;
        b.life = ms;
        b.hw = Math.min(20, halfWidth * 16 / b.scale());
        // a patch over the chest, not the whole body: it marks the target without hiding it for three seconds
        b.hh = Math.min(12, halfHeight * 0.5f * 16 / b.scale());
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.FLASH.add());
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs, float fovScale) {
        KnifeBoard.renderHand(ACTIVE, pose, buffers, camera, nowMs, fovScale);
    }

    @Override
    @Nullable
    Vec3 origin() {
        return follow != null ? follow.get() : origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return life;
    }

    @Override
    float scale() {
        return switch (kind) {
            case EYE -> 0.58f;
            case LATTICE -> 0.8f;
            case EYE_FLASH -> 0.85f;
            default -> 0.7f;
        };
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        switch (kind) {
            case EYE -> {
                float a = Math.min(1, age / 120) * Math.min(1, (life - age) / 160);
                SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.16f, 0, 0xC2A6E8, 0.12f * a);
            }
            case LATTICE -> {
                if (age < 260) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.5f, 0,
                        0xC2A6E8, 0.12f * (1 - age / 260));
            }
            case EYE_FLASH -> {
                if (age < 90) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.3f, 0,
                        0xFFFFFF, 0.55f * (float) Math.exp(-age / 26));
                if (age < 360) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.55f, 0,
                        0xF6B3CE, 0.16f * (1 - age / 360));
            }
            default -> {
                if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.12f, 0,
                        0xFFFFFF, (crit ? 0.32f : 0.2f) * (float) Math.exp(-age / 18));
                if (age < 170) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.22f, 0,
                        0x9FE0E8, 0.07f * (1 - age / 170));
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        turn = Math.abs(cuty) > Math.abs(cutx);
        su = (turn ? cuty : cutx) >= 0 ? 1 : -1;
        sv = 1;
        switch (kind) {
            case BITE -> bite(g, t);
            case EYE -> eye(g, t);
            case LATTICE -> lattice(g, t);
            case EYE_FLASH -> flash(g, t);
            default -> skim(g, t);
        }
    }

    private boolean turn;
    private int su = 1, sv = 1;

    private void put(PixelGrid g, double u, double v, int c) {
        u *= su;
        v *= sv;
        g.set(x(turn ? v : u), y(turn ? u : v), c);
    }

    private static int idx(char ch) {
        return InsectArt.IDX[InsectArt.KEYS.indexOf(ch)];
    }

    /** A grid centred on (u, v), drawn upright; {@code keep} picks which cells show. */
    private void grid(PixelGrid g, String[] rows, double u, double v, CellTest keep) {
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++)
            for (int q = 0; q < w; q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.' || !keep.test(q, r, w, h)) continue;
                put(g, u + q - (w - 1) / 2.0, v + (h - 1) / 2.0 - r, idx(ch));
            }
    }

    private interface CellTest {
        boolean test(int q, int r, int w, int h);
    }

    /** Two crossing jaw marks closing in from their tips, white at the cross; they go from the tips back in. */
    private void bite(PixelGrid g, int t) {
        double in = Math.min(1, t / 60.0), out = Math.max(0, (t - 170) / 200.0);
        grid(g, InsectArt.BITE, 0, 0, (q, r, w, h) -> {
            double d = Math.abs(q - (w - 1) / 2.0) / ((w - 1) / 2.0);
            return d >= 1 - in && d <= 1 - out;
        });
        if (crit && t < 200) for (int k = 0; k < 6; k++) {
            double a = Math.PI / 3 * k + 0.5, r = 3 + t / 25.0;
            grid(g, InsectArt.HEX, Math.cos(a) * r, Math.sin(a) * r * 0.8, (q, rr, w, h) -> t < 140 || (q + rr + 1) % 2 == 0);
        }
    }

    /** The compound eye at the blade tip: opens from its middle row, shimmers between two frames, closes the same way. */
    private void eye(PixelGrid g, int t) {
        double open = Math.min(Math.min(1, t / 120.0), Math.max(0, (life - t) / 160.0));
        String[] f = (t / 160) % 2 == 0 ? InsectArt.EYE : InsectArt.EYE2;
        grid(g, f, 0, 0, (q, r, w, h) -> Math.abs(r - (h - 1) / 2.0) <= open * (h / 2.0));
    }

    /**
     * The facet lattice over a vulnerable target: hand-drawn cells laid as a honeycomb across the box, lit from the
     * middle out; in the last second they go out cell by cell.
     */
    private void lattice(PixelGrid g, int t) {
        turn = false;
        su = 1;
        int cols = (int) (hw * 2 / 5) + 1, rows = (int) (hh * 2 / 3) + 1;
        for (int j = 0; j < rows; j++)
            for (int i = 0; i < cols; i++) {
                double u = -hw + i * 5 + (j % 2) * 2.5 + 2.5, v = hh - j * 3 - 2;
                double far = Math.hypot(u / Math.max(1, hw), v / Math.max(1, hh));
                if (far > 1.05) continue;
                if (t < far * 260) continue;
                double end = life - 1000 + 900 * h32(i, j, seed);
                if (t > end) continue;
                boolean lit = t < far * 260 + 90 || (t / 400 + i * 3 + j) % 7 == 0;
                grid(g, InsectArt.CELL, u, v, (q, r, w, h) -> true);
                if (lit) {
                    put(g, u - 0.5, v + 0.5, 1);
                    put(g, u + 0.5, v + 0.5, 0);
                }
            }
    }

    /** The empowered hit: the eye flares white, a ring of hex cells blows out and draws back, fading. */
    private void flash(PixelGrid g, int t) {
        if (t < 220) {
            String[] f = InsectArt.EYE;
            int h = f.length, w = f[0].length();
            for (int r = 0; r < h; r++)
                for (int q = 0; q < w; q++) {
                    char ch = f[r].charAt(q);
                    if (ch == '.') continue;
                    int c = t < 70 && ch != 'K' ? 0 : idx(ch);
                    put(g, q - (w - 1) / 2.0, (h - 1) / 2.0 - r, c);
                }
        }
        double r = t < 160 ? 4 + t / 16.0 : 14 - (t - 160) / 60.0;
        for (int k = 0; k < 6; k++) {
            double a = Math.PI / 3 * k;
            int kk = k;
            grid(g, InsectArt.HEX, Math.cos(a) * r, Math.sin(a) * r * 0.85,
                    (q, rr, w, h) -> t < 300 || h32(q * 7 + rr, kk, seed) > (t - 300) / 220.0);
        }
    }

    /** The dash: a long skim mark along the cut, scales trailing off behind it. */
    private void skim(PixelGrid g, int t) {
        double in = Math.min(1, t / 50.0), out = Math.max(0, (t - 180) / 220.0);
        grid(g, InsectArt.SKIM, 0, 0, (q, r, w, h) -> q <= in * w && q >= out * w);
        for (int k = 0; k < (crit ? 6 : 4); k++) {
            double ms = t - 30 - 20 * k;
            if (ms < 0 || ms > 360) continue;
            int[] f = FLIGHTS[Math.floorMod(k + seed, FLIGHTS.length)];
            double kk = ms / 100;
            String[] sc = InsectArt.SCALES[Math.floorMod(k + seed, InsectArt.SCALES.length)];
            grid(g, sc, -6 + f[0] * kk, f[1] * kk - 0.6 * kk * kk, (q, r, w, h) -> ms < 280 || (q + r) % 2 == 0);
        }
    }
}
