package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import java.util.function.DoubleUnaryOperator;

/**
 * The wicked kris's hand-drawn swing: a serpent. The band's inner rim waves like a kris blade, a
 * snake's body. A bright venom edge, a green belly line behind it, then rows of dark purple scales,
 * each lit along its top and shadowed below, offset row to row. It goes from the tail: the scales
 * shed one by one, and drops of venom run from the edge inward through the body before it is gone.
 * Everything stays inside the band. A fang of light sits at the head while the cut runs.
 */
public final class VenomPixels {
    /** Pale venom, venom, green, deep green, scale light, purple, deep purple, dark, shadow. */
    public static final int[] PAL = {0xE8FF9A, 0xB6E85A, 0x74C84E, 0x3E8C50, 0x9A6A8E, 0x7C4F6E, 0x4A354C, 0x2E2140, 0x1A1228};

    private VenomPixels() {}

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0 || a > len || dpx < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        float w0 = (float) wAt.applyAsDouble(a);
        if (w0 <= 0.4f) return Float.NaN;
        int sd = st.seed() * 211;
        float s = len > 0 ? a / len : 0;
        // The kris wave: the inner rim swells and narrows along the body
        float w = w0 * (0.8f + 0.2f * (float) Math.sin(a / 5.5f + st.seed()));
        if (dpx >= w) return Float.NaN;
        float life = st.life() > 0 ? st.life() : 1;
        float k = tau / ((320 + 200 * (1 - s)) * life * clear);
        // The fang at the head while the cut runs
        if (a < 2.5f && dpx < 2 && t < cut + 30) return a + dpx < 1.4f ? 0 : 1;
        // Venom drops: a few columns where a bead runs from the edge inward as the cut ages
        int col = (int) Math.floor(a / 6);
        float hc = h32(col, 7, sd);
        if (hc > 0.55f && Math.abs(a - (col * 6 + 3)) < 0.8f) {
            float bead = (k - 0.15f - 0.2f * hc) * w * 2.2f;
            if (bead > 0 && Math.abs(dpx - bead) < 1.1f && bead < w) return bead < w * 0.5f ? 1 : 2;
            if (bead > 0 && dpx < bead && dpx > bead - 3 && bead < w + 3) return 3;
        }
        // The scales: rows across the body, each row offset half a scale
        int row = (int) Math.floor((dpx - 1) / 2.2f);
        float sa = (a + (row & 1) * 1.7f) / 3.4f;
        int sc = (int) Math.floor(sa);
        float fa = sa - sc, fr = (dpx - 1) / 2.2f - row;
        float cell = h32(sc, row, sd + 3);
        // The tail sheds first; each scale goes on its own
        float gone = 0.5f + 0.32f * cell + 0.3f * s - 0.1f * (dpx / Math.max(1, w));
        if (k > gone) return Float.NaN;
        if (dpx < 1) return k < 0.2f ? 0 : k < 0.5f ? 1 : 2;
        // A thin green belly line behind the edge only where the body is wide
        if (dpx < 2 && w >= 6 && ((int) a & 1) == 0) return k < 0.3f ? 2 : 3;
        if (dpx >= w - 1 && w >= 3) return k < 0.35f ? 7 : 8;
        // A scale: its top catches the light, its lower edge is in shadow, a dark seam between scales
        int c;
        if (fa < 0.16f) c = 7;
        else if (fr < 0.3f) c = 4;
        else if (fr > 0.78f) c = 6;
        else c = 5;
        // Just before a scale sheds, its rim lights green
        if (k > gone - 0.12f && k > 0.25f && c != 7) c = 2;
        else c += (int) (k / 0.45f);
        return Math.max(0, Math.min(8, c));
    }
}
