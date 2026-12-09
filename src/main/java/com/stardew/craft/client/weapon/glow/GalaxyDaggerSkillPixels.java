package com.stardew.craft.client.weapon.glow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pixel painters for the galaxy dagger's two skills, all on boards one thirty-second of a block a
 * texel (the star nails are built at that density too). Painters write palette keys, which
 * {@link #rgb} turns into the star nail's colours: 1 to 9 run deep indigo-violet through blue and
 * ice cyan to white, c, a and b are the violet, lilac and pink-white of the nail's heart.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/galaxy_dagger_skill.js} (the star-rail
 * thrust: star lines and the star mark) and {@code galaxy_dagger_leap.js} (the star leap: the
 * departure silhouette, the gate, the supernova, the shock ring and the pin).
 */
public final class GalaxyDaggerSkillPixels {
    private GalaxyDaggerSkillPixels() {}

    /** Board texels per block. */
    public static final float TPB = 32;

    /** Writes palette key {@code ch} at board texel (x, y), y down. */
    @FunctionalInterface
    public interface Put {
        void put(int x, int y, char ch);
    }

    private static final String KEYS = "123456789cab";
    /** The palette in index order, for {@link PixelCanvas#upload(PixelGrid, int[])}. */
    public static final int[] PAL = new int[KEYS.length()];

    static {
        for (int i = 0; i < KEYS.length(); i++) PAL[i] = rgb(KEYS.charAt(i));
    }

    /** The palette index of key {@code ch}. */
    public static int index(char ch) {
        return Math.max(0, KEYS.indexOf(ch));
    }

    public static int rgb(char ch) {
        return switch (ch) {
            case '1' -> 0x24164F;
            case '2' -> 0x382A82;
            case '3' -> 0x3F48AD;
            case '4' -> 0x4A7BD6;
            case '5' -> 0x5FB0F0;
            case '6' -> 0x95DCFF;
            case '7' -> 0xCDF2FF;
            case '8' -> 0xF0FBFF;
            case 'c' -> 0x8A55D6;
            case 'a' -> 0xC08AF2;
            case 'b' -> 0xECD2FF;
            default -> 0xFFFFFF;
        };
    }

