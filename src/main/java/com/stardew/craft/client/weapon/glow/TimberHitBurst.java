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
 * Where the wooden blade lands (木剑/设计.md, 命中): a blunt knock, not a cut. A warm white blob for 50 ms
 * ({@link #CORE}), then a dent, light rim round a dark middle; a bonk arc runs out ahead of the blow in three
 * hand-drawn sizes ({@link #ARCS}); wood splinters fly off along hand-placed paths ({@link #PATHS}), turning over and
 * dropping. A crit throws more splinters, one leaf, and a bigger warm flash. The blessing's blow gets the plain knock
 * and a leaf; its sapling is {@link TimberSkillFx}'s. Everything is drawn for a blow running right and turned to the
 * real one.
 */
public final class TimberHitBurst extends KnifeBoard {
    public enum Kind { CUT, BLESS }

    /** 0 warm white, 1 pale wood, 2 light, 3 mid, 4 brown, 5 dark; leaf 6 light, 7 mid, 8 dark. */
    private static final int[] PAL = {0xFFF6E0, 0xEAD4A2, 0xD2B07A, 0xB48A56, 0x8E663C, 0x5E3E24, 0xBCD45A, 0x6CA238, 0x2F6A30};
    private static final String KEYS = "WPLMBDGgd";
    private static final int MAX = 24;
    private static final List<TimberHitBurst> ACTIVE = new ArrayList<>();
    /** The knock: the white blob (0–50 ms), the dent (50–150), the dent closing (150–250). */
    private static final String[][] CORE = {
            {"..P..", ".PWP.", "PWWWP", ".PWP.", "..P.."},
            {"..L..", ".LML.", "LMDML", ".LML.", "..L.."},
            {".....", "..M..", ".MDM.", "..M..", "....."}};
    private static final int[] CORE_MS = {0, 50, 150, 250};
    private static final String[] CORE_CRIT = {
            "...P...",
            "..PWP..",
            ".PWWWP.",
            "PWWWWWP",
            ".PWWWP.",
            "..PWP..",
            "...P..."};
    /** The bonk arc ahead of the blow, three sizes, the cell offset of each and its window. */
    private static final String[][] ARCS = {
            {"P.", ".P", ".W", ".W", ".W", ".P", "P."},
            {"L..", ".P.", "..P", "..L", "..L", "..L", "..P", ".P.", "L.."},
            {"M..", "...", "..M", "...", "..M", "...", "..M", "...", "M.."}};
    private static final int[] ARC_DX = {3, 5, 7};
    private static final int[] ARC_MS = {30, 80, 140, 210};
    /** Splinters, two turns each (they flip every 60 ms). */
    private static final String[][][] SPLINTERS = {
            {{"L..", ".M.", "..D"}, {"LBD"}},
            {{"MBD"}, {"M", "B", "D"}},
            {{"L.", ".D"}, {".L", "D."}},
            {{"M", "B", "D"}, {"..M", ".B.", "D.."}}};
    /** Splinter paths, cells from the centre (y up), at {@link #PATH_MS}; the first five fly on every hit. */
    private static final int[][][] PATHS = {
            {{2, 1}, {5, 3}, {8, 4}, {10, 3}, {11, 1}},
            {{2, -1}, {5, -2}, {8, -3}, {10, -5}, {11, -7}},
            {{1, 2}, {3, 5}, {5, 7}, {6, 7}, {7, 5}},
            {{2, 0}, {6, 0}, {9, 0}, {11, -1}, {12, -3}},
            {{0, -2}, {1, -5}, {2, -7}, {3, -8}, {3, -10}},
            {{-1, 2}, {-3, 5}, {-4, 6}, {-5, 5}, {-5, 3}},
            {{2, 2}, {6, 6}, {9, 8}, {11, 8}, {12, 6}},
            {{1, -2}, {4, -6}, {6, -8}, {7, -10}, {7, -12}},
            {{-2, 0}, {-5, 1}, {-7, 1}, {-8, 0}, {-9, -2}}};
    private static final int[] PATH_MS = {0, 60, 120, 200, 300};
    /** The leaf a crit or the blessing knocks loose: four turns, and its path. */
    private static final String[][] LEAF = {{".G.", "Ggd", ".D."}, {"...", "Ggd", ".D."}, {".g.", "gdd", ".D."}, {"..G", ".g.", "D.."}};
    private static final int[][] LEAF_PATH = {{0, 1}, {2, 4}, {4, 6}, {5, 5}, {5, 2}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, leaf;

    private TimberHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, boolean leaf) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.leaf = leaf;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new TimberHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, crit || kind == Kind.BLESS));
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
        return leaf ? 520 : crit ? 400 : 340;
    }

    @Override
    float scale() {
        return crit ? 0.56f : 0.48f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float life = crit ? 90 : 50;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.28f : 0.14f, 0,
                0xFFE8B8, (crit ? 0.34f : 0.18f) * (1 - age / life));
    }

    private boolean turn;
    private int sx, sy;

    /** Puts cell (u, v) of a blow running right, turned to the real blow. */
    private void put(PixelGrid g, double u, double v, int i) {
        double x = turn ? v * -sy : u * sx, y = turn ? u * sy : v;
        g.put((int) Math.floor(x(x)), (int) Math.floor(y(y)), i);
    }

    /** Draws grid {@code rows} centred on cell (cu, cv), {@code dim} steps darker (wood only). */
    private void grid(PixelGrid g, String[] rows, double cu, double cv, int dim) {
        int h = rows.length, w = rows[0].length();
        for (int r = 0; r < h; r++) {
            for (int k = 0; k < w; k++) {
                int i = KEYS.indexOf(rows[r].charAt(k));
                if (i < 0) continue;
                if (i < 6) i = Math.min(5, i + dim);
                put(g, cu + k - (w - 1) / 2.0, cv + (h - 1) / 2.0 - r, i);
            }
        }
    }

    private static double[] along(int[][] path, int t) {
        for (int k = 0; k < PATH_MS.length - 1; k++) {
            if (t < PATH_MS[k + 1]) {
                double f = (t - PATH_MS[k]) / (double) (PATH_MS[k + 1] - PATH_MS[k]);
                return new double[] {path[k][0] + (path[k + 1][0] - path[k][0]) * f, path[k][1] + (path[k + 1][1] - path[k][1]) * f};
            }
        }
        int[] e = path[path.length - 1];
        return new double[] {e[0], e[1] - (t - PATH_MS[PATH_MS.length - 1]) / 40.0};
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        turn = Math.abs(cy) > Math.abs(cx);
        sx = cx >= 0 ? 1 : -1;
        sy = cy >= 0 ? 1 : -1;
        // the bonk arc ahead of the blow
        if (t >= ARC_MS[0] && t < ARC_MS[3]) {
            int f = t < ARC_MS[1] ? 0 : t < ARC_MS[2] ? 1 : 2;
            grid(g, ARCS[f], ARC_DX[f], 0, 0);
        }
        // splinters along their paths, turning over, darker after 200 ms, gone by the end
        int n = crit ? PATHS.length : 5, end = crit ? 380 : 320;
        for (int i = 0; i < n; i++) {
            int ts = t - 10 * (i % 3);
            if (ts < 20 || ts >= end) continue;
            double[] p = along(PATHS[i], ts);
            String[][] s = SPLINTERS[(i + seed) & 3];
            grid(g, s[(ts / 60 + i) & 1], p[0], p[1], ts > 200 ? 1 : 0);
        }
        if (leaf && t >= 30 && t < lifeMs() - 20) {
            double[] p = along(LEAF_PATH, t - 30);
            grid(g, LEAF[(t / 80) & 3], p[0], p[1], 0);
        }
        // the knock itself, on top
        if (crit && t < 70) grid(g, CORE_CRIT, 0, 0, 0);
        else if (t < CORE_MS[3]) grid(g, CORE[t < CORE_MS[1] ? 0 : t < CORE_MS[2] ? 1 : 2], 0, 0, 0);
    }
}
