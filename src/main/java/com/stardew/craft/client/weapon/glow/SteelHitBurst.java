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
 * Where the steel smallsword's point goes in (钢制轻剑/设计.md, 命中): a small dark hole with four short cracks of
 * unequal length ({@link #HIT}), white for 50 ms, steel after, the cracks drawing back into the hole from their tips;
 * a thin steel ring runs out from it in three hand-drawn sizes and breaks up by 200 ms. A crit cracks longer with a
 * fork ({@link #HIT_CRIT}), sends two rings, flashes a white star for 80 ms and knocks two steel chips loose
 * ({@link SteelSkillFx#hitChips}). Under the pixels only a short cold glow. The riposte's mark is {@link SteelSkillFx}'s.
 */
public final class SteelHitBurst extends KnifeBoard {
    public enum Kind { CUT, RIPOSTE }

    /** 0 white, 1 ice, 2 light steel, 3 steel, 4 deep steel, 5 the hole. */
    private static final int[] PAL = {0xF4F8FC, 0xDCE6F0, 0xB8C4D6, 0x8C9AB4, 0x5A6684, 0x262A3C};
    private static final String KEYS = "WISMDK";
    private static final int MAX = 24;
    private static final List<SteelHitBurst> ACTIVE = new ArrayList<>();
    /** The puncture, drawn for a cut running across (turned for one running up or down); the middle cell is the hole. */
    private static final String[] HIT = {
            "......S......",
            "......I......",
            ".....MDM.....",
            "...SIDKDIIS..",
            ".....MDM.....",
            "......M......",
            "............."};
    private static final String[] HIT_CRIT = {
            "........S......S.",
            "........I.....S..",
            ".......SI....I...",
            ".......MDM..I....",
            "..SIIIIDKDIII....",
            ".......MDM.......",
            "........I........",
            "........S........",
            "................."};
    /** The ring running out: three sizes, each more broken and dimmer. */
    private static final String[][] RINGS = {
            {"..SIIIS..",
             ".S.....S.",
             "S.......S",
             "I.......I",
             "I.......I",
             "I.......I",
             "S.......S",
             ".S.....S.",
             "..SIIIS.."},
            {"....SMMMS....",
             "..M.......M..",
             ".M.........M.",
             ".............",
             "M...........M",
             "M...........M",
             "M...........M",
             "M...........M",
             "M...........M",
             ".............",
             ".M.........M.",
             "..M.......M..",
             "....SMM.S...."},
            {"......D.DDD......",
             "...D.........D...",
             "..D...........D..",
             ".................",
             "D...............D",
             ".................",
             "D................",
             "D...............D",
             "D...............D",
             "................D",
             "D................",
             ".................",
             "D...............D",
             ".................",
             "..D...........D..",
             "...D.........D...",
             "......DDD.D......"}};
    private static final int[] RING_MS = {0, 60, 130, 200};
    private static final String[] STAR = {
            "....I....",
            "....W....",
            "....W....",
            "...IWI...",
            "IWWWWWWWI",
            "...IWI...",
            "....W....",
            "....I....",
            "........."};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;

    private SteelHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (kind == Kind.RIPOSTE) return;
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new SteelHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit));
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
        return crit ? 420 : 360;
    }

    @Override
    float scale() {
        return crit ? 0.5f : 0.42f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float life = crit ? 80 : 50;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.26f : 0.13f, 0,
                0xDCE6F0, (crit ? 0.32f : 0.16f) * (1 - age / life));
    }

    /** Draws grid {@code g} centred on the board; {@code turn} swaps rows and columns (a cut running up or down). */
    private static void grid(PixelGrid p, String[] g, boolean turn, int forceWhite, double reach, int fade) {
        int h = g.length, w = g[0].length();
        for (int r = 0; r < h; r++) {
            for (int k = 0; k < w; k++) {
                int i = KEYS.indexOf(g[r].charAt(k));
                if (i < 0) continue;
                double du = k - (w - 1) / 2.0, dv = (h - 1) / 2.0 - r;
                if (i != 5 && Math.abs(du) + Math.abs(dv) > reach) continue;
                if (forceWhite > 0 && i < 5) i = 0;
                if (i < 5) i = Math.min(4, i + fade);
                double u = turn ? dv : du, v = turn ? du : dv;
                p.put((int) Math.floor(x(u)), (int) Math.floor(y(v)), i);
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        boolean turn = Math.abs(cy) > Math.abs(cx);
        // the rings, under the cracks
        for (int n = 0; n < (crit ? 2 : 1); n++) {
            int ms = t - 70 * n;
            if (ms < 0 || ms >= RING_MS[3]) continue;
            int f = ms < RING_MS[1] ? 0 : ms < RING_MS[2] ? 1 : 2;
            grid(g, RINGS[f], false, 0, 99, n);
        }
        // the puncture: white, then steel; the cracks draw back from their tips from 200 ms, the hole goes at the end
        String[] hit = crit ? HIT_CRIT : HIT;
        double reach = t < 200 ? 99 : 9 * (1 - (t - 200) / 120.0);
        if (t < lifeMs() - 40) grid(g, hit, turn, t < 50 ? 1 : 0, reach, t > 140 ? 1 : 0);
        if (crit && t < 80) grid(g, STAR, false, 0, 99, 0);
    }
}
