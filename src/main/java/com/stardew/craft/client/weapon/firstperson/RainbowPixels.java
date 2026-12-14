package com.stardew.craft.client.weapon.firstperson;

import java.util.function.DoubleUnaryOperator;

/**
 * The meowmere's hand-drawn swing, 「棱镜弧」 (喵剑/刀光/art.py keeps the same tables): the blade's prism light.
 *
 * <p>A white comet head; a one-pixel cutting edge, white near the head and then the light of the hue under it, that
 * breaks into dashes ({@link #DASH}) as it goes. Behind it the prism: hues change along the arc, not across it, in
 * hand-set runs ({@link #SEG}, {@link #ORDER}) whose borders lean back with the swing; each hue light on its outer
 * rows and its base inside, with hand-drawn flecks ({@link #FLECK}); one pixel of deep lilac lines the inside. It
 * closes from the inside out with a ragged edge ({@link #RAG}). Prism glints (small four-point crosses) sit in it at
 * hand-set places and twinkle a little after it shuts; on a wide swing one small paw print is pressed in it.
 */
public final class RainbowPixels {
    /** White, warm white; cyan, sky, lilac, pink, apricot, each light then base; deep lilac; paw pink. */
    public static final int[] PAL = {0xFFFFFF, 0xFFF6EC, 0xC6F4F6, 0x86DCEA, 0xCCDDFF, 0x94B6FF, 0xE0CFFF, 0xB596F4, 0xFFD3E8,
            0xFF97C6, 0xFFE3C2, 0xFFB982, 0x8466D2, 0xF59AB9};
    /** Lengths of the hue runs along the arc, in texels, and the hue of each run (0 cyan … 4 apricot). Hand-set. */
    private static final int[] SEG = {7, 9, 6, 8, 10, 7, 8, 6, 9};
    private static final int[] ORDER = {0, 1, 2, 3, 4, 1, 3, 0, 2};
    private static final int SEG_SUM = 70;
    /** Light flecks inside each hue's base: '#' light, '.' base; two rows, 31 long. */
    private static final String[] FLECK = {"..#....#.....##.......#...#....", "....#.......#......#.....#....."};
    /** The cutting edge as it breaks up: '#' kept, '.' gone. */
    private static final String DASH = "###.####..###.#####.##..####.###..";
    /** The ragged closing edge: how many texels this column's edge is ahead or behind. */
    private static final int[] RAG = {0, 1, 1, 0, -1, 0, 0, 1, 0, -1, -1, 0, 1, 1, 1, 0, 0, -1, 0, 1, 0, 0, -1, 0};
    /** Glints in the prism: column (in a 46-column repeat), depth as a share of the width, when it twinkles off. */
    private static final float[][] GLINTS = {{5, 0.45f, 0}, {17, 0.7f, 1}, {26, 0.35f, 2}, {38, 0.6f, 1}};
    /** The paw print pressed in a wide swing: its offset from the column and row it is set at. Toes, then the pad. */
    private static final int[][] PAW = {{-1, -2}, {1, -2}, {-2, -1}, {2, -1}, {-1, 0}, {0, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};

    private RainbowPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w + 0.5f) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life0 = (st.life() > 0 ? st.life() : 1) * clear;
        int ai = (int) a, di = (int) dpx, sd = st.seed() * 7;
        // Comet head
        if (a < 3.5f && dpx < 3.5f && t < cut + 40) {
            float m = a + dpx;
            if (m < 1.6f) return 0;
            if ((a < 0.9f || dpx < 0.9f) && m < 3.4f) return 1;
        }
        int hue = hueAt(a + dpx * 0.7f + sd);
        float bodyLife = (300 + 180 * (1 - s)) * life0, k = tau / bodyLife;
        // Glints: a white heart and arms of the light hue; they outlast the prism a little, twinkling
        if (w >= 5) {
            int col = Math.floorMod(ai + sd, 46);
            for (float[] gl : GLINTS) {
                int gx = (int) gl[0], gy = Math.max(2, Math.round(gl[1] * w));
                int dx = col - gx, dy = di - gy;
                if (Math.abs(dx) + Math.abs(dy) > 1 || tau < 25 || k > 1.25f) continue;
                if (k > 0.8f && ((int) (t / 45) + (int) gl[2]) % 3 == 0) continue;
                return dx == 0 && dy == 0 ? 0 : 2 + hueAt(gx + gy * 0.7f + sd) * 2;
            }
        }
        // The cutting edge
        if (dpx < 1.2f) {
            float life = (140 + 90 * (1 - s)) * life0;
            if (tau < life && !(tau > life * 0.5f && DASH.charAt(Math.floorMod(ai + sd, DASH.length())) == '.')) {
                return a < 5 ? 0 : s < 0.25f ? 1 : 2 + hue * 2;
            }
        }
        // The prism body, closing from the inside out
        float edge = w * (1 - k) + RAG[Math.floorMod(ai + sd, RAG.length)] * Math.min(1, k * 3);
        if (k >= 1 || dpx > edge) return Float.NaN;
        // One small paw print on a wide swing, pressed in once the tip has passed
        if (w >= 7 && tau > 40 && k < 0.75f) {
            int px = Math.floorMod(ai + sd, 62) - 31, py = di - Math.round(w * 0.55f);
            for (int[] p : PAW) if (p[0] == px && p[1] == py) return 13;
        }
        if (dpx > edge - 1.1f) return 12;
        boolean light = dpx < 2.3f || FLECK[di % 2].charAt(Math.floorMod(ai + sd, FLECK[0].length())) == '#';
        return 2 + hue * 2 + (light ? 0 : 1);
    }

    /** The hue of the run at {@code p} texels along the arc. */
    private static int hueAt(float p) {
        int q = Math.floorMod((int) Math.floor(p), SEG_SUM);
        for (int i = 0; i < SEG.length; i++) {
            if (q < SEG[i]) return ORDER[i];
            q -= SEG[i];
        }
        return 0;
    }
}
