package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The dwarf sword's hand-drawn swing: a thick band of bronze with a row of angular runes carved down its middle and
 * filled with molten gold. A white edge line and a gold row, light bronze, then the rune row (gold strokes in a dark
 * groove), dark bronze streaked lighter behind it, a row of iron and an ink back. As it ages the gold in the runes
 * cools to orange and red copper; it sheds from the back forward, the runes after the bronze and the edge last, each
 * patch flashing a step brighter before it goes. The guard and the slam carry hotter gold.
 */
public final class RunePixels {
    static final int BASIC = 0, GUARD = 1, SLAM = 2;
    /** White, cream; pale gold, gold, orange gold, red copper, dark copper; bronze light, dark, groove; iron, dark iron; ink. */
    public static final int[] PAL = {0xFFFFFF, 0xF6E7C8, 0xFFF2B0, 0xF7CF5A, 0xE39A2B, 0xB5542A, 0x7A3420, 0xA4743F,
            0x6E4A2C, 0x4A3220, 0x6F6C78, 0x4B4956, 0x24212B};
    /** Our own dwarven runes, a stave with branches, five wide and seven tall. */
    public static final String[][] RUNES = {
            {"#....", "##...", "#.#..", "#..#.", "#.#..", "##...", "#...."},
            {"..#..", ".###.", "#.#.#", "..#..", "..#..", "..#..", ".#.#."},
            {"#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"},
            {"#####", "..#..", ".#.#.", "#...#", ".#.#.", "..#..", "..#.."},
            {"#.#.#", "#.#.#", ".###.", "..#..", "..#..", "..#..", "..#.."},
            {"..#..", "..#..", "#####", "..#..", ".#.#.", "#...#", "....."},
            {"#..#.", "#.#..", "##...", "#....", "##...", "#.#..", "#..#."},
            {".#.#.", "#.#.#", ".#.#.", "..#..", ".#.#.", "#.#.#", ".#.#."}};

    /** Hand-drawn (矮人剑/刀光/art.py): light streaks in the bronze below the runes, the iron row, the shedding order. */
    private static final String[] BRONZE = {"...L.......LL.....L.....", ".L.....L.......L.....L..", "......LL...L.......L...."};
    private static final String IRON = "..L...L....L..L.";
    private static final float[] PEEL = {0f, 0.11f, 0.04f, 0.17f, 0.07f, 0.14f, 0.02f};

    private RunePixels() {}

    public static boolean ink(int glyph, int col, int row) {
        String[] g = RUNES[Math.floorMod(glyph, 8)];
        return row >= 0 && row < 7 && col >= 0 && col < 5 && g[row].charAt(col) == '#';
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float col = len - a;
        float life = st.life() > 0 ? st.life() : 1;
        if (a < 2.5f && dpx < 2 && t < cut + 30) return 0;
        float v = dpx / w;
        float k = tau / ((320 + 180 * (1 - s)) * life * clear);
        // The rune row: seven rows tall in the middle of the band, squeezed where the band is thinner
        float rowH = Math.max(4, Math.min(7, w - 5));
        float top = 3 + Math.max(0, (w - 5 - rowH) / 2);
        boolean inRow = dpx >= top && dpx < top + rowH && w >= 8;
        int gcol = (int) col % 7, grow = (int) ((dpx - top) * 7 / rowH);
        boolean stroke = inRow && gcol < 5 && ink((int) col / 7 + st.seed(), gcol, grow);
        int ic = (int) col;
        float drop = dpx < 2 ? 1.1f + 0.5f * PEEL[ic / 5 % 7]
                : stroke ? 0.98f + 0.6f * PEEL[ic / 7 % 7]
                : 0.9f - 0.4f * v + PEEL[(ic / 4 + (int) dpx / 2 * 3) % 7];
        if (k > drop) return Float.NaN;
        boolean flash = k > drop - 0.1f;
        int c;
        if (dpx < 1) c = s > 0.75f ? 1 : 0;
        else if (dpx < 2) c = s > 0.8f ? 4 : 3;
        else if (stroke) {
            // Molten gold cooling: pale gold, gold, orange, red copper, dark copper
            float heat = (mode == BASIC ? 0 : 0.18f) + 1 - k * 1.1f - PEEL[(ic / 7 + 3) % 7];
            c = heat > 0.8f ? (grow % 3 == 0 ? 2 : 3) : heat > 0.55f ? 3 : heat > 0.35f ? 4 : heat > 0.18f ? 5 : 6;
        } else if (inRow && gcol < 5) c = 9;
        else if (dpx < top) c = 7;
        else if (dpx >= w - 1 && w > 4) c = 12;
        else if (dpx >= w - 2.5f) c = IRON.charAt(ic % 16) == 'L' ? 10 : 11;
        else c = BRONZE[(int) dpx % 3].charAt(ic % 24) == 'L' ? 7 : 8;
        if (flash && c > 1) c = c == 12 ? 11 : Math.max(0, c - 1);
        return c;
    }
}
