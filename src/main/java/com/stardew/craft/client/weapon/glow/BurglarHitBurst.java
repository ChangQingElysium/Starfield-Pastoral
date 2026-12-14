package com.stardew.craft.client.weapon.glow;


import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The burglar's shank's pixel boards: the cutpurse's work. A blade hit draws a cut, two texels thick in steel, across a
 * red-thread seam; where they cross the thread parts and its two ends curl back. A crit crosses two cuts with a small
 * gold glint where they meet. The cutpurse opens a slit across the target as the blade draws out: an almond with a
 * bright steel upper lip, a dark lower lip, deep violet dark inside and cut threads standing off both lips. On a kill a
 * string of coins pours from the slit towards the caster's hand; if the target lives, a thin seam stays on it for the
 * three seconds of Weak Point, broken stitches above and below, its steel lip brightening and dimming.
 */
public final class BurglarHitBurst extends KnifeBoard {
    public enum Kind { CUT, CRIT, SLIT, COINS, SEAM }

    /** White, pale steel, light steel, steel, grey-violet, slate, dark slate; thread light, red, dark red; gold white,
     * gold, deep gold, gold shadow; slit dark, slit lip. */
    static final int[] PAL = {0xF6F7FA, 0xD9DCE5, 0xB4B8C6, 0x8F92A4, 0x6C6F83, 0x4B4E62, 0x2E3142, 0xE8737C, 0xB23A4C,
            0x72223A, 0xFFF2B8, 0xF2CB5B, 0xC8902E, 0x8A5A1C, 0x1E1A2A, 0x3A3350};
    private static final int MAX = 32;
    public static final int SEAM_MS = 3000;
    private static final List<BurglarHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;
    @Nullable private final Entity follow;

