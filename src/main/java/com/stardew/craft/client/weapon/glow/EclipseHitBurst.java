package com.stardew.craft.client.weapon.glow;


import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The shadow dagger's pixel boards: eclipses. A blade hit is a small eclipse: a pale disc with a dark disc pushed a
 * texel and a half into it from the swing's side, so a crescent of light and a lit rim show. A crit adds a diamond
 * ring flash on the far rim. The shadow execute stands an eclipse behind the target: a pale disc lights up and the
 * dark disc slides across it from the swing's side. Without an execute it stops short, a crescent is left, and it
 * crumbles away. With one it covers the disc completely: the corona bursts out in sixteen petals, long and short,
 * prominences rise on the rim, the diamond ring flashes, and then the corona draws back to a thin ring and the dark
 * disc breaks into ink shards that fall.
 */
public final class EclipseHitBurst extends KnifeBoard {
    public enum Kind { HIT, CRIT, ECLIPSE }

    /** 0 white, 1 pale lilac, 2 light lilac, 3 lilac, 4 violet, 5 deep violet, 6 ink violet, 7 ink, 8 near black;
     * prominence rose: 9 light, 10 mid, 11 dark. */
    static final int[] PAL = {0xFBF7FF, 0xE3D6F7, 0xBBA4E6, 0x9479C9, 0x6A4E96, 0x4A3672, 0x33244F, 0x22173A, 0x140C24,
            0xF2A9D8, 0xD1679F, 0x8E3F72};
    private static final int MAX = 24;
    /** The skill eclipse's radius in texels, and when the dark disc covers it. */
    private static final int R = 13;
    private static final int COVER = 150, PARTIAL_LIFE = 560, TOTAL_LIFE = 950;
    private static final List<EclipseHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final Kind kind;
    /** For the skill eclipse: whether the execute landed, and so whether the dark disc goes all the way. */
    private boolean total;
    private final byte[] buf = new byte[SIZE * SIZE];

