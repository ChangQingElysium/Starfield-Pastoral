package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The bone sword's hand-drawn swing, "bone saw" (骨剑/刀光/art.py, ported line by line from ref.py): an ivory band with
 * a cold white edge and a row of vertebrae along its back ({@link #SPINE}, a notch between each). It goes along two
 * hand-drawn cracks ({@link #CRACKS}): they show as ink lines, the edge dulls, then the three pieces between them
 * fall one after another, each a step darker just before it goes. The bone fracture's swing has a two-row white edge.
 */
public final class BoneSawPixels {
    /** White, cold white, ivory light to slate, joint dark, crack ink. */
    public static final int[] PAL = {0xFFFFFF, 0xFCF8EC, 0xEEE6D2, 0xD8CEB8, 0xB8AE9E, 0x948C88, 0x6E6870, 0x4A4552, 0x1E1A26};
    private static final String BODY = "122333444";
    private static final int[] JITTER = {0, 0, 1, 0, -1, 0, 0, 1, 0, 0, -1, 0, 1, 0, 0, -1};
    private static final String[] SPINE = {"6544444444444456", "76555555555556.7", ".7666666666667..", "..77777777777..."};
    /** The two cracks of each 32 columns, as the column each crosses each row 0–12 at. */
    private static final int[][] CRACKS = {{5, 5, 6, 6, 7, 8, 8, 9, 10, 10, 11, 11, 12}, {19, 19, 20, 21, 21, 22, 23, 23, 24, 25, 25, 26, 26}};
    private static final float[] DROP = {0.66f, 0.52f, 0.74f};

    private BoneSawPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, boolean skill) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((380 + 220 * (1 - s)) * life * clear);
        float tail = 0.28f * (1 - s);
        int row = Math.min(12, (int) (dpx / w * 13));
        int x = (int) a % 32;
        int chunk = 0;
        boolean onCrack = false;
        for (int[] cr : CRACKS) {
            if (x > cr[row]) chunk++;
            if (x == cr[row]) onCrack = true;
        }
        float gone = DROP[chunk] + tail;
        if (k > gone) return Float.NaN;
        if (onCrack && k > 0.25f + tail * 0.5f) return k < gone - 0.05f ? 8 : Float.NaN;
        int c;
        if (row >= 9) {
            char ch = SPINE[row - 9].charAt((int) a % 16);
            if (ch == '.') return Float.NaN;
            c = ch - '0';
        } else if (row == 0 || skill && row == 1) {
            c = skill ? 0 : 1;
            if (k > 0.4f + tail) c = 3;
        } else c = BODY.charAt(Math.max(1, Math.min(8, row + JITTER[(int) a % 16]))) - '0';
        if (k > gone - 0.08f) c = Math.min(7, c + 1);
        return c;
    }
}
