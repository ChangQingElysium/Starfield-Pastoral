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
 * Where the silver saber lands (银刀/设计.md, 命中): a thin crescent, a cold white rim over silver and a blue-grey
 * shadow inside ({@link #MOON}), white for the first 40 ms, then cooling, its horns drawing in last; two bright points
 * slide off along it. A crit draws a longer crescent ({@link #MOON_LONG}) with a short one facing it
 * ({@link #MOON_SHORT}) and a bigger cold flash. A foldback strike also flashes a ring of twelve dial ticks round the
 * contact ({@link #DIAL}), the pocket watch's face. Drawn for a cut running across, turned for one running up or down.
 */
public final class SilverHitBurst extends KnifeBoard {
    public enum Kind { CUT, FOLD }

    /** 0 white, 1 ice, 2 silver, 3 mid silver, 4 blue-grey, 5 sapphire. */
    private static final int[] PAL = {0xFFFDF6, 0xE6EBF2, 0xC8D0E0, 0x8E98B2, 0x4E5870, 0x6A9CE8};
    private static final String KEYS = "WISMDB";
    private static final int MAX = 24;
    private static final List<SilverHitBurst> ACTIVE = new ArrayList<>();
    private static final String[] MOON = {
            "....IWWWI....",
            "..IWWSSSWWI..",
            ".IWSSDDDSSWI.",
            "IWSD.....DSWI",
            "WS.........SW"};
    private static final String[] MOON_LONG = {
            "......IWWWI......",
            "...IIWWSSSWWII...",
            "..IWSSSDDDSSSWI..",
            ".IWSDD.....DDSWI.",
            "IWSD.........DSWI",
            "WS.............SW"};
    private static final String[] MOON_SHORT = {
            "..IWWWI..",
            ".IWSSSWI.",
            "WSD...DSW"};
    private static final String[] DIAL = {
            ".......W.......",
            "....I..W..I....",
            "...............",
            "...............",
            ".I...........I.",
            "...............",
            "...............",
            "WW...........WW",
            "...............",
            "...............",
            ".I...........I.",
            "...............",
            "...............",
            "....I..W..I....",
            ".......W......."};
    /** The two bright points sliding off along the crescent (cells from the centre, y up), at 0, 60, 120, 180 ms. */
    private static final int[][] GLIDE = {{0, 2}, {2, 2}, {4, 1}, {6, -1}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final boolean crit, fold;

    private SilverHitBurst(Vec3 origin, double start, Vector3f cut, boolean own, boolean crit, boolean fold) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.crit = crit;
        this.fold = fold;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new SilverHitBurst(origin, nowMs, cut, own, crit, kind == Kind.FOLD));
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
        return crit || fold ? 400 : 340;
    }

    @Override
    float scale() {
        return crit || fold ? 1.0f : 0.85f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float life = crit ? 90 : 45;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.3f : 0.14f, 0,
                0xE6EBF2, (crit ? 0.34f : 0.18f) * (1 - age / life));
    }

    private boolean turn;
    private int sv;

    private void put(PixelGrid g, double u, double v, int i) {
        double x = turn ? v : u, y = turn ? u : v;
        g.put((int) Math.floor(x(x)), (int) Math.floor(y(y)), i);
    }

    /** Draws grid {@code rows} centred at (0, {@code cv}); {@code flip} turns it upside down; horns beyond {@code reach} are gone. */
    private void grid(PixelGrid g, String[] rows, double cv, boolean flip, boolean white, int cool, double reach) {
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++) {
            for (int k = 0; k < w; k++) {
                int i = KEYS.indexOf(rows[r].charAt(k));
                if (i < 0) continue;
                double u = k - (w - 1) / 2.0, v = (h - 1) / 2.0 - r;
                if (Math.abs(u) > reach) continue;
                if (white) i = 0;
                else if (i <= 1) i = Math.min(3, i + cool);
                put(g, u, (flip ? -v : v) * sv + cv, i);
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        turn = Math.abs(cy) > Math.abs(cx);
        // the crescent bulges the way the blade was moving
        sv = (turn ? cx : cy) >= 0 ? 1 : -1;
        boolean white = t < 40;
        int cool = t < 120 ? 0 : t < 220 ? 1 : 2;
        double reach = t < 200 ? 99 : 9 * (1 - (t - 200) / (lifeMs() - 220));
        // the dial ring of a foldback strike, round the contact
        if (fold && t >= 50 && t < 230) {
            boolean dim = t >= 140;
            for (int r = 0; r < DIAL.length; r++) {
                for (int k = 0; k < DIAL[r].length(); k++) {
                    int i = KEYS.indexOf(DIAL[r].charAt(k));
                    if (i < 0) continue;
                    put(g, k - 7, 7 - r, dim ? i + 2 : i);
                }
            }
        }
        if (t < lifeMs() - 20) {
            if (crit) {
                grid(g, MOON_LONG, sv, false, white, cool, reach);
                if (t >= 30) grid(g, MOON_SHORT, -2 * sv, true, t < 70, cool, reach * 0.6);
            } else {
                grid(g, MOON, 0, false, white, cool, reach);
            }
        }
        // two bright points sliding off along the crescent
        if (t >= 20 && t < 200) {
            int seg = Math.min(2, (t - 20) / 60);
            double f = Math.min(1, (t - 20 - seg * 60) / 60.0);
            double u = GLIDE[seg][0] + (GLIDE[seg + 1][0] - GLIDE[seg][0]) * f, v = GLIDE[seg][1] + (GLIDE[seg + 1][1] - GLIDE[seg][1]) * f;
            int i = t < 120 ? 0 : 2;
            put(g, u, v * sv, i);
            put(g, -u, v * sv, i);
        }
    }
}
