package com.stardew.craft.client.weapon.glow;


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
 * The iron dirk's pixel boards: creases, as if the hit folded the air like paper. A blade hit draws one crease along
 * the cut, two texels thick, white in the middle to steel at the ends, with a narrow dark line on the hollow side; a
 * triangle of shadow folds up on the other side, its outer edge a line of cold steel, and lies back down. A crit
 * crosses two creases with flaps on opposite sides and spits a few iron filings. The shadow-fold thrust's crease is
 * larger and holds longer.
 */
public final class IronDirkHitBurst extends KnifeBoard {
    public enum Kind { CREASE, CRIT, THRUST }

    /** White, frost, pale steel, steel; blue iron, dark iron, ink; shadow 1–4 dark to light, cold-steel rim. */
    static final int[] PAL = {0xFFFFFF, 0xE9EEF4, 0xC6CED8, 0x98A2AF, 0x6E7A8C, 0x4C5466, 0x262A36, 0x2D2748,
            0x39325A, 0x463F6C, 0x554F7F, 0x98A3C0};
    private static final int MAX = 32;
    private static final List<IronDirkHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;

    private IronDirkHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new IronDirkHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind));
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
            case CREASE -> 380;
            case CRIT -> 480;
            case THRUST -> 600;
        };
    }

    @Override
    float scale() {
        return kind == Kind.THRUST ? 0.85f : kind == Kind.CRIT ? 0.7f : 0.6f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float big = kind == Kind.THRUST ? 1.2f : kind == Kind.CRIT ? 1 : 0.7f;
        if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.12f * big + 0.05f, 0,
                0xFFFFFF, (0.2f + 0.15f * big) * (float) Math.exp(-age / 22));
        if (age < 200) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.25f * big, 0,
                0xC6CED8, 0.08f * big * (1 - age / 200));
    }

    /**
     * Hand-drawn folds: a crease line (W white, F frost, P pale steel; B blue iron under it) with a flap of
     * shadow standing up on it (e cold rim, c, b, a shadow ink, light to dark), drawn for a cut running across.
     */
    private static final String[] FOLD = {
            "............e..........",
            "...........ecb.........",
            "..........ecbba........",
            ".........ecbbaaa.......",
            "........ecbcbaaaa......",
            ".......ecbbcbaaaaa.....",
            "PPFFFWWWWWWWWWWWWWFFFPP",
            "....BB.BBB.BBBB.BBB...."};
    private static final String[] THRUST_FOLD = {
            "................e..................",
            "...............ecb.................",
            "..............ecbba................",
            ".............ecbbaaa...............",
            "............ecbcbaaaa..............",
            "...........ecbbcbbaaaa.............",
            "..........ecbcbbcbaaaaa............",
            ".........ecbbcbbcbaaaaaa...........",
            "PPPFFFFWWWWWWWWWWWWWWWWWWWWWFFFFPPP",
            "...BBB.BBBBB.BBBB.BBBBBB.BBBB.BB..."};
    /** Filing flights, (u, v) texels per 100 ms. */
    private static final int[][] FLIGHTS = {{6, 5}, {-5, 6}, {7, 1}, {-7, 2}, {3, 8}, {-3, 7}};

    private boolean turn;
    private int su = 1;

    private void put(PixelGrid g, boolean tn, double u, double v, int c) {
        u *= su;
        g.set(x(tn ? v : u), y(tn ? u : v), c);
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        turn = Math.abs(cy) > Math.abs(cx);
        su = (turn ? cy : cx) >= 0 ? 1 : -1;
        switch (kind) {
            case CREASE -> fold(g, t, FOLD, turn, 0);
            case CRIT -> {
                fold(g, t, FOLD, turn, 0);
                fold(g, t - 30, FOLD, !turn, 0);
                filings(g, t);
            }
            case THRUST -> fold(g, t, THRUST_FOLD, turn, 100);
        }
    }

    /**
     * One fold: the line draws out from the middle, the flap stands up row by row by 90 ms, holds, lies back down, and
     * the line goes from its ends.
     */
    private void fold(PixelGrid g, int t, String[] rows, boolean tn, int hold) {
        if (t < 0) return;
        double life = 300 + hold;
        int line = rows.length - 2, mid = rows[0].length() / 2;
        double reach = t / 4.0 + 1, thin = t > life * 0.55 ? (t - life * 0.55) / (life * 0.45) * mid : 0;
        double rise = t < 90 ? t / 90.0 : t < life * 0.5 ? 1 : Math.max(0, 1 - (t - life * 0.5) / (life * 0.3));
        for (int r = 0; r < rows.length; r++) {
            int d = line - r;
            if (d > 0 && d > rise * line) continue;
            for (int q = 0; q < rows[r].length(); q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.') continue;
                int du = Math.abs(q - mid);
                if (d <= 0 && (du > reach || du > mid - thin)) continue;
                if (d < 0 && t > life * 0.7) continue;
                put(g, tn, q - mid, d, switch (ch) {
                    case 'W' -> 0; case 'F' -> 1; case 'P' -> 2; case 'B' -> 5;
                    case 'e' -> 11; case 'c' -> 10; case 'b' -> 9; default -> 8; });
            }
        }
    }

    /** A few iron filings, two texels each, bright on top, flung out on hand-set flights and falling. */
    private void filings(PixelGrid g, int t) {
        for (int i = 0; i < FLIGHTS.length; i++) {
            double ms = t - 8 * i;
            if (ms < 0 || ms > 360) continue;
            int[] f = FLIGHTS[Math.floorMod(i + (int) seed, FLIGHTS.length)];
            double k = ms / 100, px = f[0] * k, py = f[1] * k - 1.2 * k * k;
            g.set(x(px), y(py), ms < 150 ? 2 : 3);
            g.set(x(px + 1), y(py), 3);
            g.set(x(px), y(py - 1), 5);
        }
    }
}
