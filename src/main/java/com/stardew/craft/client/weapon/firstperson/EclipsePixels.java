package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The shadow dagger's hand-drawn swing: the lit limb of a dark moon. A white edge line, one texel of pale lilac, then
 * the band sinks fast through lilac, violet and deep violet to ink at its back. Light only on the edge. Near the
 * tail, three Baily's beads sit on the edge: two texels of white with a pale lilac texel either side along the edge.
 * The band clears from its back (the dark goes first), so the lit edge is the last to fade.
 */
public final class EclipsePixels {
    static final int BASIC = 0, THRUST = 1;
    /** White, pale lilac, light lilac, lilac, violet, deep violet, ink violet, ink. */
    public static final int[] PAL = {0xFBF7FF, 0xE3D6F7, 0xBBA4E6, 0x9479C9, 0x6A4E96, 0x4A3672, 0x33244F, 0x22173A};
    private static final float[] BEADS = {0.62f, 0.73f, 0.83f};

    /** Hand-drawn (暗影匕首/刀光/art.py): the band's grain, edge side first, and the shedding order. */
    private static final String[] BAND = {"333433334333343333334333", "344443444434444344443444", "455545554455545555455545", "566656665566656666566656", "667676677667666776667676", "777677777767777767777677"};
    private static final float[] PEEL = {0f, 0.12f, 0.05f, 0.17f, 0.08f, 0.02f, 0.14f};

    private EclipsePixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st, int mode) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        if (a < 2 && dpx < 2 && t < cut + 25) return 0;
        float v = dpx / w;
        // The dark back goes first, the lit edge last
        float k = tau / ((250 + 160 * (1 - s)) * life * clear);
        int ic = (int) a + st.seed() * 5;
        float keep = dpx < 1 ? 1.25f : dpx < 2 ? 1.05f : 0.85f - 0.5f * v + PEEL[Math.floorMod(ic / 3 + (int) dpx / 2 * 3, 7)];
        if (k > keep) return Float.NaN;
        // Baily's beads on the edge near the tail
        if (mode != THRUST && dpx < 2 && len > 20) {
            for (float b : BEADS) {
                float d = Math.abs(a - b * len);
                if (d < 1) return 0;
                if (d < 2 && dpx < 1) return 1;
            }
        }
        if (dpx < 1) return mode == THRUST || s < 0.6f ? 0 : 1;
        if (dpx < 2 && s > 0.3f) return 1;
        return BAND[Math.min(5, (int) (v * 6))].charAt(Math.floorMod(ic, 24)) - '0';
    }
}
