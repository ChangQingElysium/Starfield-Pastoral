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
 * The wind spire's pixel boards: the cut air. A blade hit draws a wind slit along the cut, two texels thick, and one
 * gust line that peels off beside it, bends round with the swing and ends in a small curl. A crit adds a ring of
 * four short arcs, each curling at its end, like a gust breaking into eddies. The wind-trace thrust draws a wind
 * arrow: two pairs of streams closing in from below to a point on the target, then two streams leaving the point
 * upwards and outwards, each ending in a curl, as the air goes on through behind it.
 */
public final class WindSpireHitBurst extends KnifeBoard {
    public enum Kind { GUST, CRIT, THRUST }

    /** White, foam, pale mint, mint, sea-glass, teal, deep teal. */
    static final int[] PAL = {0xFFFFFF, 0xE6F6F2, 0xC2EAE3, 0x94D6CC, 0x66BDB8, 0x3F95A0, 0x2A6478};
    private static final int MAX = 32;
    private static final List<WindSpireHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;

    private WindSpireHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new WindSpireHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind));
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
            case GUST -> 420;
            case CRIT -> 520;
            case THRUST -> 620;
        };
    }

    @Override
    float scale() {
        return kind == Kind.THRUST ? 0.4f : kind == Kind.CRIT ? 0.72f : 0.6f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float big = kind == Kind.THRUST ? 1.2f : kind == Kind.CRIT ? 1 : 0.7f;
        if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.12f * big + 0.05f, 0,
                0xFFFFFF, (0.18f + 0.14f * big) * (float) Math.exp(-age / 22));
        if (age < 220) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.25f * big, 0,
                0xC2EAE3, 0.08f * big * (1 - age / 220));
    }

    /**
     * Hand-drawn: W white, A foam, B mint, C sea glass, D teal, E deep teal. The gust: a slit along the
     * cut with a gust line wrapping round its far end; the crit adds the same gust turned half round; the thrust is a
     * wind arrow along the cut. Drawn for a cut running across, turned for one running up or down.
     */
    private static final String[] GUST = {
            "..................DCB....",
            "...............CBA...C...",
            "............CBAA......D..",
            "........DCBAA.........C..",
            ".BBAAWWWWWWWWWAAB.....D..",
            "...BAAWWWWWAAB.......DC..",
            "...........CBBA....DC....",
            "..............CBBCD......",
            "........................."};
    private static final String[] ARROW = {
            "WA.................",
            ".BAW...............",
            "..CBAW.............",
            "...DCBAW....DCBA...",
            "....EDCBAW.........",
            "DCBBAAAWWWWWWWWAAB.",
            "....EDCBAW.........",
            "...DCBAW....DCBA...",
            "..CBAW.............",
            ".BAW...............",
            "WA................."};

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        boolean turn = Math.abs(cy) > Math.abs(cx);
        int su = (turn ? cy : cx) >= 0 ? 1 : -1;
        switch (kind) {
            case GUST -> grid(g, t, GUST, turn, su, 1, 420);
            case CRIT -> {
                grid(g, t, GUST, turn, su, 1, 520);
                grid(g, t - 40, GUST, turn, -su, -1, 520);
            }
            case THRUST -> grid(g, t, ARROW, turn, su, 1, 620);
        }
    }

    /** Shows the grid out from its middle in 60 ms, holds, then eats it in from the far ends. */
    private void grid(PixelGrid g, int t, String[] rows, boolean turn, int su, int sv, double life) {
        if (t < 0) return;
        int cu = rows[0].length() / 2, cv = rows.length / 2;
        double reach = t / 60.0 * cu + 1, eaten = t > life * 0.5 ? cu * (1 - (t - life * 0.5) / (life * 0.45)) : 99;
        for (int r = 0; r < rows.length; r++)
            for (int q = 0; q < rows[r].length(); q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.') continue;
                int d = Math.max(Math.abs(q - cu), Math.abs(r - cv));
                if (d > reach || d > eaten) continue;
                int c = switch (ch) { case 'W' -> t < 220 ? 0 : 1; case 'A' -> 1; case 'B' -> 2; case 'C' -> 3; case 'D' -> 4; default -> 5; };
                double u = (q - cu) * su, v = (cv - r) * sv;
                g.set(x(turn ? v : u), y(turn ? u : v), c);
            }
    }
}
