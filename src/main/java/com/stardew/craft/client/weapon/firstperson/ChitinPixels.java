package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The insect head's hand-drawn swing, "structural chitin" (昆虫头/刀光/art.py, ported line by line from ref.py): a
 * white edge line, a light row, then overlapping chitin plates ({@link #PLATES}, hand-drawn, 40 columns a round), each
 * a bright lip, its body and a dark tail tucked under the next, and an ink back. The hue runs teal at the tail, violet
 * in the middle, rose at the head, and slides toward rose as the band ages. It sheds plate by plate from the tail, each
 * flashing a step brighter before it goes ({@link #PEEL}), the edge last. The dash's band is a step lighter, without
 * the ink back.
 */
public final class ChitinPixels {
    static final int BASIC = 0, DASH = 1;
    /** White, cool white; teal light to dark; violet light to dark; rose light to dark; ink. */
    public static final int[] PAL = {0xFFFFFF, 0xDDEFF2, 0x9FE0E8, 0x4FA3B8, 0x2F6F86, 0x173A4C, 0xC2A6E8, 0x8A6FC4,
            0x4A2F6E, 0x2E1F4A, 0xF6B3CE, 0xE46A9C, 0x9C3F6E, 0x5E2244, 0x1E2A4A};
    /** The light end of each hue's ramp: lip, body, tail and seam follow it. */
    private static final int[] ZONE = {2, 6, 10};
    private static final String[] PLATES = {
            "0011112223001122230011111122223001112223",
            "0011102223001122230011111122223001112223",
            "3001111222300112223001111112222300111222",
            "3001111222300112223001111212222300111222",
            "2300111122230011222300111111222230011122",
            "2300111122230012122300111111222230011122",
            "2230011112223001122230011111122223001112",
            "2230011112223001122230011111122223001102"};
    private static final float[] PEEL = {0.0f, 0.06f, 0.02f, 0.09f, 0.04f, 0.07f, 0.01f};

    private ChitinPixels() {}

    /** Which plate a cell belongs to: the lips counted along its row up to it. */
    private static int plate(int col, int row) {
        String r = PLATES[row];
        int n = 0;
        for (int i = 0; i <= col % 40; i++) if (r.charAt(i) == '0') n++;
        return n + col / 40 * 6;
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((300 + 180 * (1 - s)) * life * clear);
        int col = (int) (len - a);
        int row = Math.min(7, Math.max(0, (int) ((dpx - 2) / Math.max(1, w - 3) * 8)));
        float gone = dpx < 2 ? 1.05f : 0.6f + 0.35f * s + PEEL[plate(col, row) % PEEL.length];
        if (k > gone) return Float.NaN;
        boolean flash = k > gone - 0.1f;
        float u = 1 - s;
        int light = ZONE[Math.max(0, Math.min(2, (int) ((u * 0.85f + 0.35f * k) * 3)))];
        if (dpx < 1) return u > 0.65f || flash ? 0 : 1;
        if (dpx < 2) return flash ? 1 : light;
        if (dpx >= w - 1 && w > 3) return mode == DASH ? light + 2 : 14;
        int tone = PLATES[row].charAt(col % 40) - '0';
        if (mode == DASH) tone = Math.max(0, tone - 1);
        if (flash) tone = Math.max(0, tone - 1);
        return light + tone;
    }
}
