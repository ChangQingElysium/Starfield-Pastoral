package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the rusty sword's blade lands: a jagged tear along the cut, its lips grey steel (white for a moment), rust
 * showing red inside ({@link #TEAR}); rust puffs blown off it along the cut, five hand-drawn clumps that drift, age
 * darker and thin out over 300 ms. A crit tears longer with a fork ({@link #TEAR_CRIT}) and blows twice the rust. The
 * flying chips (rust scales, the crit's steel chip) are voxels from {@link RustSkillFx#hitChips}. Under the pixels only
 * a short cold flash. The tetanus strike's board is the rust flower's ({@link RustSkillFx}).
 */
public final class RustHitBurst extends KnifeBoard {
    public enum Kind { CUT, STRIKE }

    /** 0 cold white, steel 1 bright .. 5 slate, rust 6 rust, 7 brown, 8 deep (dark so the split reads on a target flashing red); puff (dust, never over colour) 9 light,
     * 10 mid, 11 dark. */
    private static final int[] PAL = {0xF2F4F6, 0xD8DADF, 0xB4B7BE, 0x9497A0, 0x6E717C, 0x4E505A, 0xA9542A, 0x6A3220,
            0x3A1C16, 0xE8A060, 0xB86A36, 0x7A3E24};
    private static final int MAX = 24;
    private static final List<RustHitBurst> ACTIVE = new ArrayList<>();

    /** The tear, u along the cut (the blade enters at column 0), v across: a continuous dark split ('r' deep rust,
     * 'R' a brown nick), a lit steel lip 'e' only along its upper side, dark teeth below. */
    private static final String[] TEAR = {
            "..e.....e....e..",
            ".erre..erre.ere.",
            "rrRrrrrrRrrrrRrr",
            "...rr.....rr...."};
    private static final String[] TEAR_CRIT = {
            "................er....",
            "..e.....e......er.....",
            ".erre..erre.eree.e....",
            "rrRrrrrrRrrrrRrrrrRrrr",
            "...rr.....rr.....rr..."};
    /** Puff clumps: a light, b mid, c dark rust powder. */
    private static final String[][] CLUMPS = {
            {".ab", "abb", ".bc"},
            {"ab.", "bbc", ".c."},
            {".a.", "abc", "bc."},
            {"aa", "bc"},
            {"abb", "bc."}};
    /** Each clump: start (u, v) off the tear's middle, and drift (u, v) in texels per 100 ms; the crit uses all ten. */
    private static final int[][] PATHS = {{2, -1, 7, -2}, {4, 1, 9, 1}, {0, 2, 5, 3}, {6, -2, 10, -3}, {3, 0, 8, 0},
            {5, 2, 12, 2}, {7, -1, 13, -2}, {1, 3, 8, 4}, {8, 1, 11, -1}, {2, -3, 9, -4}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit;

    private RustHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, boolean crit) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.crit = crit;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (kind == Kind.STRIKE) return;
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new RustHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, crit));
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
        return crit ? 680 : 560;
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
        float life = crit ? 70 : 40;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.24f : 0.12f, 0,
                0xF2F4F6, (crit ? 0.4f : 0.2f) * (1 - age / life));
    }

    /**
     * Board texel for (u along the cut, v across). Cuts snap to across, up-down, or a 2:1 slope either way: on a 45°
     * slope the lips and the split stack into a checker, on 2:1 every lip is a run of two texels. On a slope, v runs
     * straight across the shallow axis' other way (up-down for a shallow cut, sideways for a steep one).
     */
    private static double[] at(double u, double v, double cx, double cy) {
        double ax = Math.abs(cx), ay = Math.abs(cy);
        int sx = cx >= 0 ? 1 : -1, sy = cy >= 0 ? 1 : -1;
        if (ay < 0.3 * ax) return new double[] {u * sx, v};
        if (ax < 0.3 * ay) return new double[] {v, u * sy};
        if (ay < ax) return new double[] {u * sx, Math.floor(u / 2) * sy + v};
        return new double[] {Math.floor(u / 2) * sx + v, u * sy};
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        if (cx == 0 && cy == 0) cx = -1;
        // Rust puffs first: they are dust, so the tear always sits on top
        int clumps = crit ? 8 : 5;
        for (int i = 0; i < clumps; i++) {
            int[] p = PATHS[i];
            double ms = t - 15 * (i % 5);
            if (ms < 0 || ms > 300) continue;
            double s = ms / 100, e = (1 - Math.exp(-1.6 * s)) / 1.6;
            double u = p[0] + p[2] * e, v = p[1] + p[3] * e + 0.6 * s * s;
            String[] c = CLUMPS[(i + seed) % CLUMPS.length];
            int age = ms < 120 ? 0 : ms < 220 ? 1 : 2;
            for (int r = 0; r < c.length; r++) {
                for (int k = 0; k < c[r].length(); k++) {
                    char ch = c[r].charAt(k);
                    if (ch == '.') continue;
                    if (ms > 200 && ((r + k + i) & 1) == 1) continue;
                    double[] q = at(u + k - 1, v - r + 1, cx, cy);
                    g.set(x(q[0]), y(q[1]), 9 + Math.min(2, ch - 'a' + age));
                }
            }
        }
        // The tear: runs along the cut in 30 ms, steel lips white then grey, rust inside; goes from the ends in
        String[] tear = crit ? TEAR_CRIT : TEAR;
        int w = tear[0].length(), mid = crit ? 3 : 2;
        float out = crit ? 300 : 250;
        for (int r = 0; r < tear.length; r++) {
            for (int k = 0; k < w; k++) {
                char ch = tear[r].charAt(k);
                if (ch == '.') continue;
                if (t < 30.0 * k / w) continue;
                double fromEnd = Math.min(k, w - 1 - k) / (w / 2.0);
                if (t > out + 160 * fromEnd + 40 * h32(k / 2, r / 2, seed)) continue;
                int c = switch (ch) {
                    case 'e' -> t < 50 ? 0 : t < 110 ? 1 : t < 220 ? 2 : 3;
                    case 'R' -> t < 160 ? 6 : 7;
                    default -> 8;
                };
                double[] q = at(k - w / 2.0, mid - r, cx, cy);
                g.put((int) Math.floor(x(q[0])), (int) Math.floor(y(q[1])), c);
            }
        }
    }
}
