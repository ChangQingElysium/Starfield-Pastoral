package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The meowmere's hit boards, all from {@link MeowArt}'s hand-drawn sprites.
 *
 * <p>A blade hit is a cat's swipe: three claw cuts drawn from their tips along the swing, a white core each with
 * cyan, pink or lilac on its upper side; they peel from their tails. A paw print pops in where the cuts end (small
 * then whole), twinkles come up one after another round the cut, and two tufts of cream fur float down. A crit puts a
 * prism star behind it all: eight rays shoot out from the heart, then the heart goes out and the tips fly on; a ring
 * of prism dashes opens round it in two frames and breaks up.
 *
 * <p>A cat hit (the pounce) is the prism star with the whole paw print pressed into its heart, the ring, and the
 * twinkles; bigger than a blade hit. The soft light under them is the only smooth part.
 */
public final class MeowHitBurst extends KnifeBoard {
    public enum Kind { CLAW, POUNCE }

    private static final int MAX = 24;
    private static final List<MeowHitBurst> ACTIVE = new ArrayList<>();
    /** Twinkles round a hit: along the cut (u), across it (v), and when each comes up. Hand-set. */
    private static final int[][] TWINKLES = {{-8, 4, 0}, {3, 6, 50}, {9, -4, 25}, {-3, -6, 90}, {6, 1, 120}, {-10, -2, 150}};
    private static final int[][] POUNCE_TWINKLES = {{-11, 7, 30}, {12, 5, 60}, {9, -10, 0}, {-8, -9, 90}, {0, 13, 120},
            {14, -2, 150}, {-14, 0, 45}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private MeowHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new MeowHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs,
            boolean ownInHand) {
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
        return kind == Kind.POUNCE ? 560 : crit ? 520 : 460;
    }

    @Override
    float scale() {
        return kind == Kind.POUNCE ? 0.6f : crit ? 0.54f : 0.52f;
    }

    @Override
    int[] palette() {
        return MeowArt.HIT_PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float big = kind == Kind.POUNCE ? 1.2f : crit ? 1 : 0.7f;
        int hue = MeowArt.HUE_LIGHT[Math.floorMod(seed, 5)];
        if (age < 80) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.12f * big + 0.05f, 0,
                0xFFFFFF, (0.2f + 0.14f * big) * (float) Math.exp(-age / 24));
        if (age < 300) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.3f * big, 0, hue,
                0.1f * big * (1 - age / 300));
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        if (t < 0) return;
        boolean turn = Math.abs(cy) > Math.abs(cx);
        int su = (turn ? cy : cx) >= 0 ? 1 : -1;
        if (kind == Kind.POUNCE) {
            rays(g, t, turn, su, 0, 0);
            ring(g, t - 40);
            if (t < 420) sprite(g, t < 50 ? MeowArt.PAW_SMALL : MeowArt.PAW, 0, 0, 1, 0);
            twinkles(g, t, POUNCE_TWINKLES, su);
            return;
        }
        if (crit) {
            // The star bursts where the claws end, at the swing's leading side, not over the cuts
            rays(g, t - 30, turn, su, 9, 3);
            ring(g, t - 60);
        }
        claw(g, t, turn, su);
        if (t > 40 && t < 380) sprite(g, t < 90 ? MeowArt.PAW_SMALL : MeowArt.PAW, 11, -4, su, 0);
        twinkles(g, t, TWINKLES, su);
        // Two tufts of fur float down from the cut
        if (t > 60 && t < 440) {
            int fall = (t - 60) / 45;
            sprite(g, MeowArt.TUFT, -6 + fall / 3, -1 - fall, su, 0);
            if (t > 110) sprite(g, MeowArt.TUFT, 4 - fall / 4, -3 - (t - 110) / 45, su, 0);
        }
    }

    /** The three claw cuts: drawn from the leading tip back in 50 ms, held, then peeled from the tails. */
    private void claw(PixelGrid g, int t, boolean turn, int su) {
        String[] rows = MeowArt.CLAW;
        int w = rows[0].length(), cu = w / 2, cv = rows.length / 2;
        double drawn = t / 50.0 * w, peeled = t > 230 ? (t - 230) / 190.0 * w : -1;
        for (int r = 0; r < rows.length; r++)
            for (int q = 0; q < w; q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.') continue;
                // The tips are at the right (the swing's leading side); the tails peel from the left
                if (w - 1 - q > drawn || q < peeled) continue;
                char use = ch == 'W' && t > 200 ? '1' : ch;
                put(g, (q - cu) * su, cv - r, turn, MeowArt.index(use, 0));
            }
    }

    /** The prism star: rays shoot out over 60 ms, hold, then the heart goes out and only the tips fly on. */
    private void rays(PixelGrid g, int t, boolean turn, int su, int ou, int ov) {
        if (t < 0 || t > 340) return;
        String[] rows = MeowArt.RAYS;
        int c = rows.length / 2;
        double reach = t / 60.0 * c, hollow = t > 140 ? (t - 140) / 200.0 * c * 1.2 : -1;
        int fly = t > 140 ? (t - 140) / 50 : 0;
        for (int r = 0; r < rows.length; r++)
            for (int q = 0; q < rows[r].length(); q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.') continue;
                int du = q - c, dv = c - r, d = Math.max(Math.abs(du), Math.abs(dv));
                if (d > reach || d < hollow) continue;
                put(g, (ou + du + Integer.signum(du) * fly) * su, ov + dv + Integer.signum(dv) * fly, turn, MeowArt.index(ch, 0));
            }
    }

    /** The ring of prism dashes: the small frame, then the wide broken one. */
    private void ring(PixelGrid g, int t) {
        if (t < 0 || t > 300) return;
        sprite(g, t < 110 ? MeowArt.BOING_2 : MeowArt.BOING_3, 0, 0, 1, 0);
    }

    private void twinkles(PixelGrid g, int t, int[][] list, int su) {
        for (int i = 0; i < list.length; i++) {
            int[] tw = list[i];
            int at = t - tw[2];
            if (at < 0 || at >= 330) continue;
            sprite(g, MeowArt.TWINKLE[at / 55], tw[0], tw[1], su, Math.floorMod(seed + i, 5));
        }
    }

    /** Draws a hand grid upright on the board, centred at ({@code u} along the swing, {@code v} up). */
    private void sprite(PixelGrid g, String[] rows, int u, int v, int su, int hue) {
        int cu = rows[0].length() / 2, cv = rows.length / 2;
        for (int r = 0; r < rows.length; r++)
            for (int q = 0; q < rows[r].length(); q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.') continue;
                g.set((int) Math.floor(x(u * su + q - cu)), (int) Math.floor(y(v + cv - r)), MeowArt.index(ch, hue));
            }
    }

    private void put(PixelGrid g, int u, int v, boolean turn, int c) {
        g.set((int) Math.floor(x(turn ? v : u)), (int) Math.floor(y(turn ? u : v)), c);
    }
}