    /** The previews' three-key hash, kept as is so the scattered pieces fall where they were approved. */
    public static double h32(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFFFFL) / 4294967296.0;
    }

    static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    static double easeOut(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    // ------------------------------------------------------------------ star lines

    private static final String LINE_CORE = "998999789998999879998997", LINE_LO = "aaaaabaaaacaaaaabaaaacaa",
            LINE_HI = "__6____66___6____6__66__";
    private static final double[][] LINE_STARS = {{.22, 2, 0}, {.47, -2, 310}, {.71, 2, 620}, {.9, -2, 170}};

    /**
     * One texel of a star line, three wide: a white core broken by fainter runs, lilac on the inner
     * side, a little ice cyan on the outer, single stars beside it. {@code a} along the line
     * (0 to L-1), {@code j} across (-2 to 2), {@code t} ms since it started drawing; 0 is empty.
     */
    static char linePixel(int a, int j, double t, int L, double draw, int seed, int flow) {
        int head = draw <= 0 ? L : (int) Math.floor(clamp(t / draw) * L);
        if (a > head) return 0;
        int k = (a + seed * 7 + flow) % 24, ks = (a + seed * 7) % 24;
        if (a == head && head < L) return j == 0 ? '9' : Math.abs(j) == 1 ? 'b' : 0;
        if (a == head - 1 && head < L && Math.abs(j) == 1) return '7';
        boolean end = a == 0 || a == L - 1;
        if (j == 0) return LINE_CORE.charAt(k);
        if (end) return 0;
        if (j == -1) return LINE_LO.charAt(ks);
        if (j == 1) {
            char ch = LINE_HI.charAt(ks);
            return ch == '_' ? 0 : ch;
        }
        for (double[] st : LINE_STARS) {
            if (j != (int) st[1] || a != Math.round(st[0] * (L - 1))) continue;
            double ph = ((t + st[2] + seed * 137) % 1100) / 1100;
            return ph < .18 ? '9' : ph < .45 ? '7' : ph < .6 ? 'a' : 0;
        }
        return 0;
    }

    /** Where the bead that runs along a drawn line is, or -1. */
    static int lineBead(double t, int L, double period, int seed) {
        double ph = ((t + seed * 290) % period) / period * 1.6;
        return ph < 1 ? (int) Math.floor(ph * L) : -1;
    }

    /**
     * A star line stepped on a board from (x0, y0) to (x1, y1); {@code trim} texels left free at
     * each end for the nails, {@code keep} below 1 draws it in from both ends, the lilac side faces
     * (cx, cy).
     */
    public static void boardLine(Put put, double x0, double y0, double x1, double y1, double t, double draw, int seed,
            int flow, int trim, double keep, double cx, double cy) {
        double dx = x1 - x0, dy = y1 - y0;
        long n = Math.round(Math.max(Math.abs(dx), Math.abs(dy)));
        if (n <= 2L * trim + 1) return;
        boolean horiz = Math.abs(dx) >= Math.abs(dy);
        int L = (int) n - 2 * trim + 1, bead = t > draw ? lineBead(t, L, 900, seed) : -1;
        double mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
        int sg = horiz ? (cy > my ? 1 : -1) : (cx > mx ? 1 : -1);
        int lo = (int) Math.floor((1 - keep) * L / 2), hi = L - 1 - lo;
        for (int a = 0; a < L; a++) {
            if (a < lo || a > hi) continue;
            double s = (double) (a + trim) / n;
            int x = (int) Math.round(x0 + dx * s), y = (int) Math.round(y0 + dy * s);
            for (int j = -2; j <= 2; j++) {
                char ch = linePixel(a, j, t, L, draw, seed, flow);
                if (a == bead && Math.abs(j) <= 1) ch = j != 0 ? 'b' : '9';
                if (ch == 0) continue;
                put.put(horiz ? x : x - j * sg, horiz ? y - j * sg : y, ch);
            }
        }
    }

    // ------------------------------------------------------------------ the star mark

    public static final int MARK_N = 31, MARK_C0 = 15;
    public static final double MARK_R = 11.5;
    private static final String[][] POLE = {{"..c..", ".cac.", "cabac", ".cac.", "..c.."}, {"..a..", ".aba.", "ab9ba", ".aba.", "..a.."}};
    private static final int[] RING_DROP = {3, 6, 0, 5, 2, 7, 1, 4};

    /** A midpoint circle of radius R: texel offsets with their angle (from straight up, clockwise), sorted by angle. */
    public static List<double[]> midCircle(int R) {
        List<int[]> o = new ArrayList<>();
        int x = R, y = 0, e = 1 - R;
        while (x >= y) {
            int[][] eight = {{x, y}, {y, x}, {-y, x}, {-x, y}, {-x, -y}, {-y, -x}, {y, -x}, {x, -y}};
            for (int[] p : eight) o.add(p);
            y++;
            if (e < 0) e += 2 * y + 1;
            else {
                x--;
                e += 2 * (y - x) + 1;
            }
        }
        Map<String, int[]> k = new LinkedHashMap<>();
        for (int[] p : o) k.put(p[0] + "," + p[1], p);
        List<double[]> out = new ArrayList<>();
        for (int[] p : k.values()) {
            double g = Math.atan2(p[0], -p[1]);
            if (g < 0) g += Math.PI * 2;
            out.add(new double[] {p[0], p[1], g});
        }
        out.sort((p, q) -> Double.compare(p[2], q[2]));
        return out;
    }

    private static final List<double[]> RING_OUT = midCircle(12), RING_IN = midCircle(11), RING_FILL = new ArrayList<>();

    static {
        for (int y = -13; y <= 13; y++) {
            for (int x = -13; x <= 13; x++) {
                double r = Math.hypot(x, y);
                if (r > 11.25 && r < 11.75 && !has(RING_OUT, x, y) && !has(RING_IN, x, y)) {
                    double g = Math.atan2(x, -y);
                    if (g < 0) g += Math.PI * 2;
                    RING_FILL.add(new double[] {x, y, g});
                }
            }
        }
    }

    private static boolean has(List<double[]> ring, int x, int y) {
        for (double[] p : ring) if (p[0] == x && p[1] == y) return true;
        return false;
    }

    /** A ratchet: {@code inc} more every {@code step} ms, eased over the first 40 ms of each step. */
    public static double ratchet(double t, double step, double inc) {
        double k = Math.max(0, t) / step;
        double i = Math.floor(k), f = Math.min(1, (k - i) * step / 40);
        return (i + f * f * (3 - 2 * f)) * inc;
    }

    private static int[] at(double r, double g) {
        return new int[] {(int) Math.round(Math.sin(g) * r), (int) Math.round(-Math.cos(g) * r)};
    }

    /**
     * The star mark without its triangle of lines: the outer ring engraved clockwise from the top
     * and lit from the upper left, twelve ticks and eight inner dots ticking round opposite ways,
     * the pole star blinking in the middle, a single star in each segment between triangle and ring.
     * The last 700 ms the ring drops away an eighth at a time. {@code spin}: the nails' turn.
     */
    public static void paintMark(Put put, double t, double life, double spin) {
        int C = MARK_C0;
        double draw = 260, sweep = clamp(t / draw) * Math.PI * 2, fade = clamp((life - t) / 700);
        int drop = (int) Math.floor(fade * 8);
        if (t > draw && fade > .15) {
            for (int i = 0; i < 8; i++) {
                int[] p = at(5, i * Math.PI / 4 - Math.floor(t / 400) * Math.PI / 12);
                put.put(C + p[0], C + p[1], i % 2 != 0 ? '6' : 'a');
            }
        }
        if (t > draw * .5 && fade > .05) {
            String[] f = POLE[((int) Math.floor(t / 350)) % 3 == 0 ? 1 : 0];
            for (int y = 0; y < 5; y++) {
                for (int x = 0; x < 5; x++) if (f[y].charAt(x) != '.') put.put(C + x - 2, C + y - 2, f[y].charAt(x));
            }
        }
        for (double[] p : RING_OUT) {
            if (!ringOn(p[2], sweep, fade, drop)) continue;
            double l = Math.cos(p[2] - Math.PI * 1.75);
            put.put(C + (int) p[0], C + (int) p[1], l > .55 ? 'a' : l > -.35 ? 'c' : '2');
        }
        for (List<double[]> ring : List.of(RING_IN, RING_FILL)) {
            for (double[] p : ring) {
                if (!ringOn(p[2], sweep, fade, drop)) continue;
                double l = Math.cos(p[2] - Math.PI * 1.75);
                put.put(C + (int) p[0], C + (int) p[1], l > .55 ? 'b' : l > -.35 ? 'a' : 'c');
            }
        }
        if (t < draw) {
            int[] p = at(11.5, sweep), q = at(12.5, sweep);
            put.put(C + p[0], C + p[1], '9');
            put.put(C + q[0], C + q[1], '7');
        }
        if (t > draw * .6 && fade > .3) {
            for (int i = 0; i < 12; i++) {
                double g = i * Math.PI / 6 + Math.floor(t / 300) * Math.PI / 24;
                boolean major = i % 3 == 0;
                int[] p = at(13.4, g);
                put.put(C + p[0], C + p[1], major ? '8' : '6');
                if (major) {
                    int[] q = at(14.5, g);
                    put.put(C + q[0], C + q[1], '7');
                }
            }
        }
        if (t > draw) {
            for (int i = 0; i < 3; i++) {
                int[] p = at(8.6, -(spin + Math.PI / 2 + Math.PI / 3 + i * 2.0944) + Math.PI / 2);
                double ph = ((t + i * 430) % 1300) / 1300;
                put.put(C + p[0], C + p[1], ph < .25 ? '9' : '7');
                if (ph < .25) {
                    put.put(C + p[0] + 1, C + p[1], 'a');
                    put.put(C + p[0] - 1, C + p[1], 'a');
                    put.put(C + p[0], C + p[1] + 1, 'a');
                    put.put(C + p[0], C + p[1] - 1, 'a');
                }
            }
        }
    }

    private static boolean ringOn(double g, double sweep, double fade, int drop) {
        if (g > sweep) return false;
        if (fade >= 1) return true;
        int seg = (int) Math.floor(g / (Math.PI / 4)), idx = 0;
        for (int i = 0; i < RING_DROP.length; i++) if (RING_DROP[i] == seg) idx = i;
        return idx < drop;
    }

    /** The shards a nail breaks into: direction, size in texels, colour. */
    public static final double[][] SHARD_DIRS = {{.9, .5, .2}, {-.7, .8, .1}, {.2, 1, -.3}, {-.4, -.2, .9}, {.6, -.5, .5},
            {-.9, .1, -.4}, {.1, .3, 1}, {.5, .9, .4}, {-.3, .6, -.8}, {.8, -.1, -.6}};
    public static final int[] SHARD_SIZE = {2, 1, 1, 2, 1, 1, 2, 1, 1, 1};
    public static final char[] SHARD_COL = {'6', '8', 'a', '4', '7', 'c', '5', '9', '6', 'b'};

    // ------------------------------------------------------------------ the star leap

    /** Screen cell of the departure silhouette and the landing streaks: 3 pixels at 720 lines. */
    public static int cell(int screenHeight) {
        return Math.max(1, Math.round(screenHeight / 240f));
    }

    /** Silhouette timing from the leap: holds, then a crumble line climbs from the feet to the head. */
    public static final float GHOST_HOLD = 260, GHOST_CRUMBLE = 560, GHOST_CUBE_LIFE = 600, GHOST_Y0 = -.05f, GHOST_Y1 = 2.1f;
    public static final float GHOST_END = GHOST_HOLD + GHOST_CRUMBLE + 40;

    public static float ghostCrumbleY(float g) {
        if (g < GHOST_HOLD) return -9;
        return GHOST_Y0 + (GHOST_Y1 - GHOST_Y0) * Math.min(1, (g - GHOST_HOLD) / GHOST_CRUMBLE);
    }

    private static final char[] LIFE_RAMP = {'8', '7', '6', 'a', 'c', 'c', '2', '2', '1'};

    /** A crumbled cube's colour {@code q} through its life: ice cooling into violet; a few flash white first. */
    public static char cubeColor(double q, int k) {
        if (q < .08 && h32(k, 5, 9) < .25) return '9';
        double j = Math.max(0, Math.min(.999, q + (h32(k, 4, 9) - .5) * .16));
        return LIFE_RAMP[(int) Math.floor(j * LIFE_RAMP.length)];
    }

    /** Leap timing: the stab lands {@code CONTACT} after the leap; the pin holds as long as the target is frozen. */
    public static final float CONTACT = 42, GATE_MS = 360, NOVA_MS = 260, SHOCK_MS = 300, PIN_MS = 800, EDGE_MS = 220;

    public static final int GATE_N = 40;

    /** The gate behind the landing: full open, then closing a step every 40 ms; eight ticks close with it. */
    public static void paintGate(Put put, double t) {
        if (t < 0 || t > GATE_MS) return;
        int C = GATE_N / 2 - 1;
        long r = Math.round(17 * (1 - easeOut((Math.floor(t / 40) * 40 - 80) / 280)));
        if (r < 2) return;
        for (double[] p : midCircle((int) r)) put.put(C + (int) p[0], C + (int) p[1], t < 60 ? '9' : '6');
        for (double[] p : midCircle((int) r - 1)) put.put(C + (int) p[0], C + (int) p[1], t < 60 ? '9' : '8');
        double rot = Math.floor(t / 40) * Math.PI / 16;
        for (int i = 0; i < 8; i++) {
            double g = i * Math.PI / 4 + rot;
            put.put(C + (int) Math.round(Math.sin(g) * (r + 1.6)), C - (int) Math.round(Math.cos(g) * (r + 1.6)), i % 2 != 0 ? 'a' : '7');
        }
        double[][] stars = {{.3, -.4}, {-.5, .1}, {.1, .55}, {-.2, -.6}, {.6, .3}};
        char[] cols = {'a', '7', 'a', '8', '7'};
        for (int i = 0; i < stars.length; i++) put.put(C + (int) Math.round(stars[i][0] * r), C + (int) Math.round(stars[i][1] * r), cols[i]);
    }

    /** Stars drawn into the closing gate, from about a block out. */
    public static final double[][] GATE_STARS = {{.9, .2}, {-.7, .6}, {.3, -.95}, {-1, -.2}, {.6, .8}, {-.3, 1}, {1, -.5},
            {-.8, -.7}, {.1, 1.1}, {-.5, -1}, {.95, .55}, {-1.05, .35}};

    private static final double[][] EDGE_STREAKS = {{0, .18}, {0, .52}, {0, .83}, {1, .3}, {1, .66}, {1, .9}, {2, .12}, {2, .4},
            {2, .71}, {3, .22}, {3, .58}, {3, .86}};

    /** Landing streaks on a w×h grid of screen cells: from the left, right, top and bottom edges toward the middle. */
    public static void edgeStreaks(Put put, double t, int w, int h) {
        if (t < 0 || t > EDGE_MS) return;
        double k = easeOut(t / EDGE_MS);
        for (int i = 0; i < EDGE_STREAKS.length; i++) {
            int side = (int) EDGE_STREAKS[i][0];
            double f = EDGE_STREAKS[i][1];
            int L = 10 + (i * 7) % 9;
            double reach = .06 + .16 * k, fade = t > 150 ? 1 - (t - 150) / 70 : 1;
            for (int a = 0; a < L * fade; a++) {
                double s = reach - a * .004;
                if (s < 0) break;
                double x, y;
                if (side < 2) {
                    x = side == 0 ? s * w : w - 1 - s * w;
                    y = f * h;
                } else {
                    y = side == 2 ? s * h : h - 1 - s * h;
                    x = f * w;
                }
                char ch = a == 0 ? '9' : a < 3 ? '8' : a < L * .5 ? '6' : 'a';
                int xi = (int) Math.round(x), yi = (int) Math.round(y);
                put.put(xi, yi, ch);
                if (a < L * .5) {
                    if (side < 2) put.put(xi, yi + 1, ch);
                    else put.put(xi + 1, yi, ch);
                }
            }
        }
    }

    public static final int NOVA_N = 48;

    /**
     * The supernova on the wound: an eight-point star, four long and four short arms, that grows,
     * then thins and cools, the short arms going out first. {@code big}: the mark was consumed.
     */
    public static void paintNova(Put put, double t, boolean big) {
        if (t < 0 || t > NOVA_MS) return;
        int C = NOVA_N / 2 - 1;
        double tq = Math.floor(t / 20) * 20, grow = tq < 50 ? .35 + .65 * tq / 50 : 1;
        double shrink = tq < 90 ? 1 : 1 - (tq - 90) / (NOVA_MS - 90), sc = (big ? 1.25 : 1) * grow;
        int cool = tq < 70 ? 0 : tq < 140 ? 1 : 2;
        char[][] mid = {{'9', '8', '7'}, {'7', '6', 'a'}, {'6', 'a', 'c'}};
        for (int i = 0; i < 8; i++) {
            boolean diag = i % 2 == 1;
            if (diag && tq > 170) continue;
            double L = (diag ? 11 : 21) * sc * (diag ? Math.max(0, 1 - (tq - 90) / 80) : shrink);
            if (L < 1) continue;
            double w0 = diag ? 1.5 : 2.5, g = i * Math.PI / 4, dx = Math.sin(g), dy = -Math.cos(g), px = -dy, py = dx;
            for (int r = 0; r <= L; r++) {
                double f = r / L;
                long w = Math.round(w0 * Math.pow(1 - f, 1.4) * (tq < 90 ? 1 : shrink));
                for (long j = -w; j <= w; j++) {
                    boolean edge = Math.abs(j) == w && w > 0;
                    char ch = f < .3 ? (edge ? '8' : '9') : f < .6 ? (edge ? '6' : mid[0][cool]) : f < .85 ? (edge ? 'a' : mid[1][cool]) : mid[2][cool];
                    put.put(C + (int) Math.round(dx * r + px * j), C + (int) Math.round(dy * r + py * j), ch);
                }
            }
        }
        long cr = Math.round((tq < 90 ? 3 : 3 * shrink + .5) * (big ? 1.2 : 1));
        for (long y = -cr - 1; y <= cr + 1; y++) {
            for (long x = -cr - 1; x <= cr + 1; x++) {
                double d = Math.hypot(x, y);
                if (d <= cr) put.put(C + (int) x, C + (int) y, '9');
                else if (d <= cr + 1 && tq < 140) put.put(C + (int) x, C + (int) y, 'b');
            }
        }
    }

    public static final int SHOCK_N = 56;

    /** The shock ring pushed along the stab: grows a step every 30 ms, sixteen arcs dropping out as it grows. */
    public static void paintShock(Put put, double t, boolean big, int seed) {
        if (t < 0 || t > SHOCK_MS) return;
        int C = SHOCK_N / 2 - 1;
        double tq = Math.floor(t / 30) * 30, q = tq / SHOCK_MS;
        long r = Math.round(4 + (big ? 22 : 17) * easeOut(q));
        double keep = 1.15 - q * 1.1;
        char[] col = q < .2 ? new char[] {'9', '9'} : q < .45 ? new char[] {'8', '6'} : q < .7 ? new char[] {'6', 'a'} : new char[] {'a', 'c'};
        for (int k = 0; k < 2; k++) {
            for (double[] p : midCircle((int) r - k)) {
                int seg = (int) Math.floor(p[2] / (Math.PI / 8));
                if (h32(seg, seed, 31) > keep) continue;
                put.put(C + (int) p[0], C + (int) p[1], col[k]);
            }
        }
    }

    /** The two small stars that orbit the pinned nail, two frames each. */
    public static final String[][] PIN_STAR = {{"..a..", "..8..", "a898a", "..8..", "..a.."}, {".....", "..a..", ".a9a.", "..a..", "....."}};
}
