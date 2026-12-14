package com.stardew.craft.client.weapon.firstperson;


import java.util.function.DoubleUnaryOperator;

/**
 * The iron dirk's hand-drawn swing: a narrow band of cold iron. A white edge line, pale steel, grey, a row of
 * blue-grey iron and a black-iron back with forge scale in it, short dark flakes placed every few texels along the
 * back. It sheds from the back forward, each patch going a step lighter as it flakes off, the edge last. The thrust's
 * band is a touch brighter and keeps its white longer.
 */
public final class ColdIronPixels {
    static final int BASIC = 0, THRUST = 1;
    /** White, frost; pale steel, steel, grey, blue iron, dark iron, black iron, ink. */
    public static final int[] PAL = {0xFFFFFF, 0xE9EEF4, 0xC6CED8, 0xA9B2BE, 0x8B95A3, 0x6E7A8C, 0x4C5466, 0x343947,
            0x1E2029};

    /** Hand-drawn (铁制短剑/刀光/art.py): darker flecks in the steel row and the shedding order. */
    private static final String[] STEEL = {"..L.....L......L....", "......L.....L.....L.", "L...L.......L...L..."};
    private static final float[] PEEL = {0f, 0.12f, 0.05f, 0.16f, 0.08f, 0.02f, 0.14f};

    private ColdIronPixels() {}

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
        if (a < 2 && dpx < 2 && t < cut + 25) return 0;
        float v = dpx / w;
        float k = tau / ((260 + 160 * (1 - s)) * life * clear);
        int ic = (int) col + st.seed() * 5;
        float drop = dpx < 1.5f ? 1.1f + 0.5f * PEEL[Math.floorMod(ic / 4, 7)]
                : 0.88f - 0.42f * v + PEEL[Math.floorMod(ic / 3 + (int) dpx / 2 * 3, 7)];
        if (k > drop) return Float.NaN;
        boolean flake = k > drop - 0.1f;
        int c;
        if (dpx < 1) c = mode == THRUST || s < 0.7f ? 0 : 1;
        else if (v < 0.3f) c = 2;
        else if (v < 0.52f) c = STEEL[(int) dpx % 3].charAt(Math.floorMod(ic, 20)) == 'L' ? 4 : 3;
        else if (dpx >= w - 1 && w > 3) c = 8;
        else {
            // Forge scale: two-texel dark flakes on the back, placed every seven columns, staggered by row
            int cc = (int) col + ((int) dpx % 2) * 3;
            boolean scale = cc % 7 < 2 && v > 0.6f;
            c = scale ? 7 : v > 0.75f ? 6 : 5;
        }
        if (flake && c > 1) c = c == 8 ? 6 : Math.max(1, c - 2);
        return c;
    }
}
