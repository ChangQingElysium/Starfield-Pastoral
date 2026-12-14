package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The crystal dagger's hand-drawn swing: a thin sliver of crystal. A white edge, pale and cyan
 * facets behind it, blue going to teal at the inner rim. It goes the way crystal breaks: cleavage
 * lines show across the band in a diamond lattice, each line catching the light for a moment, then
 * the band falls apart cell by cell along them. Everything stays inside the band. A glint runs
 * down the edge while the cut is fresh.
 */
public final class CrystalPixels {
    /** White, pale, light cyan, cyan, sky, blue, teal, slate, deep slate. */
    public static final int[] PAL = {0xF6FFFE, 0xD8FBF8, 0xB4F4F0, 0x9CF3EE, 0x7CCCE0, 0x78A4BC, 0x4E707C, 0x2F3F55, 0x1E2838};

    private CrystalPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        int sd = st.seed() * 197;
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((300 + 180 * (1 - s)) * life * clear);
        // The point at the head while the cut runs
        if (a < 2.5f && dpx < 2 && t < cut + 30) return a + dpx < 1.4f ? 0 : 1;
        // The diamond lattice: which cell this texel is in, and whether it sits on a cleavage line
        float u = (a + 1.7f * dpx) / 4.5f, v = (a - 1.7f * dpx) / 4.5f;
        int cu = (int) Math.floor(u), cv = (int) Math.floor(v);
        float fu = u - cu, fv = v - cv;
        boolean line = fu < 0.22f || fv < 0.22f;
        float cell = h32(cu, cv, sd + 5);
        // Each cell breaks away on its own, inner ones a little sooner
        float gone = 0.42f + 0.38f * cell + 0.25f * (1 - dpx / Math.max(1, w)) - 0.12f * s;
        if (k > gone) return Float.NaN;
        // A glint running down the edge, tip to root, while it is fresh
        if (dpx < 1 && k < 0.35f && Math.abs(a - len * k / 0.35f) < 1.5f) return 0;
        // Lines catch the light just before their cells go
        if (line && k > gone - 0.22f && k > 0.18f) return k > gone - 0.08f ? 0 : 2;
        if (dpx < 1) return k < 0.15f ? 0 : k < 0.4f ? 1 : 2;
        if (dpx < 2) return k < 0.25f ? 1 : k < 0.5f ? 2 : 3;
        if (dpx >= w - 1 && w >= 3) return k < 0.3f ? 6 : 7;
        float dd = dpx / Math.max(1, w), fog = vnoise(a / 3, dpx / 2, sd + 3);
        int c = dd < 0.4f ? 3 : dd < 0.75f ? 4 : 5;
        // Facets: alternate cells a step lighter or darker, like cut faces
        if ((cu + cv & 1) == 0) c--;
        if (fog > 0.72f) c--;
        c += (int) (k / 0.3f);
        return Math.max(1, Math.min(7, c));
    }
}
