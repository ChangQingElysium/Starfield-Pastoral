package com.stardew.craft.client.weapon.glow;


import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.RunePixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dwarf sword's pixel boards, in molten gold and rune stone. A blade hit splits into an angular crack star, white at
 * the heart and cooling to orange at the tips, and throws gold chips that fall. A crit adds a square chisel frame that
 * snaps out and breaks at the corners. The rune guard's hit burns an octagonal seal into the target, one big rune inside
 * a notched frame drawn round in a stroke, holds, then cracks from the middle and falls apart. A fortress shock hit
 * kicks stone chips and sparks up off the target.
 */
public final class DwarfHitBurst extends KnifeBoard {
    public enum Kind { CRACK, CRIT, SIGIL, CHIP }

    /** White, cream; pale gold, gold, orange, red copper, dark copper; stone light, mid, dark, deep; ink; bronze. */
    static final int[] PAL = {0xFFFFFF, 0xF6E7C8, 0xFFF2B0, 0xF7CF5A, 0xE39A2B, 0xB5542A, 0x7A3420, 0xB8B2B8, 0x8C8794,
            0x6F6C78, 0x4B4956, 0x24212B, 0xA4743F};
    private static final int MAX = 32;
    private static final List<DwarfHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;

    private DwarfHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new DwarfHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind));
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
            case CRACK -> 460;
            case CRIT -> 600;
            case SIGIL -> 950;
            case CHIP -> 560;
        };
    }

    @Override
    float scale() {
        return switch (kind) {
            case SIGIL -> 0.8f;
            case CRIT -> 0.85f;
            case CHIP -> 0.75f;
            default -> 0.8f;
        };
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float big = kind == Kind.SIGIL ? 1.2f : kind == Kind.CRIT ? 1 : 0.7f;
        if (age < 90) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.16f * big + 0.06f, 0,
                0xFFF2B0, (0.22f + 0.18f * big) * (float) Math.exp(-age / 24));
        float hold = kind == Kind.SIGIL ? 600 : 280;
        if (age < hold) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.32f * big + 0.08f, 0,
                0xF7CF5A, 0.11f * big * (1 - age / hold));
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        switch (kind) {
            case CRACK -> {
                crack(g, t, 5);
                chips(g, t, 6, false);
            }
            case CRIT -> {
                crack(g, t, 7);
                frame(g, t, 13);
                chips(g, t, 9, false);
            }
            case SIGIL -> sigil(g, t);
            case CHIP -> {
                crack(g, t, 3);
                chips(g, t, 10, true);
            }
        }
    }

    /** W white, P pale gold, G gold, O orange; a chisel crack drawn by hand, angular rays out of the hit. */
    private static final String[] CRACK = {
            "......O......",
            "......G.....O",
            "..O...P....G.",
            "...G..P...P..",
            "....P.P..P...",
            ".....PWWP....",
            "OGPPPWWWPPGGO",
            "....PWWP.....",
            "...P...PP....",
            "..G.....P....",
            ".O.......G...",
            "..........O..",
            "............."};
    /** The order the seal's pieces fall in, hand-set. */
    private static final float[] FALL = {0f, 0.55f, 0.2f, 0.85f, 0.35f, 0.7f, 0.1f};
    /** Chip flights, (u, v) per 100 ms. */
    private static final int[][] FLIGHTS = {{5, 4}, {-5, 3}, {6, -1}, {-6, 0}, {2, 6}, {-3, 5}, {4, -3}, {-2, -4}, {7, 2}, {-7, 2}};

    /** The hand-drawn crack: its rays reach out from the heart, then go from the heart outward; {@code cap} limits their reach. */
    private void crack(PixelGrid g, int t, int cap) {
        if (t > 300) return;
        double reach = Math.min(cap, t / 6.0 + 2), gone = t > 150 ? (t - 150) / 150.0 * 7 : -1;
        for (int r = 0; r < 13; r++)
            for (int q = 0; q < 13; q++) {
                char ch = CRACK[r].charAt(q);
                if (ch == '.') continue;
                int d = Math.max(Math.abs(q - 6), Math.abs(r - 6));
                if (d > reach || d < gone) continue;
                g.set(x(q - 6), y(6 - r), switch (ch) { case 'W' -> 0; case 'P' -> 2; case 'G' -> 3; default -> 4; });
            }
    }

    /** Chips: two texels, bright on top, copper below; gold off the blade, or stone and sparks for a shock. */
    private void chips(PixelGrid g, int t, int n, boolean stone) {
        for (int i = 0; i < n; i++) {
            double ms = t - 10 * i;
            if (ms < 0 || ms > 460) continue;
            int[] f = FLIGHTS[Math.floorMod(i * 3 + seed, FLIGHTS.length)];
            double k = ms / 100;
            double px = f[0] * k * (stone ? 0.7 : 1), py = (stone ? Math.abs(f[1]) + 3 : f[1]) * k - 1.1 * k * k;
            boolean rock = stone && i % 3 != 0;
            int top = rock ? 7 : ms < 120 ? 2 : ms < 260 ? 3 : 4, low = rock ? 9 : ms < 200 ? 4 : 5;
            g.set(x(px), y(py), top);
            g.set(x(px + 1), y(py), rock ? 8 : top);
            g.set(x(px), y(py - 1), low);
            if (rock) g.set(x(px + 1), y(py - 1), 10);
        }
    }

    /** A square chisel frame that snaps out to size and breaks off at the corners. */
    private void frame(PixelGrid g, int t, int r0) {
        if (t < 20 || t > 380) return;
        int r = (int) (r0 * Math.min(1, 0.6 + (t - 20) / 150.0));
        int keep = t > 200 ? (int) (r - (t - 200) / 180.0 * r) : r;
        for (int i = -r; i <= r; i++) {
            if (Math.abs(i) > keep || Math.abs(i) < 3) continue;
            int c = t < 70 ? 2 : Math.abs(i) > r - 3 ? 4 : 3;
            g.set(x(i), y(r), c);
            g.set(x(i), y(-r), c);
            g.set(x(r), y(i), c);
            g.set(x(-r), y(i), c);
        }
    }

    /** The guard's seal: a notched octagon drawn round in a stroke, one big rune burned in, then cracked apart. */
    private void sigil(PixelGrid g, int t) {
        int glyph = Math.floorMod(seed, 8);
        double drawn = Math.min(1, t / 110.0);
        double crack = t > 560 ? (t - 560) / 300.0 : 0;
        int R = 13;
        for (int gx = -R; gx <= R; gx++) {
            for (int gy = -R; gy <= R; gy++) {
                double m = Math.max(Math.max(Math.abs(gx), Math.abs(gy)), (Math.abs(gx) + Math.abs(gy)) * 0.72);
                if (m < R - 2 || m >= R) continue;
                if (Math.abs(gx) < 2 || Math.abs(gy) < 2) continue;
                double ang = (Math.atan2(-gy, gx) + Math.PI * 2.5) % (Math.PI * 2) / (Math.PI * 2);
                if (ang > drawn) continue;
                double fall = crack > 0 ? Math.max(0, crack - FALL[Math.floorMod(gx * 3 + gy * 5 + seed, 7)] * 0.6) : 0;
                if (fall > 0.55) continue;
                int c = t < 160 ? 2 : m >= R - 1 ? 3 : 4;
                if (crack > 0.3) c = 5;
                g.set(x(gx), y(gy - fall * fall * 30), c);
            }
        }
        // The rune, two texels a stroke, burned in once the frame closes
        if (t > 70) {
            for (int j = 0; j < 7; j++) {
                for (int i = 0; i < 5; i++) {
                    if (!RunePixels.ink(glyph, i, j)) continue;
                    for (int a = 0; a < 2; a++) {
                        for (int b = 0; b < 2; b++) {
                            int gx = i * 2 + a - 5, gy = 7 - (j * 2 + b);
                            double fall = crack > 0 ? Math.max(0, crack - 0.2 - FALL[Math.floorMod(i * 2 + j * 3 + seed, 7)] * 0.5) : 0;
                            if (fall > 0.6) continue;
                            int c = t < 140 ? 0 : t < 300 ? (j + i) % 3 == 0 ? 2 : 3 : crack > 0.2 ? 5 : 4;
                            g.set(x(gx), y(gy - fall * fall * 30), c);
                        }
                    }
                }
            }
        }
        // The hand-drawn crack opening from the middle as it breaks
        if (crack > 0 && crack < 0.8) crack(g, (int) (crack * 90), (int) (2 + crack * 9));
    }
}
