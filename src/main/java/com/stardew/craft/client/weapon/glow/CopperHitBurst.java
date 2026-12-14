package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dwarf dagger's blade hits (「铜脉」): rock splitting along its cleavage with molten copper in the seams. A pixel
 * board on the hit point facing the camera.
 * <ul>
 * <li>Hit: three or four straight cracks from the hit point, each turning a right angle once or twice and shorter
 * towards its tip, laid by hand in {@link #HIT_A} / {@link #HIT_B}. They run out in 50 ms white-hot, cool to orange
 * copper, and break apart from the tips in by 350 ms. A bead of molten copper wells up where they meet and drips.</li>
 * <li>Crit: the other set's two long cracks as well, clear of the junction, where a small dendrite pushes up ({@link #DENDRITE}), cools
 * and breaks into falling pieces by 300 ms; seven copper sparks and a ring of gold flakes fly out.</li>
 * </ul>
 * While a crack is hot it has a dark stone lip so it reads as a split; cooled, it runs thin on its own. Chips of rock and copper beads fly as voxels
 * ({@link CopperOreFx#hit}).
 */
public final class CopperHitBurst extends KnifeBoard {
    public enum Kind { HIT, CRIT }

    /** 0 white gold, 1 pale gold, 2 orange gold, 3 light copper, 4 rose copper, 5 deep copper, 6 plum-brown,
     * 7 stone lip, 8 stone shade. */
    static final int[] PAL = {0xFFF3C8, 0xFFD996, 0xFFB566, 0xE58A5C, 0xC4664A, 0x9A4840, 0x6E2F3A, 0x3A2E36,
            0x5E4E54};
    private static final int MAX = 32;
    private static final List<CopperHitBurst> ACTIVE = new ArrayList<>();

    // Cracks: polylines in board texels, u along the cut, v across it (down on screen when the cut runs across). The
    // first leg of each is two texels wide.
    private static final int[][][] HIT_A = {
            {{0, 0}, {9, 0}, {9, -3}, {14, -3}},
            {{0, 0}, {-6, 0}, {-6, 3}, {-9, 3}},
            {{0, 0}, {0, -6}, {-3, -6}},
            {{1, 1}, {1, 5}, {4, 5}, {4, 7}}};
    private static final int[][][] HIT_B = {
            {{0, 0}, {7, 0}, {7, 2}, {12, 2}, {12, 4}},
            {{0, 0}, {0, -7}, {3, -7}, {3, -9}},
            {{0, 0}, {-8, 0}, {-8, -2}},
            {{0, 1}, {-2, 1}, {-2, 6}}};
    /** The crit's dendrite, upright, bottom row on the junction: digits are palette, 'X' a molten tip. */
    private static final String[] DENDRITE = {
            ".....X.....",
            ".....34....",
            ".X...34....",
            ".3...34..X.",
            ".555534..3.",
            ".....34..4.",
            ".....34555.",
            "..X..34....",
            "..3..34....",
            "..45534....",
            ".....34..X.",
            ".....34..3.",
            ".....34554.",
            "....33456..",
            "...334456.."};
    /** Spark directions, hand-picked so none line up with the cracks, and their speeds in texels per 100 ms. */
    private static final int[][] SPARKS = {{5, -4, 9}, {-6, -3, 8}, {2, -6, 10}, {-3, -5, 7}, {6, 1, 8}, {-5, 2, 7},
            {4, -2, 11}};

    @Nullable private final Vec3 at;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;
    /** Cracks rasterized once: order along the path (-1 empty), which crack, how wide a texel it is in. */
    private final short[] ord = new short[SIZE * SIZE];
    private final byte[] crack = new byte[SIZE * SIZE];
    private final byte[] side = new byte[SIZE * SIZE];
    private final byte[] out = new byte[SIZE * SIZE];
    /** Texels the crit's dendrite holds this frame; they keep their stone lip as they cool. */
    private final boolean[] den = new boolean[SIZE * SIZE];
    /** Sparks and flakes: flying, so no stone lip. */
    private final boolean[] bare = new boolean[SIZE * SIZE];
    private boolean built;
    private int maxOrd = 1;

    private CopperHitBurst(@Nullable Vec3 at, double start, Vector3f cut, int seed, boolean own, Kind kind) {
        super(start, own);
        this.at = at;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
    }

    public static void spawn(Vec3 at, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new CopperHitBurst(at, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind));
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
    @Nullable
    Vec3 origin() {
        return at;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return kind == Kind.CRIT ? 460 : 400;
    }

    @Override
    float scale() {
        return kind == Kind.CRIT ? 0.5f : 0.42f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        // A low warm glow under the molten seams; the crit adds one short warm flash
        if (age < 160) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.16f, 0,
                0xFFB566, 0.1f * (1 - age / 160));
        if (kind == Kind.CRIT && age < 80) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up,
                0.3f, 0, 0xFFD996, 0.22f * (1 - age / 80));
    }

    // -------- the cracks, rasterized once in texel coordinates (i right, j down) --------

    private void lay(int[][][] set, int du, int dv, boolean across, int first) {
        for (int n = 0; n < set.length; n++) {
            int[][] line = set[n];
            int o = 0;
            for (int s = 1; s < line.length; s++) {
                int u0 = line[s - 1][0], v0 = line[s - 1][1], u1 = line[s][0], v1 = line[s][1];
                int su = Integer.signum(u1 - u0), sv = Integer.signum(v1 - v0);
                int len = Math.abs(u1 - u0) + Math.abs(v1 - v0);
                for (int t = 0; t <= len; t++) {
                    int u = u0 + su * t, v = v0 + sv * t;
                    mark(u, v, du, dv, across, o + t, first + n, 0);
                    // The first leg is two wide: the second texel on the lit side
                    if (s == 1 && t < len - 1) mark(sv != 0 ? u - 1 : u, sv != 0 ? v : v - 1, du, dv, across, o + t, first + n, 1);
                }
                o += len;
            }
        }
    }

    private void mark(int u, int v, int du, int dv, boolean across, int o, int n, int w) {
        int i = across ? u * du : v * dv, j = across ? v * dv : u * du;
        int xi = C + i, yi = C + j;
        if (xi < 0 || yi < 0 || xi >= SIZE || yi >= SIZE) return;
        int k = yi * SIZE + xi;
        if (ord[k] >= 0 && ord[k] <= o) return;
        ord[k] = (short) o;
        crack[k] = (byte) n;
        side[k] = (byte) w;
        maxOrd = Math.max(maxOrd, o);
    }

    private void build(double cx, double cy) {
        built = true;
        Arrays.fill(ord, (short) -1);
        boolean across = Math.abs(cx) > Math.abs(cy);
        int du = across ? (cx > 0 ? 1 : -1) : (cy > 0 ? -1 : 1);
        int dv = (seed & 2) == 0 ? 1 : -1;
        boolean b = (seed & 1) == 1;
        lay(b ? HIT_B : HIT_A, du, dv, across, 0);
        if (kind == Kind.CRIT) {
            int[][][] other = b ? HIT_A : HIT_B;
            lay(new int[][][] {other[0]}, -du, -dv, across, 4);
        }
    }

    private void put(int i, int j, int c) {
        int xi = C + i, yi = C + j;
        if (xi < 0 || yi < 0 || xi >= SIZE || yi >= SIZE) return;
        out[yi * SIZE + xi] = (byte) (c + 1);
    }

    private void fly(int i, int j, int c) {
        put(i, j, c);
        int xi = C + i, yi = C + j;
        if (xi >= 0 && yi >= 0 && xi < SIZE && yi < SIZE) bare[yi * SIZE + xi] = true;
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        if (!built) build(cx, cy);
        if (t < 0) return;
        Arrays.fill(out, (byte) 0);
        Arrays.fill(den, false);
        Arrays.fill(bare, false);
        boolean crit = kind == Kind.CRIT;
        double grow = crit ? 60 : 50, breakAt = crit ? 260 : 230, breakSpan = crit ? 140 : 120;
        for (int k = 0; k < ord.length; k++) {
            if (ord[k] < 0) continue;
            double f = (double) ord[k] / maxOrd;
            double reached = f * grow;
            if (t < reached) continue;
            // Breaks from the tips in, each crack on its own beat; just before a texel goes, every other one is gone
            double gone = breakAt + breakSpan * (1 - f) + 40 * h32(crack[k], 3, seed);
            if (t > gone) continue;
            int i = k % SIZE, j = k / SIZE;
            if (t > gone - 50 && h32(crack[k], ord[k] / 3, seed + 7) < 0.5) continue;
            if (crit && t > 50 && Math.abs(i - C) <= 6 && j < C && j >= C - 16) continue;
            double age = t - reached;
            int c = age < 40 ? 0 : age < 90 ? 1 : age < 150 ? 2 : age < 220 ? 3 : 4;
            if (side[k] == 1) c = Math.min(5, c + 1);
            if (f > 0.75 && c < 2) c++;
            out[k] = (byte) (c + 1);
        }
        // The molten bead wells up at the junction and drips
        if (t > 90 && t < 380) {
            int drop = (int) Math.min(7, Math.pow((t - 90) / 70.0, 2));
            int top = t < 260 ? 1 : t < 320 ? 3 : 5, bot = t < 260 ? 2 : t < 320 ? 4 : 6;
            put(0, 2 + drop, top);
            put(1, 2 + drop, bot);
            put(0, 3 + drop, bot);
            put(1, 3 + drop, t < 260 ? 3 : 6);
        }
        if (crit) paintCrit(t);
        // The stone lip: dark round every copper texel, the stone it splits
        byte[] copper = out.clone();
        for (int k = 0; k < copper.length; k++) {
            if (copper[k] == 0 || bare[k] || copper[k] > 3 && !den[k]) continue;
            int i = k % SIZE, j = k / SIZE;
            for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int a = i + n[0], b = j + n[1];
                if (a >= 0 && b >= 0 && a < SIZE && b < SIZE && out[b * SIZE + a] == 0) out[b * SIZE + a] = 8;
            }
        }
        for (int k = 0; k < out.length; k++) {
            int c = out[k] - 1;
            if (c >= 0) g.set(k % SIZE, k / SIZE, c);
        }
    }

    private void paintCrit(int t) {
        // Dendrite: rises a row at a time from the junction, cools, and at 300 ms breaks into falling two-by-two pieces
        int rows = DENDRITE.length, w = DENDRITE[0].length();
        int shown = (int) Math.min(rows, Math.max(0, (t - 40) / 6.0));
        if (t < 420) {
            for (int r = 0; r < shown; r++) {
                String row = DENDRITE[rows - 1 - r];
                for (int q = 0; q < w; q++) {
                    char ch = row.charAt(q);
                    if (ch == '.') continue;
                    int c = ch == 'X' ? (t < 160 ? 0 : t < 230 ? 2 : 3) : ch - '0';
                    if (ch != 'X') c = t < 140 ? Math.max(0, c - 3) : Math.max(1, c - (t < 200 ? 2 : 1));
                    int i = q - w / 2, j = -1 - r;
                    if (t > 300) {
                        double fall = (t - 300) / 100.0;
                        int piece = (q / 2) * 11 + r / 2;
                        if (h32(piece, 1, seed) < (t - 300) / 120.0 * 0.8) continue;
                        i += (int) Math.round(fall * (h32(piece, 2, seed) - 0.5) * 6);
                        j += (int) Math.round(fall * fall * (4 + 4 * h32(piece, 3, seed)));
                        c = Math.max(c, 4);
                    }
                    put(i, j, c);
                    if (C + i >= 0 && C + i < SIZE && C + j >= 0 && C + j < SIZE) den[(C + j) * SIZE + C + i] = true;
                }
            }
        }
        // Sparks: a hot head and a cooler tail, flung out and falling
        for (int n = 0; n < SPARKS.length; n++) {
            double life = 200 + 90 * h32(n, 5, seed), s = t / 100.0;
            if (t > life) continue;
            double len = Math.hypot(SPARKS[n][0], SPARKS[n][1]), v = SPARKS[n][2];
            double x = SPARKS[n][0] / len * v * s, y = SPARKS[n][1] / len * v * s + 3.5 * s * s;
            int head = t < life * 0.4 ? 0 : t < life * 0.75 ? 1 : 3;
            fly((int) Math.round(x), (int) Math.round(y), head);
            double px = SPARKS[n][0] / len * v * (s - 0.08), py = SPARKS[n][1] / len * v * (s - 0.08) + 3.5 * (s - 0.08) * (s - 0.08);
            if (s > 0.08) fly((int) Math.round(px), (int) Math.round(py), Math.min(5, head + 2));
        }
        // A ring of gold flakes thrown out from the junction, going out one by one
        if (t < 240) {
            double r = 3 + 10 * Math.sqrt(t / 240.0);
            for (int n = 0; n < 8; n++) {
                if (h32(n, 9, seed) * 200 + 40 < t) continue;
                double a = (n + 0.5 * h32(n, 8, seed)) / 8 * Math.PI * 2;
                fly((int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r * 0.8), (n & 1) == 0 ? 1 : 2);
            }
        }
    }
}
