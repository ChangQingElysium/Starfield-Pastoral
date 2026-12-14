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
 * Where the claymore lands (大剑/设计.md, 命中), hand-drawn boards. A blade hit opens a notch along the cut ({@link #NOTCH}):
 * a bright wedge with an ink shadow, two sparks flying on; it cools and closes from its tail. Fold-back's first cut
 * leaves a thin bright line ({@link #OUT_LINE}) with a glint. The return presses a heavy V ({@link #PRESS_V}, a crit one
 * deeper): two bright lines closing on an ink seam, with steel shavings ({@link ClaymoreArt#SHAVINGS}) thrown all
 * round. A staggered target keeps shedding shavings that drift down its front. Drawn for a cut running across; turned
 * for one running up or down.
 */
public final class FoldHitBurst extends KnifeBoard {
    public enum Kind { NOTCH, OUT, PRESS, STAGGER }

    /** Edge white, bright steel, steel, mid steel, cool steel, dark steel, back face, ink, white; then glint and filing dust. */
    static final int[] PAL = {0xF4F6FA, 0xD2DAE8, 0xAEB8D2, 0x8894B8, 0x64709A, 0x465070, 0x2E3248, 0x1C1E30, 0xFFFFFF,
            0xE2F4FF, 0xB8BCC6, 0xFFE9AE};
    /** ClaymoreArt's keys W L S D Y as indices into {@link #PAL}. */
    private static final int[] ART = {0, 1, 3, 5, 11};
    /** W bright steel, L light, S mid, D deep, k ink. */
    private static final String[] NOTCH = {
            "WWWWWWWWLLS..",
            "kLLLLSSSSDk..",
            ".kkDDDDDkk...",
            "...kkkkk....."};
    private static final String[] OUT_LINE = {
            "..........Y..........",
            "WWWWWWWWWWWWWWWWLLSS.",
            ".kkkkkkkkkkkkkkkkk..."};
    private static final String[] PRESS_V = {
            "W...............W",
            "WW.............WW",
            ".WWL.........LWW.",
            "..kWWL.....LWWk..",
            "...kWWL...LWWk...",
            "....kWWLkLWWk....",
            ".....kWWkWWk.....",
            "......kWWWk......",
            ".......kWk.......",
            "........k........"};
    /** Shaving flights, (u, v) per 100 ms. */
    private static final int[][] FLIGHTS = {{5, 3}, {-4, 4}, {6, -1}, {-5, 1}, {2, 5}, {-2, -3}, {7, 2}, {-6, -1}};
    private static final int MAX = 24;
    private static final List<FoldHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;
    /** STAGGER only: where the target's box is now (null once it is gone), and its half width, top and bottom in texels from there. */
    @org.jetbrains.annotations.Nullable private java.util.function.Supplier<Vec3> follow;
    private float spread, top, bottom;

    private FoldHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new FoldHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
    }

    /**
     * Shavings that keep curling down off a staggered target for {@code ms}: {@code follow} gives the box centre each
     * frame; they fall from {@code top} to {@code bottom} blocks about it, spread over {@code halfWidth} blocks.
     */
    public static void stagger(java.util.function.Supplier<Vec3> follow, double nowMs, float halfWidth, float top, float bottom, long seed) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        FoldHitBurst b = new FoldHitBurst(follow.get(), nowMs, new Vector3f(1, 0, 0), (int) (seed ^ seed >>> 32), false, false, Kind.STAGGER);
        b.follow = follow;
        b.spread = Math.min(26, halfWidth * 16 / 0.7f);
        b.top = Math.min(28, top * 16 / 0.7f);
        b.bottom = Math.max(-28, bottom * 16 / 0.7f);
        ACTIVE.add(b);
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
    Vec3 origin() {
        return follow != null ? follow.get() : origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return kind == Kind.STAGGER ? 2900 : kind == Kind.PRESS ? 900 : 420;
    }

    @Override
    float scale() {
        return kind == Kind.PRESS ? 0.85f : 0.7f;
        // STAGGER is 0.7 too: its texel numbers are scaled to match
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        if (kind == Kind.STAGGER) return;
        boolean big = kind == Kind.PRESS;
        if (age < 80) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, big ? 0.24f : 0.11f, 0,
                0xFFFFFF, (big ? 0.5f : crit ? 0.3f : 0.18f) * (float) Math.exp(-age / (big ? 24 : 18)));
        float gl = big ? 320 : 160;
        if (age < gl) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, big ? 0.45f : 0.2f, 0,
                0xE2F4FF, (big ? 0.16f : 0.07f) * (1 - age / gl));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        turn = Math.abs(cuty) > Math.abs(cutx);
        su = (turn ? cuty : cutx) >= 0 ? 1 : -1;
        switch (kind) {
            case NOTCH -> notch(g, t);
            case OUT -> outLine(g, t);
            case STAGGER -> fall(g, t);
            default -> press(g, t);
        }
    }

    private boolean turn;
    private int su = 1;

    private void put(PixelGrid g, double u, double v, int c) {
        u *= su;
        g.set(x(turn ? v : u), y(turn ? u : v), c);
    }

    private int tone(char ch, int t) {
        return switch (ch) {
            case 'W' -> t < 50 ? 8 : t < 150 ? 0 : 2;
            case 'L' -> t < 150 ? 1 : 3;
            case 'S' -> 3;
            case 'D' -> 5;
            case 'Y' -> 11;
            default -> 7;
        };
    }

    private void grid(PixelGrid g, String[] rows, int t, double reach, double eat) {
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++)
            for (int q = 0; q < w; q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.' || q > reach * w || q < eat * w) continue;
                put(g, q - (w - 1) / 2.0, (h - 1) / 2.0 - r, tone(ch, t));
            }
    }

    /** The notch: opens end to end, cools, closes from its tail; sparks fly on. */
    private void notch(PixelGrid g, int t) {
        grid(g, NOTCH, t, Math.min(1, t / 40.0), Math.max(0, (t - 200) / 200.0));
        sparks(g, t, crit ? 4 : 2);
    }

    /** The first cut's thin line and its glint. */
    private void outLine(PixelGrid g, int t) {
        grid(g, OUT_LINE, t, Math.min(1, t / 50.0), Math.max(0, (t - 220) / 200.0));
        if (t < 90) for (int i = -2; i <= 2; i++) {
            put(g, i, 1, Math.abs(i) <= 1 ? 8 : 9);
            put(g, 0, 1 + i, Math.abs(i) <= 1 ? 8 : 9);
        }
    }

    /** The return's press: the V closes in from its arms; shavings fly all round. */
    private void press(PixelGrid g, int t) {
        String[] rows = PRESS_V;
        int skip = crit ? 0 : 1;
        int h = rows.length - skip;
        for (int r = 0; r < h; r++) {
            String row = rows[r + skip];
            int w = row.length();
            double closed = t < 120 ? 0 : Math.min(w / 2.0, (t - 120) / 500.0 * w / 2);
            for (int q = 0; q < w; q++) {
                char ch = row.charAt(q);
                double u = q - (w - 1) / 2.0;
                if (ch == '.' || Math.abs(u) > w / 2.0 - closed) continue;
                put(g, u, (h - 1) / 2.0 - r, tone(ch, t));
            }
        }
        shavings(g, t, crit ? 8 : 6);
    }

    private void sparks(PixelGrid g, int t, int n) {
        for (int i = 0; i < n; i++) {
            double ms = t - 20 - 15 * i;
            if (ms < 0 || ms > 220) continue;
            int[] f = FLIGHTS[Math.floorMod(i + seed, 8)];
            double k = ms / 100, u = Math.abs(f[0]) * k + 6, v = f[1] * k * 0.6 - k * k;
            put(g, u, v, ms < 120 ? 11 : 4);
        }
    }

    private void shavings(PixelGrid g, int t, int n) {
        for (int i = 0; i < n; i++) {
            double ms = t - 60 - 12 * i;
            if (ms < 0 || ms > 520) continue;
            int[] f = FLIGHTS[Math.floorMod(i + seed, 8)];
            double k = ms / 100, u = f[0] * k * 1.2, v = f[1] * k - 1.4 * k * k;
            sprite(g, ClaymoreArt.SHAVINGS[Math.floorMod(i + seed, ClaymoreArt.SHAVINGS.length)], u, v);
        }
    }

    private void sprite(PixelGrid g, String[] sp, double u, double v) {
        for (int r = 0; r < sp.length; r++)
            for (int q = 0; q < sp[r].length(); q++) {
                char ch = sp[r].charAt(q);
                if (ch != '.') put(g, u + q, v - r, ART[ClaymoreArt.KEYS.indexOf(ch)]);
            }
    }

    /** A staggered target sheds a shaving every third of a second, drifting down its front, swaying. */
    private void fall(PixelGrid g, int t) {
        turn = false;
        su = 1;
        for (int k = 0; k < 6; k++) {
            double ms = t - 330 * k - 120;
            if (ms < 0 || ms > 1100) continue;
            double sx = (h32(k, 51, seed) - 0.5) * 2 * spread, sy = top - 3 * h32(k, 52, seed);
            double fallen = (top - bottom) * ms / 1100;
            double sway = Math.sin(ms / 160.0 + k) * 1.5;
            if (ms > 900 && h32(k, 57, seed) < (ms - 900) / 200) continue;
            sprite(g, ClaymoreArt.SHAVINGS[Math.floorMod(k + seed, ClaymoreArt.SHAVINGS.length)], sx + sway, sy - fallen);
        }
    }
}
