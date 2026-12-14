package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the cutlass lands (弯刀/设计.md, 命中): a hand-drawn splash, frame by frame, always upright. A white burst
 * ({@link #BURST}), then a crown of short water columns ({@link #CROWN}), then the crown falls apart into drops
 * ({@link #FALL}) and leaves a ring of foam ({@link #RING}); it cools a step after 200 ms. A crit throws a wider crown
 * with drops further out; a crescent slash hit leans the whole splash the way the wave was going. Under it a short
 * sea-green flash. The drops off a crescent hit are {@link CurlWaveFx}'s.
 */
public final class WaneHitBurst extends KnifeBoard {
    public enum Kind { CUT, CRESCENT }

    /** The sea ramp: deep violet to foam white (as the wave and the swing). */
    private static final int[] PAL = {0x16183E, 0x1B3264, 0x1C5384, 0x23799E, 0x3A9FB0, 0x6CC4C0, 0xA8E4D8, 0xEEF8F0};
    private static final int MAX = 24;
    private static final List<WaneHitBurst> ACTIVE = new ArrayList<>();
    private static final String[] BURST = {
            "......7......",
            "....77777....",
            "...7766677...",
            "....76667....",
            "......6......"};
    private static final String[] CROWN = {
            ".7...7.7...7.",
            ".6..76.67..6.",
            ".65.65.56.56.",
            "..6566666565.",
            "...5544455..."};
    private static final String[] FALL = {
            "7...........7",
            "....7...7....",
            ".6.........6.",
            "..5.6...6.5..",
            "...5544455..."};
    private static final String[] RING = {
            "..7.......7..",
            "...7.6.6.7...",
            "....54445...."};
    /** A crit's far drops, (u, v) from the centre, shown with the crown and the fall. */
    private static final int[][] FAR = {{-8, 4}, {8, 5}, {-7, 7}, {7, 6}, {0, 8}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final boolean crit, crescent;

    private WaneHitBurst(Vec3 origin, double start, Vector3f cut, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.crit = crit;
        this.crescent = kind == Kind.CRESCENT;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new WaneHitBurst(origin, nowMs, cut, own, crit, kind));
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
        return crit || crescent ? 420 : 360;
    }

    @Override
    float scale() {
        return crit || crescent ? 1.0f : 0.85f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float life = crit ? 90 : 50;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.3f : 0.16f, 0,
                0x6CC4C0, (crit ? 0.3f : 0.18f) * (1 - age / life));
    }

    private int lean;

    /** Grid {@code rows} with its bottom row at {@code v0}, centred; {@code wide} spreads it a cell each side. */
    private void grid(PixelGrid g, String[] rows, int v0, boolean wide, int cool) {
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++) {
            int up = h - 1 - r;
            for (int k = 0; k < w; k++) {
                char ch = rows[r].charAt(k);
                if (ch == '.') continue;
                int u = k - w / 2;
                if (wide) u += Integer.signum(u) * (up >= 2 ? 1 : 0);
                u += lean * up / 2;
                g.put((int) Math.floor(x(u)), (int) Math.floor(y(v0 + up)), Math.max(1, ch - '0' - cool));
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        lean = crescent ? (cx >= 0 ? 1 : -1) : 0;
        int cool = t < 200 ? 0 : 1;
        if (t < 60) grid(g, BURST, -2, crit, 0);
        else if (t < 160) grid(g, CROWN, -2, crit, 0);
        else if (t < 260) grid(g, FALL, -3, crit, cool);
        else if (t < lifeMs() - 20) grid(g, RING, -3, crit, cool + (t > lifeMs() - 80 ? 1 : 0));
        if (crit && t >= 60 && t < 260) {
            int fall = t < 160 ? 0 : (t - 160) / 30;
            for (int[] d : FAR) g.put((int) Math.floor(x(d[0] + Integer.signum(d[0]) * fall / 2)), (int) Math.floor(y(d[1] - 2 - fall)),
                    t < 160 ? 7 : 6);
        }
    }
}