    private EclipseHitBurst(Vec3 origin, double start, Vector3f cut, int seed, boolean own, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = seed;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new EclipseHitBurst(origin, nowMs, cut, (int) (seed ^ seed >>> 32), own, kind));
    }

    /** The execute landed: the newest skill eclipse within {@code near} of {@code at} goes to totality. */
    public static void execute(Vec3 at, double near) {
        for (int i = ACTIVE.size() - 1; i >= 0; i--) {
            EclipseHitBurst b = ACTIVE.get(i);
            if (b.kind == Kind.ECLIPSE && b.origin.distanceTo(at) < near) {
                b.total = true;
                return;
            }
        }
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
            case HIT -> 380;
            case CRIT -> 480;
            case ECLIPSE -> total ? TOTAL_LIFE : PARTIAL_LIFE;
        };
    }

    @Override
    float scale() {
        return switch (kind) {
            case HIT -> 0.5f;
            case CRIT -> 0.6f;
            case ECLIPSE -> 1.25f;
        };
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        switch (kind) {
            case HIT, CRIT -> {
                float big = kind == Kind.CRIT ? 1 : 0.7f;
                if (age < 200) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.16f * big, 0,
                        0xBBA4E6, 0.1f * big * (1 - age / 200));
                if (kind == Kind.CRIT && age > 30 && age < 110) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m, at,
                        right, up, 0.12f, 0, 0xFBF7FF, 0.3f * (float) Math.exp(-(age - 30) / 25));
            }
            case ECLIPSE -> {
                // The pale disc's light before it is covered; then the corona's, and the diamond ring's flash
                float before = age < COVER ? 1 - age / COVER * (total ? 1 : 0.6f) : total ? 0 : 0.4f * Math.max(0, 1 - (age - COVER) / 300);
                if (before > 0) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 0.8f, 0,
                        0xE3D6F7, 0.1f * before);
                if (total && age > COVER) {
                    float c = age < COVER + 80 ? (age - COVER) / 80 : age < 600 ? 1 : Math.max(0, 1 - (age - 600) / 250);
                    SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, 1.2f, 0, 0xBBA4E6, 0.12f * c);
                    if (age < COVER + 120) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.FLASH.add()), m,
                            new Vector3f(at).add(new Vector3f(right).mul(0.6f)).add(new Vector3f(up).mul(-0.2f)), right, up,
                            0.4f, 0, 0xFBF7FF, 0.45f * (float) Math.exp(-(age - COVER) / 40));
                }
            }
        }
    }

    // -------- painting: into buf (last write wins), then once into the grid --------

    private void put(double bx, double by, int c) {
        int xi = (int) Math.floor(x(bx)), yi = (int) Math.floor(y(by));
        if (xi < 0 || yi < 0 || xi >= SIZE || yi >= SIZE) return;
        buf[yi * SIZE + xi] = (byte) (c + 1);
    }

    private void drop(double bx, double by) {
        put(bx, by, -1);
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        java.util.Arrays.fill(buf, (byte) 0);
        double n = Math.hypot(cx, cy);
        double dx = n < 1e-4 ? -0.8 : cx / n, dy = n < 1e-4 ? -0.6 : cy / n;
        switch (kind) {
            case HIT -> mini(t, 5, dx, dy, false);
            case CRIT -> mini(t, 6, dx, dy, true);
            case ECLIPSE -> eclipse(t, dx, dy);
        }
        for (int i = 0; i < buf.length; i++) {
            int c = buf[i] - 1;
            if (c >= 0) g.set(i % SIZE, i / SIZE, c);
        }
    }

    /** Hand-set: the order cells crumble in, and the nine shards (heading in sixteenths of a turn, distance in twelfths of R, fall speed). */
    private static final float[] FALL = {0f, 0.55f, 0.2f, 0.85f, 0.35f, 0.7f, 0.1f};
    private static final int[][] SHARDS = {{1, 5, 9}, {4, 9, 11}, {6, 3, 8}, {9, 7, 12}, {11, 10, 9}, {13, 4, 10}, {15, 8, 8}, {3, 2, 13}, {8, 6, 10}};
    /** Rim positions (degrees) of the three prominences. */
    private static final int[] PROMS = {205, 322, 128};
    /** The corona's two rings, found once from the hand-drawn moon: the cells just outside it, then the next. */
    private static final boolean[] RING1 = new boolean[61 * 61], RING2 = new boolean[61 * 61];

    static {
        boolean[] in = new boolean[61 * 61];
        for (int r = 0; r < 29; r++) for (int q = 0; q < 29; q++) if (EclipseArt.MOON[r].charAt(q) != '.') in[(r + 16) * 61 + q + 16] = true;
        ring(in, RING1);
        boolean[] both = new boolean[61 * 61];
        for (int i = 0; i < both.length; i++) both[i] = in[i] || RING1[i];
        ring(both, RING2);
    }

    private static void ring(boolean[] in, boolean[] out) {
        for (int y = 1; y < 60; y++)
            for (int x = 1; x < 60; x++) {
                if (in[y * 61 + x]) continue;
                for (int d = 0; d < 9 && !out[y * 61 + x]; d++) if (in[(y + d / 3 - 1) * 61 + x + d % 3 - 1]) out[y * 61 + x] = true;
            }
    }

    private static int ink(char ch) {
        return ch == 'a' ? 9 : ch == 'b' ? 10 : ch == 'c' ? 11 : ch - '0';
    }

    /** Draws a hand grid centred on (ox, oy), board y up; {@code reach} &lt; 0 draws it all, else cells within it of the middle. */
    private void grid(String[] g, double ox, double oy, double reach) {
        int cv = g.length / 2, cu = g[0].length() / 2;
        for (int r = 0; r < g.length; r++)
            for (int q = 0; q < g[r].length(); q++) {
                char ch = g[r].charAt(q);
                if (ch == '.') continue;
                if (reach >= 0 && Math.hypot(q - cu, r - cv) > reach) continue;
                put(ox + q - cu, oy + cv - r, ink(ch));
            }
    }

    /** The pale disc, hand-drawn; swelling in, only its middle out to {@code r} shows. */
    private void sun(double ox, double oy, double r, boolean mini) {
        String[] g = mini ? EclipseArt.MINI_SUN : EclipseArt.SUN;
        grid(g, ox, oy, r >= g.length / 2 ? -1 : r);
    }

    /** The dark disc, hand-drawn with its earthshine crescent on the left, turned so the crescent faces (sx, sy). */
    private void moon(double ox, double oy, double sx, double sy, boolean mini) {
        String[] g = mini ? EclipseArt.MINI_MOON : EclipseArt.MOON;
        int c = g.length / 2;
        for (int r = 0; r < g.length; r++)
            for (int q = 0; q < g.length; q++) {
                char ch = g[r].charAt(q);
                if (ch == '.') continue;
                int u = q - c, v = c - r, X, Y;
                if (Math.abs(sx) >= Math.abs(sy)) { X = sx <= 0 ? u : -u; Y = v; }
                else if (sy > 0) { X = v; Y = -u; }
                else { X = -v; Y = u; }
                put(ox + X, oy + Y, ink(ch));
            }
    }

    /** The corona: the two rings round the dark disc, then the hand-drawn petals out to a reach set by {@code grow} (0..1). */
    private void corona(double grow) {
        for (int y = 0; y < 61; y++)
            for (int x = 0; x < 61; x++) {
                int i = y * 61 + x;
                if (RING1[i]) put(x - 30, 30 - y, 0);
                else if (RING2[i]) put(x - 30, 30 - y, 1);
                else {
                    char ch = EclipseArt.CORONA[y].charAt(x);
                    if (ch != '.' && Math.hypot(x - 30, y - 30) <= 16 + 11 * grow) put(x - 30, 30 - y, ink(ch));
                }
            }
    }

    /** A prominence on the rim at {@code ang} degrees, its rows rising from the rim with {@code rise}, turned to the nearest quarter. */
    private void prominence(double ang, double rise) {
        double a = Math.toRadians(ang);
        double bx = Math.cos(a) * 15.5, by = Math.sin(a) * 15.5;
        int quarter = (int) Math.round(((ang - 90) % 360 + 360) % 360 / 90) % 4;
        String[] g = EclipseArt.PROM;
        int h = g.length, w = g[0].length(), show = (int) Math.ceil(h * rise);
        for (int r = h - show; r < h; r++)
            for (int q = 0; q < w; q++) {
                char ch = g[r].charAt(q);
                if (ch == '.') continue;
                double u = q - (w - 1) / 2.0, v = h - 1 - r;
                double X = quarter == 0 ? u : quarter == 1 ? -v : quarter == 2 ? -u : v;
                double Y = quarter == 0 ? v : quarter == 1 ? u : quarter == 2 ? -v : -u;
                put(bx + X, by + Y, ink(ch));
            }
    }

    /** The diamond ring: the hand-drawn bead and spikes at the rim toward {@code angDeg}, shown out to {@code k} (0..1), never over the dark disc. */
    private void diamond(double r, double angDeg, double k) {
        double a = Math.toRadians(angDeg), bx = Math.cos(a) * (r + 0.6), by = Math.sin(a) * (r + 0.6);
        String[] g = EclipseArt.DIAMOND;
        int cv = g.length / 2, cu = g[0].length() / 2;
        for (int row = 0; row < g.length; row++)
            for (int q = 0; q < g[row].length(); q++) {
                char ch = g[row].charAt(q);
                if (ch == '.' || Math.max(Math.abs(q - cu), Math.abs(row - cv)) > k * cu + 1) continue;
                double px = bx + q - cu, py = by + cv - row;
                if (Math.hypot(px, py) < r - 0.3) continue;
                put(px, py, ink(ch));
            }
    }

    /** Crumbles cells away from the outside in, in a hand-set order; the dark goes first so no ink specks stay on the target. */
    private void crumble(double k, int r) {
        if (k <= 0) return;
        for (int yi = 0; yi < SIZE; yi++) {
            for (int xi = 0; xi < SIZE; xi++) {
                int i = yi * SIZE + xi;
                if (buf[i] == 0) continue;
                double d = Math.hypot(xi - C + 0.5, yi - C + 0.5) / Math.max(1, r);
                double dark = buf[i] - 1 >= 6 && buf[i] - 1 <= 8 ? 0.75 : 0;
                if (FALL[Math.floorMod(xi * 3 + yi * 5 + seed, 7)] * 0.7 + 0.3 * (1 - Math.min(1, d)) - dark < k) buf[i] = 0;
            }
        }
    }

    /** A small eclipse: pops in over 40 ms, the dark disc a texel and a half in from the swing's side; crumbles from 220 ms. */
    private void mini(int t, int r, double dx, double dy, boolean crit) {
        if (t < 0) return;
        double pop = Math.min(1, 0.4 + t / 40.0);
        sun(0, 0, 4 * pop, true);
        moon(Math.round(dx * 1.6), Math.round(dy * 1.6), dx, dy, true);
        if (crit && t > 30 && t < 300) diamond(4, Math.toDegrees(Math.atan2(-dy, -dx)), t < 130 ? 1 : 1 - (t - 130) / 170.0);
        crumble(t < 220 ? 0 : (t - 220) / (crit ? 260.0 : 160.0), r);
    }

    /**
     * The skill eclipse. 0–60 ms the pale disc swells in; 0–150 ms the dark disc slides from two radii out on the swing's
     * side to centre (total) or to a quarter radius short (partial). Partial: holds to 300 ms and crumbles away. Total:
     * from 150 ms the corona grows over 90 ms, the diamond ring flashes for 160 ms, prominences rise; from 600 ms the
     * petals draw back to the ring and the dark disc breaks into ink shards that fall; gone by 950 ms.
     */
    private void eclipse(int t, double dx, double dy) {
        if (t < 0) return;
        double sunR = R * Math.min(1, 0.35 + t / 60.0 * 0.65);
        double slide = Math.min(1, t / (double) COVER);
        slide = 1 - (1 - slide) * (1 - slide);
        double from = 2.1 * R, to = total ? 0 : 0.27 * R;
        double off = from + (to - from) * slide;
        double mx = dx * off, my = dy * off;
        boolean covered = total && t >= COVER;
        if (!covered) {
            sun(0, 0, sunR, false);
            moon(Math.round(mx), Math.round(my), -dx, -dy, false);
            if (!total) crumble(t < 300 ? 0 : (t - 300) / 260.0, R);
            return;
        }
        int at = t - COVER;
        if (t < 600) {
            double grow = Math.min(1, at / 90.0) * 0.62;
            corona(grow / 0.62);
            moon(0, 0, -dx, -dy, false);
            double rise = Math.min(1, Math.max(0, (at - 20) / 80.0));
            for (int p : PROMS) prominence(p, rise);
            if (at < 160) diamond(R + 0.6, Math.toDegrees(Math.atan2(-dy, -dx)), at < 70 ? 1 : 1 - (at - 70) / 90.0);
            return;
        }
        // After: the petals draw back to the ring, the ring thins and goes; the disc breaks into falling shards
        int bt = t - 600;
        double back = Math.max(0, 1 - bt / 140.0) * 0.62;
        if (bt < 300) {
            corona(back / 0.62);
            if (bt > 60) crumble((bt - 60) / 240.0, R + 4);
        }
        shards(bt);
    }

    /** Nine ink shards from the dark disc, hand-drawn triangles at hand-set places, falling faster as they go. */
    private void shards(int bt) {
        if (bt > 350) return;
        for (int k = 0; k < SHARDS.length; k++) {
            int[] sh = SHARDS[k];
            double a = sh[0] * Math.PI / 8, d = sh[1] / 12.0 * R;
            double fall = bt * bt * 0.00012 * sh[2] / 10.0 + bt * 0.01;
            double px = Math.cos(a) * d * (1 + bt / 900.0), py = Math.sin(a) * d - fall;
            int size = 3 - k / 4 - (bt > 220 ? 1 : 0);
            if (size < 0) continue;
            String[] g = EclipseArt.SHARD[size];
            for (int r = 0; r < g.length; r++)
                for (int q = 0; q < g[r].length(); q++) put(px + q, py - r, ink(g[r].charAt(q)));
        }
    }
}