    private BurglarHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, Kind kind, @Nullable Entity follow) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
        this.follow = follow;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        add(new BurglarHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind, null));
    }

    /** The Weak Point seam: sits on {@code target} at {@code height} of its height until it dies or three seconds pass. */
    public static void seam(Entity target, double nowMs, long seed) {
        ACTIVE.removeIf(b -> {
            boolean same = b.kind == Kind.SEAM && b.follow == target;
            if (same) b.close();
            return same;
        });
        add(new BurglarHitBurst(target.position(), nowMs, new Vector3f(0, 1, 0), (int) seed, false, Kind.SEAM, target));
    }

    private static void add(BurglarHitBurst b) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(b);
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
        if (follow == null) return origin;
        if (!follow.isAlive() || follow.isRemoved()) return null;
        // In front of the target's middle, a little towards the viewer so the body does not hide it
        Vec3 mid = follow.position().add(0, follow.getBbHeight() * 0.58, 0);
        var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 toward = cam.subtract(mid);
        double d = toward.length();
        return d < 1e-3 ? mid : mid.add(toward.scale(Math.min(follow.getBbWidth() * 0.55 + 0.05, d * 0.5) / d));
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return switch (kind) {
            case CUT -> 400;
            case CRIT -> 500;
            case SLIT -> 560;
            case COINS -> 700;
            case SEAM -> SEAM_MS;
        };
    }

    @Override
    float scale() {
        return switch (kind) {
            case CUT -> 0.6f;
            case CRIT -> 0.55f;
            case SLIT -> 0.6f;
            case COINS -> 0.7f;
            case SEAM -> 0.6f;
        };
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        switch (kind) {
            case CUT, CRIT -> {
                float big = kind == Kind.CRIT ? 1 : 0.7f;
                if (age < 70) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at, right, up, 0.12f * big + 0.05f, 0,
                        0xF6F7FA, (0.18f + 0.14f * big) * (float) Math.exp(-age / 22));
                if (kind == Kind.CRIT && age < 260) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up,
                        0.18f, 0, 0xF2CB5B, 0.12f * (1 - age / 260));
            }
            case SLIT -> {
                if (age < 300) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.3f, 0,
                        0xB4B8C6, 0.09f * (1 - age / 300));
            }
            case COINS -> {
                if (age < 500) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.28f, 0,
                        0xF2CB5B, 0.13f * (1 - age / 500));
            }
            case SEAM -> {
                float pulse = 0.5f + 0.5f * (float) Math.sin(age / 1000.0 * Math.PI * 2 * 1.2);
                float fade = age > SEAM_MS - 300 ? (SEAM_MS - age) / 300 : 1;
                SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.16f, 0, 0xD9DCE5,
                        0.05f * pulse * Math.max(0, fade));
            }
        }
    }

    /*
     * Hand-drawn grids. W white, F frost, P pale steel, S steel, 5/4 slate lips, k the dark inside, v violet under the
     * upper lip, R/r red thread, w/G/g/y white gold to dark gold.
     */
    /** A cut drawn across, a red thread parted by it, its ends curling back. */
    private static final String[] CUT = {
            "...........r...........",
            "..........rRr..........",
            "...........R...........",
            "..........R.R..........",
            ".SPPFFWWWWWWWWWWWFFPPS.",
            "...SSPPFFFFFFFFFPPSS...",
            "..........R.R..........",
            "...........R...........",
            "..........rRr..........",
            "...........r..........."};
    /** The crit's gold glint. */
    private static final String[] GLINT = {
            "...w...",
            "...G...",
            "..gGg..",
            "wGGwGGw",
            "..gGg..",
            "...G...",
            "...w..."};
    /** The cutpurse's slit: an almond with cut threads standing off both lips. */
    private static final String[] SLIT = {
            ".....r....r....r....r......",
            "......R...R....R...R.......",
            "......PPFFWWWWWWWWFFPP.....",
            "...PPFWWvvvvvvvvvvvvWWFPP..",
            "..PFWvkkkkkkkkkkkkkkkvWFP..",
            ".PFvkkkkkkkkkkkkkkkkkkkvFP.",
            "..54kkkkkkkkkkkkkkkkkkk45..",
            "....554kkkkkkkkkkkkk455....",
            ".......5544444444455.......",
            "......R...R....R...R.......",
            ".....r....r....r....r......"};
    /** Weak Point: an upright slit, three broken stitches above and three below. */
    private static final String[] SEAM = {
            "...r.r...",
            "....R....",
            "...r.r...",
            "...r.r...",
            "....R....",
            "...r.r...",
            "...r.r...",
            "....R....",
            "...r.r...",
            "....W....",
            "...WkS...",
            "...Wk5...",
            "...FkS...",
            "...Fk5...",
            "...WkS...",
            "...Fk5...",
            "....5....",
            "...r.r...",
            "....R....",
            "...r.r...",
            "...r.r...",
            "....R....",
            "...r.r...",
            "...r.r...",
            "....R....",
            "...r.r..."};
    /** A coin turning: face, three-quarter, edge. */
    private static final String[][] COIN = {
            {".GGg.", "GwGGg", "GGGgy", "gGgyy", ".gyy."},
            {".G.", "wGg", "GGy", "Ggy", ".y."},
            {"G", "g", "g", "y", "y"}};

    private static int ink(char ch) {
        return switch (ch) {
            case 'W' -> 0; case 'F' -> 1; case 'P' -> 2; case 'S' -> 3; case '4' -> 4; case '5' -> 5;
            case 'R' -> 7; case 'r' -> 8; case 'w' -> 10; case 'G' -> 11; case 'g' -> 12; case 'y' -> 13;
            case 'k' -> 14; default -> 15; };
    }

    private boolean turn;
    private int su = 1;

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        double n = Math.hypot(cx, cy);
        double dx = n < 1e-4 ? 0.88 : cx / n, dy = n < 1e-4 ? -0.47 : cy / n;
        turn = Math.abs(dy) > Math.abs(dx);
        su = (turn ? dy : dx) >= 0 ? 1 : -1;
        switch (kind) {
            case CUT -> cut(g, t, turn, 400);
            case CRIT -> {
                cut(g, t, turn, 500);
                cut(g, t - 30, !turn, 500);
                glint(g, t - 30);
            }
            case SLIT -> slit(g, t);
            case COINS -> coins(g, t, dx, dy);
            case SEAM -> seamMark(g, t);
        }
    }

    private void put(PixelGrid g, boolean tn, double u, double v, int c) {
        u *= su;
        g.set(x(tn ? v : u), y(tn ? u : v), c);
    }

    /** The cut draws out from the middle in 50 ms, holds, then goes from its ends; the thread goes with it. */
    private void cut(PixelGrid g, int t, boolean tn, double life) {
        if (t < 0) return;
        int cu = CUT[0].length() / 2, cv = 4;
        double reach = t / 50.0 * cu + 1, keep = t > life * 0.5 ? cu * (1 - (t - life * 0.5) / (life * 0.45)) : 99;
        for (int r = 0; r < CUT.length; r++)
            for (int q = 0; q < CUT[r].length(); q++) {
                char ch = CUT[r].charAt(q);
                if (ch == '.') continue;
                int d = Math.max(Math.abs(q - cu), Math.abs(r - cv));
                if (d > reach || d > keep) continue;
                int c = ink(ch);
                if (c == 0 && t > 200) c = 1;
                put(g, tn, q - cu, cv - r, c);
            }
    }

    /** The glint: held 120 ms, then only its heart. */
    private static void glint(PixelGrid g, int t) {
        if (t < 0 || t > 300) return;
        for (int r = 0; r < 7; r++)
            for (int q = 0; q < 7; q++) {
                char ch = GLINT[r].charAt(q);
                if (ch == '.' || (t > 120 && Math.max(Math.abs(q - 3), Math.abs(r - 3)) > 1)) continue;
                g.set(x(q - 3), y(3 - r), ink(ch));
            }
    }

    /** The slit opens from its middle rows out in 70 ms and closes the same way from 280 ms; the threads show while open. */
    private static void slit(PixelGrid g, int t) {
        if (t < 0) return;
        double open = t < 70 ? t / 70.0 : t < 280 ? 1 : Math.max(0, 1 - (t - 280) / 220.0);
        int cu = SLIT[0].length() / 2, cv = 5;
        for (int r = 0; r < SLIT.length; r++) {
            int d = Math.abs(r - cv);
            if (d > open * cv + 0.5) continue;
            for (int q = 0; q < SLIT[r].length(); q++) {
                char ch = SLIT[r].charAt(q);
                if (ch == '.' || (open < 0.6 && (ch == 'R' || ch == 'r'))) continue;
                g.set(x(q - cu), y(cv - r), ink(ch));
            }
        }
    }

    /**
     * The coins: fourteen hand-drawn coins on a curve from the slit towards (dx, dy), the caster's hand, each turning
     * face, three-quarter, edge, three-quarter; they pour out over 220 ms and the string thins from the slit end.
     */
    private void coins(PixelGrid g, int t, double dx, double dy) {
        if (t < 0) return;
        double nx = -dy, ny = dx;
        int N = 14;
        double flow = t / 220.0, gone = t > 380 ? (t - 380) / 320.0 : 0;
        int[] turnOrder = {0, 1, 2, 1};
        for (int i = N - 1; i >= 0; i--) {
            double u = (double) i / (N - 1);
            if (u > flow || u < gone) continue;
            double along = 3 + 26 * u, side = 11 * Math.sin(Math.PI * u);
            double px = dx * along + nx * side, py = dy * along + ny * side;
            String[] c = COIN[turnOrder[(i + t / 60) % 4]];
            int w = c[0].length();
            for (int r = 0; r < 5; r++)
                for (int q = 0; q < w; q++) {
                    char ch = c[r].charAt(q);
                    if (ch != '.') g.set(x(px + q - w / 2), y(py + 2 - r), ink(ch));
                }
        }
    }

    /** The Weak Point seam, blinking in its last 300 ms. */
    private static void seamMark(PixelGrid g, int t) {
        if (t > SEAM_MS) return;
        if (t > SEAM_MS - 300 && (t / 60) % 2 == 0) return;
        double open = t < 120 ? t / 120.0 : 1;
        int cv = SEAM.length / 2;
        for (int r = 0; r < SEAM.length; r++) {
            if (Math.abs(r - cv) > open * cv + 1) continue;
            for (int q = 0; q < 9; q++) {
                char ch = SEAM[r].charAt(q);
                if (ch != '.') g.set(x(q - 4), y(cv - r), ink(ch));
            }
        }
    }
}
