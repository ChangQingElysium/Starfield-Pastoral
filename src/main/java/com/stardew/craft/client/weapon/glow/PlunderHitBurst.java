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
 * Where the pirate sword lands (海盗剑/设计.md, 命中): a cutlass slash mark. A dark gash on a 2:1 slope, a white lip
 * above it, thicker in the middle and tapering to steel at both ends ({@link #SLASH}); all white for the first 40 ms,
 * then the lip cools and the gash draws in from its ends. A few sparks fly off along the cut. A crit cuts longer
 * ({@link #SLASH_LONG}) with a short cross cut through it ({@link #SLASH_SHORT}, mirrored), an X scar, and a bigger
 * cold flash. The plunder's blow bleeds in the gash; its hook is {@link PlunderSkillFx}'s. Drawn for a cut running
 * right and up, then turned and mirrored to the real one.
 */
public final class PlunderHitBurst extends KnifeBoard {
    public enum Kind { CUT, PLUNDER }

    /** 0 white, 1 ice, 2 steel, 3 mid steel, 4 deep, 5 the gash; blood 6, 7 dark; sparks 8 pale, 9 hot, 10 ember. */
    private static final int[] PAL = {0xF4F6FA, 0xE2E6EE, 0xC2C8D4, 0x9AA2B4, 0x4C5266, 0x1E1E2A, 0xB8243A, 0x6E1424, 0xF8E0A0, 0xF0A040,
            0xA05020};
    private static final String KEYS = "WISMDKRrYOo";
    private static final int MAX = 24;
    private static final List<PlunderHitBurst> ACTIVE = new ArrayList<>();
    private static final String[] SLASH = {
            "...........IIMM",
            ".........WWKK..",
            ".......WWKK....",
            ".....WWKKDD....",
            "...IIKKDD......",
            "...KKDD........",
            ".MM............"};
    private static final String[] SLASH_LONG = {
            "...............IIMM",
            ".............WWKK..",
            "...........WWKK....",
            ".........WWKK......",
            ".......WWKKDD......",
            ".....WWKKDD........",
            "...IIKKDD..........",
            "...KK..............",
            ".MM................"};
    private static final String[] SLASH_SHORT = {
            ".......IIMM",
            ".....WWKK..",
            "...IIKK....",
            "...KKDD....",
            ".MM........"};
    /** Spark paths, cells from the centre (y up, along a cut running right and up), at {@link #SPARK_MS}. */
    private static final int[][][] SPARKS = {
            {{1, 1}, {4, 3}, {6, 4}, {7, 3}},
            {{2, 0}, {5, 1}, {8, 1}, {9, 0}},
            {{0, 1}, {2, 4}, {3, 6}, {3, 5}},
            {{-1, 0}, {-4, 1}, {-6, 1}, {-7, 0}},
            {{1, -1}, {3, -3}, {5, -4}, {6, -6}}};
    private static final int[] SPARK_MS = {0, 50, 110, 180};

    private final Vec3 origin;
    private final Vector3f cut;
    private final boolean crit, blood;

    private PlunderHitBurst(Vec3 origin, double start, Vector3f cut, boolean own, boolean crit, boolean blood) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.crit = crit;
        this.blood = blood;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new PlunderHitBurst(origin, nowMs, cut, own, crit, kind == Kind.PLUNDER));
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
        return crit || blood ? 420 : 340;
    }

    @Override
    float scale() {
        return crit || blood ? 0.56f : 0.48f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float life = crit ? 90 : 45;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.3f : 0.14f, 0,
                0xE2E6EE, (crit ? 0.34f : 0.18f) * (1 - age / life));
    }

    private boolean steep;
    private int sx, sy;

    /** Puts cell (u, v) of a cut running right and up, turned and mirrored to the real cut. */
    private void put(PixelGrid g, double u, double v, int i) {
        double x = steep ? v * sx : u * sx, y = steep ? u * sy : v * sy;
        g.put((int) Math.floor(x(x)), (int) Math.floor(y(y)), i);
    }

    /**
     * Draws a slash grid centred on the board: {@code flip} mirrors it (the cross cut), {@code white} makes it all
     * white, {@code cool} steps the lip down, {@code reach} cells from the centre are kept (the gash drawing in).
     */
    private void slash(PixelGrid g, String[] rows, boolean flip, boolean white, int cool, double reach) {
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++) {
            for (int k = 0; k < w; k++) {
                int i = KEYS.indexOf(rows[r].charAt(k));
                if (i < 0) continue;
                double u = k - (w - 1) / 2.0, v = (h - 1) / 2.0 - r;
                if (Math.abs(u) > reach) continue;
                if (white) i = 0;
                else if (i <= 1) i = Math.min(3, i + cool);
                else if (blood && i == 4) i = 6;
                else if (blood && i == 5 && (k & 1) == 0) i = 7;
                put(g, flip ? -u : u, v, i);
            }
        }
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        steep = Math.abs(cy) > Math.abs(cx);
        sx = cx >= 0 ? 1 : -1;
        sy = cy >= 0 ? 1 : -1;
        boolean big = crit || blood;
        // sparks off along the cut
        int n = crit ? 5 : 3;
        for (int i = 0; i < n; i++) {
            int ts = t - 15 * i;
            if (ts < 10 || ts >= SPARK_MS[3] + 40) continue;
            int seg = ts < SPARK_MS[1] ? 0 : ts < SPARK_MS[2] ? 1 : 2;
            double f = Math.min(1, (ts - SPARK_MS[seg]) / (double) (SPARK_MS[seg + 1] - SPARK_MS[seg]));
            int[] a = SPARKS[i][seg], b = SPARKS[i][seg + 1];
            put(g, a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, 8 + Math.min(2, ts / 70));
        }
        // the mark: white, then the lip cools; the gash draws in from its ends after 200 ms
        boolean white = t < 40;
        int cool = t < 120 ? 0 : t < 220 ? 1 : 2;
        double reach = t < 200 ? 99 : 10 * (1 - (t - 200) / (lifeMs() - 220));
        if (t < lifeMs() - 20) {
            slash(g, big ? SLASH_LONG : SLASH, false, white, cool, reach);
            if (crit && t >= 30) slash(g, SLASH_SHORT, true, t < 70, cool, reach * 0.6);
        }
    }
}
