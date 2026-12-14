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
 * Where the bone sword lands (骨剑/设计.md, 命中), hand-drawn boards. A blade hit cracks along the cut: a zigzag crack
 * ({@link #CRACK}) with a white core and an ink edge on its shadow side runs in end to end, its core cools to bone, two
 * or three chips ({@link BoneArt#CHIPS}) fly off, and it crumbles from both ends. A crit's crack forks upward
 * ({@link #CRACK_CRIT}) and throws more chips. Bone fracture's contact is a star of eight jagged cracks
 * ({@link #STAR_ARMS}, hand-placed cells) that runs out from a white flash, throws chips all round and crumbles from its
 * tips. Drawn for a cut running across; turned for one running up or down.
 */
public final class BoneHitBurst extends KnifeBoard {
    public enum Kind { CUT, SHATTER }

    /** White, cold white, ivory light to slate, crack ink, cold light. */
    private static final int[] PAL = {0xFFFFFF, 0xFCF8EC, 0xEEE6D2, 0xD8CEB8, 0xB8AE9E, 0x948C88, 0x6E6870, 0x1E1A26, 0xD2F6FF};
    /** BoneArt's colour keys W I B T G S C as indices into {@link #PAL}. */
    private static final int[] ART = {1, 2, 3, 4, 5, 6, 8};
    private static final int MAX = 24;
    private static final List<BoneHitBurst> ACTIVE = new ArrayList<>();
    /** W crack core, k ink on its shadow side. */
    private static final String[] CRACK = {
            "..........W......",
            "..WW....WWkW..WW.",
            "WWkkW..Wkk.kWWkkW",
            "kk..kWWk....kk..k",
            ".....kk.........."};
    private static final String[] CRACK_CRIT = {
            ".......W.........",
            "........Wk..W....",
            ".........WkWk....",
            "..........W......",
            "..WW....WWkW..WW.",
            "WWkkW..Wkk.kWWkkW",
            "kk..kWWk....kk..k",
            ".....kk.........."};
    /** The eight arms of the fracture's star, cells out from the centre (7, 6), up first, clockwise. */
    private static final int[][][] STAR_ARMS = {
            {{7, 5}, {6, 4}, {7, 3}, {7, 2}, {6, 1}, {6, 0}},
            {{8, 5}, {9, 4}, {10, 4}, {11, 3}, {12, 2}},
            {{8, 6}, {9, 6}, {10, 7}, {11, 7}, {12, 6}, {13, 6}, {14, 6}},
            {{8, 7}, {9, 8}, {9, 9}, {10, 10}, {11, 11}},
            {{7, 7}, {7, 8}, {6, 9}, {6, 10}, {7, 11}, {7, 12}},
            {{6, 7}, {5, 8}, {4, 8}, {3, 9}, {2, 10}},
            {{6, 6}, {5, 6}, {4, 5}, {3, 5}, {2, 6}, {1, 6}, {0, 6}},
            {{6, 5}, {5, 4}, {4, 3}, {3, 3}, {2, 2}}};
    /** Chip flights: (u, v) per 100 ms along and across the cut. */
    private static final int[][] FLIGHTS = {{5, 3}, {-4, 4}, {6, -1}, {-5, 1}, {2, 5}, {-2, -3}, {7, 2}, {-6, -1}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;
    private final Kind kind;

    private BoneHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new BoneHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit, kind));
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
        return origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return kind == Kind.CUT ? 420 : 640;
    }

    @Override
    float scale() {
        return kind == Kind.CUT ? 0.65f : 0.75f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        boolean big = kind == Kind.SHATTER;
        if (age < 80) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, big ? 0.26f : 0.12f, 0,
                0xFFFFFF, (big ? 0.55f : crit ? 0.3f : 0.2f) * (float) Math.exp(-age / (big ? 26 : 18)));
        float gl = big ? 380 : 180;
        if (age < gl) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, big ? 0.55f : 0.22f, 0,
                0xD2F6FF, (big ? 0.2f : 0.08f) * (1 - age / gl));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        turn = Math.abs(cuty) > Math.abs(cutx);
        su = (turn ? cuty : cutx) >= 0 ? 1 : -1;
        if (kind == Kind.SHATTER) star(g, t);
        else crack(g, t);
    }

    private boolean turn;
    private int su;

    private void put(PixelGrid g, double u, double v, int c) {
        u *= su;
        g.set(x(turn ? v : u), y(turn ? u : v), c);
    }

    /** The crack along the cut: runs in end to end, cools, crumbles from both ends; chips fly. */
    private void crack(PixelGrid g, int t) {
        String[] rows = crit ? CRACK_CRIT : CRACK;
        int h = rows.length, w = rows[0].length();
        double reach = Math.min(1, t / 45.0) * w;
        double eat = Math.max(0, (t - 230) / 170.0) * w / 2;
        int core = t < 60 ? 0 : t < 160 ? 1 : 3;
        for (int r = 0; r < h; r++) {
            for (int q = 0; q < w; q++) {
                char ch = rows[r].charAt(q);
                if (ch == '.' || q > reach || q < eat || q > w - 1 - eat) continue;
                put(g, q - (w - 1) / 2.0, (h - 1) / 2.0 - r, ch == 'W' ? core : 7);
            }
        }
        chips(g, t, crit ? 4 : 2 + (seed & 1), 30);
    }

    /** The fracture's star: arms run out from a flash, cool, crumble from the tips; chips all round. */
    private void star(PixelGrid g, int t) {
        int core = t < 70 ? 0 : t < 200 ? 1 : 3;
        for (int[][] arm : STAR_ARMS) {
            int n = arm.length;
            int shown = (int) Math.min(n, t / 14.0 + 1);
            int eaten = t > 380 ? (int) ((t - 380) / 230.0 * n) : 0;
            for (int i = 0; i < shown && i < n - eaten; i++) {
                double u = arm[i][0] - 7, v = 6 - arm[i][1];
                put(g, u, v, core);
                if (i > 0 && t > 40) put(g, u + 1, v - 1, 7);
            }
        }
        if (t < 90) {
            int arm = t < 40 ? 3 : 2;
            for (int i = -arm; i <= arm; i++) {
                put(g, i, 0, Math.abs(i) <= 1 ? 0 : 8);
                put(g, 0, i, Math.abs(i) <= 1 ? 0 : 8);
            }
        }
        chips(g, t, 8, 20);
    }

    private void chips(PixelGrid g, int t, int n, int from) {
        for (int i = 0; i < n; i++) {
            double ms = t - from - 10 * i;
            if (ms < 0 || ms > 320) continue;
            int[] f = FLIGHTS[(i + seed) & 7];
            double k = ms / 100;
            double u = f[0] * k * (kind == Kind.SHATTER ? 1.3 : 1), v = f[1] * k - 1.6 * k * k;
            String[] chip = BoneArt.CHIPS[Math.floorMod(i + seed, BoneArt.CHIPS.length)];
            for (int r = 0; r < chip.length; r++)
                for (int q = 0; q < chip[r].length(); q++) {
                    char ch = chip[r].charAt(q);
                    if (ch != '.') put(g, u + q, v - r, ART[BoneArt.KEYS.indexOf(ch)]);
                }
        }
    }
}
