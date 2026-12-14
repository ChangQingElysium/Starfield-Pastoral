package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The claymore's hand-drawn swing, "folded steel" (大剑/刀光/art.py, ported line by line from ref.py): a white edge line,
 * a bright steel row, then the folded layers of the ghost greatsword's own steel ({@link #WAVE}, hand-drawn, 32 columns
 * a round), and an ink back. The layers darken a step, then the band peels from the tip back in six-column runs
 * ({@link #PEEL}). Fold-back's first cut is narrow and lingers for the return; the return's edge is doubled, two bright
 * lines with an ink seam between.
 */
public final class FoldPixels {
    static final int BASIC = 0, OUT = 1, RETURN = 2;
    /** Steel white, cold silver, light steel, blue-grey, mid steel, deep steel, indigo, ink. */
    public static final int[] PAL = {0xF4F6FA, 0xD2DAE8, 0xAEB8D2, 0x8894B8, 0x64709A, 0x465070, 0x2E3248, 0x1C1E30};
    private static final String[] WAVE = {
            "12212333221122233321112223333211",
            "21223332212223332211222333322112",
            "32233322332333322233323333223323",
            "33343322343443322334443332234433",
            "43443323444433233444433223344443",
            "44543334544433344554433344455443",
            "55444345554443455544433455544454",
            "54455455644554556644554556645545",
            "65556556655665566655665566556656"};
    private static final float[] PEEL = {0f, 0.05f, 0.02f, 0.08f, 0.03f, 0.06f};

    private FoldPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((320 + 200 * (1 - s)) * life * clear * (mode == OUT ? 1.6f : 1));
        float gone = 0.62f + 0.35f * (1 - s) + PEEL[(int) a / 6 % PEEL.length];
        if (k > gone) return Float.NaN;
        int row = Math.min(11, (int) (dpx / w * 12));
        int cool = k > 0.4f ? 1 : 0;
        if (mode == RETURN && row < 3) return row == 1 ? 7 : cool;
        if (row == 0) return cool;
        if (row == 1) return 1 + cool;
        if (row == 11) return 7;
        return Math.min(7, WAVE[row - 2].charAt((int) a % 32) - '0' + cool);
    }
}
