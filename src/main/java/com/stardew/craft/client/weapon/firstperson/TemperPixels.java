package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The steel falchion's hand-drawn swing, "temper" (钢刀/刀光/art.py, ported line by line from ref.py): a white edge line
 * and a cool white row, then {@link #BAND}, hand-drawn, 32 columns a round: mirror steel with a few dark streaks, a
 * gold temper line wavering at an uneven period like a blade's hamon, and below it the temper colours bronze to violet to
 * deep blue; the last row is ink. As the band ages it cools a step patch by patch, then sheds from the back rows forward,
 * four columns by two rows at a time ({@link #PEEL}), each flashing before it goes, the edge last. In the carving cut the
 * temper line sits a row nearer the edge.
 */
public final class TemperPixels {
    static final int BASIC = 0, LINE = 1;
    /** White, cool white; steel light, mid, dark; gold pale, light, deep; bronze, violet, blue, deep blue; ink. */
    public static final int[] PAL = {0xFFFFFF, 0xF2F4F7, 0xD5D9E0, 0xA9AFBA, 0x7C8290, 0xFFF3C4, 0xF3DE9A, 0xDDB45E,
            0xB9784A, 0x8A4F8E, 0x3E4FA6, 0x263066, 0x1C2033};
    /** One step cooler, index for index. */
    private static final int[] COOL = {1, 2, 3, 4, 4, 6, 3, 8, 9, 10, 11, 11, 12};
    private static final String KEYS = "smdHhgbvun";
    private static final int[] IDX = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final String[] BAND = {
            "sssssmssssssssmsssssssmssssssmss",
            "ssmsssssdssssmsssssssssmssdsssss",
            "ssshhhsssmsssshHhhmsssssshhhsmss",
            "hhhggghhssmshHgggbhhssshhggbhhms",
            "gbgbbggbhhHhbgbbgbgghhhgbbbbbghh",
            "bbvbbbvbbbvvbbbvbbbbvbbvbbbvbbvb",
            "vvvvuvvvvuvvvvvuvvvuvvvvvuvvvvuv",
            "uuuuuuvuuunuuuuuuvuuuunuuuuuvuuu",
            "nnunnnnnnnunnnnnnunnnnnnnnunnnnn"};
    private static final float[] PEEL = {0.0f, 0.12f, 0.05f, 0.18f, 0.08f, 0.15f, 0.02f};

    private TemperPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((300 + 170 * (1 - s)) * life * clear);
        int col = (int) (len - a);
        float v = dpx / w;
        int row = Math.min(8, Math.max(0, (int) ((dpx - 2) / Math.max(1, w - 3) * 9) + (mode == LINE ? 1 : 0)));
        float patch = PEEL[(col / 4 + row / 2 * 3) % PEEL.length];
        float drop = dpx < 2 ? 1.08f : 0.95f - 0.45f * v + patch;
        if (k > drop) return Float.NaN;
        boolean flash = k > drop - 0.1f;
        int c;
        if (dpx < 1) c = 0;
        else if (dpx < 2) c = flash ? 0 : 1;
        else if (dpx >= w - 1 && w > 3) c = 12;
        else c = IDX[KEYS.indexOf(BAND[row].charAt(col % 32))];
        if (k > 0.38f + patch) c = COOL[c];
        return c;
    }
}
