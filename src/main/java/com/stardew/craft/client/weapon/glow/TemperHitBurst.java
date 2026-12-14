package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the steel falchion lands (钢刀/设计.md, 命中), hand-drawn boards. A cut is a slanted notch: a white core with a
 * pale gold lip, gold and bronze under it, violet and an ink shadow below, opening from its middle and going from its
 * ends; a crit's is longer and throws a spark off each end. The carving line's damage is a small cluster of sparks at
 * the feet; the echo's burst a cross-shaped notch with sparks flying out all round, cooling gold to bronze to violet.
 * Drawn for a cut running across; turned for one running up or down.
 */
public final class TemperHitBurst extends KnifeBoard {
    public enum Kind { CUT, CRIT, DOT, BURST }

    /** White, cool white; pale gold, gold, deep gold; bronze, violet, blue; steel light, mid; deep blue, ink, peacock. */
    static final int[] PAL = {0xFFFFFF, 0xF2F4F7, 0xFFF3C4, 0xF3DE9A, 0xDDB45E, 0xB9784A, 0x8A4F8E, 0x3E4FA6, 0xD5D9E0,
            0xA9AFBA, 0x263066, 0x1C2033, 0x4C8FB8};
    /** W white, w cool white, H pale gold, h gold, g deep gold, b bronze, v violet, u blue, s steel, k ink. */
    private static final String KEYS = "WwHhgbvusk";
    private static final int[] IDX = {0, 1, 2, 3, 4, 5, 6, 7, 8, 11};
    private static final String[] CUT = {
            "hHWWWWWWWWHh.",
            ".bghhHHHhgbv.",
            "..vvbbbbbvu..",
            "....kkkkk...."};
    private static final String[] CRIT = {
            "hHWWWWWWWWWWWWHh.",
            ".bghhHHHHHHHhgbv.",
            "..vvbbbgbbbbbvu..",
            "....kkkkkkkkk...."};
    private static final String[] DOT = {
            "...H...",
            ".h.W.h.",
            "..HWH..",
            ".b.h.b.",
            "...v..."};
    private static final String[] CROSS = {
            ".....W.....",
            ".....H.....",
            ".....h.....",
            "....bhb....",
            ".....g.....",
            "WHhhgWghhHW",
            ".....g.....",
            "....bhb....",
            ".....h.....",
            ".....H.....",
            ".....W....."};
    /** Spark flights, (u, v) per 100 ms; a spark cools pale gold to gold to bronze to violet. */
    private static final int[][] FLIGHTS = {{7, 3}, {6, -2}, {-6, 4}, {-7, -1}, {2, 7}, {-3, 6}, {4, -5}, {-2, -6}};
    private static final int[] SPARK = {2, 3, 5, 6};
    private static final int MAX = 32;
    private static final List<TemperHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;

    private TemperHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new TemperHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind));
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
        return origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return switch (kind) {
            case CUT -> 420;
            case CRIT -> 560;
            case DOT -> 360;
            case BURST -> 620;
        };
    }

    @Override
    float scale() {
        return switch (kind) {
            case DOT -> 0.6f;
            case BURST -> 0.9f;
            default -> 0.75f;
        };
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float big = kind == Kind.CRIT || kind == Kind.BURST ? 1 : kind == Kind.DOT ? 0.45f : 0.7f;
        if (age < 80) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.16f * big + 0.06f, 0,
                0xFFFFFF, (0.2f + 0.2f * big) * (float) Math.exp(-age / 22));
        if (age < 260) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.3f * big + 0.1f, 0,
                0xF3DE9A, 0.1f * big * (1 - age / 260));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        turn = Math.abs(cuty) > Math.abs(cutx);
        su = (turn ? cuty : cutx) >= 0 ? 1 : -1;
        switch (kind) {
            case CUT -> notch(g, t, CUT, 0);
            case CRIT -> notch(g, t, CRIT, 2);
            case DOT -> {
                grid(g, DOT, 0, 0, t < 200 || (t / 60) % 2 == 0, -1);
                sparks(g, t, 3, 0.6);
            }
            default -> {
                double in = Math.min(1, t / 60.0), out = Math.max(0, (t - 260) / 300.0);
                grid(g, CROSS, 0, 0, true, 5 * in, 5 * out);
                sparks(g, t, 8, 1.2);
            }
        }
    }

    private boolean turn;
    private int su = 1;

    private void put(PixelGrid g, double u, double v, int c) {
        u *= su;
        g.set(x(turn ? v : u), y(turn ? u : v), c);
    }

    private void grid(PixelGrid g, String[] rows, double u0, double v0, boolean show, double reach) {
        grid(g, rows, u0, v0, show, reach, 0);
    }

    /** {@code reach} &lt; 0 shows the whole grid; otherwise only cells within it of the middle, beyond {@code eaten}. */
    private void grid(PixelGrid g, String[] rows, double u0, double v0, boolean show, double reach, double eaten) {
        if (!show) return;
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++)
            for (int q = 0; q < w; q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.') continue;
                double u = q - (w - 1) / 2.0, v = (h - 1) / 2.0 - r;
                double d = Math.max(Math.abs(u), Math.abs(v));
                if (reach >= 0 && (d > reach || d < eaten)) continue;
                put(g, u0 + u, v0 + v, IDX[KEYS.indexOf(ch)]);
            }
    }

    /** A notch: opens from its middle out in 50 ms, then goes from its ends in. */
    private void notch(PixelGrid g, int t, String[] rows, int sparks) {
        int w = rows[0].length(), h = rows.length;
        double half = (w - 1) / 2.0, open = half * Math.min(1, t / 50.0), gone = half * Math.max(0, 1 - (t - 200) / 220.0);
        for (int r = 0; r < h; r++)
            for (int q = 0; q < w; q++) {
                char ch = rows[r].charAt(q);
                double u = q - half;
                if (ch == '.' || Math.abs(u) > Math.min(open, gone)) continue;
                int c = IDX[KEYS.indexOf(ch)];
                if (t > 260 && c <= 3) c += 1;
                put(g, u, (h - 1) / 2.0 - r, c);
            }
        if (sparks > 0) sparks(g, t, sparks, 0.9);
    }

    private void sparks(PixelGrid g, int t, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double ms = t - 20 - 12 * i;
            if (ms < 0 || ms > 380) continue;
            int[] f = FLIGHTS[Math.floorMod(i * 3 + seed, FLIGHTS.length)];
            double k = ms / 100 * speed;
            double u = f[0] * k, v = f[1] * k - 0.8 * k * k;
            int c = SPARK[Math.min(3, (int) (ms / 95))];
            put(g, u, v, c);
            if (ms < 160) put(g, u - Math.signum(f[0]), v - Math.signum(f[1]) * 0.5, c);
        }
    }
}
