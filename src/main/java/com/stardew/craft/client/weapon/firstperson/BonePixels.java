package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * Pixels of the femur's swing light. Mirrors {@code bonePixel} in
 * {@code build/work/weapon-vfx-craft/preview/femur_paint.js}.
 */
public final class BonePixels {
    /** Taken from the femur sprite: white, its white, light greys, its mid grey, blue-greys (7 is its outline). */
    public static final int[] PAL = {0xFFFFFF, 0xEFEFE7, 0xDADAD4, 0xBFBFBF, 0xA7A7AD, 0x8D8D96, 0x777789, 0x616172,
            0x4A4A5E};
    static final int LANE = 4;

    private BonePixels() {}

    /**
     * {@code a}: texels behind the fan's leading end; {@code dpx}: texels in from the path of the
     * bone's end; {@code pass}: when the end swept this column. An outer texel of white, a solid
     * bright band streaked along the swing, a texel of outline, then speed lines four texels apart
     * that shorten toward the grip; each column clears from the inside out in about 0.2 s.
     */
    public static float fan(double a, double dpx, double t, double len, DoubleUnaryOperator width, double pass,
            double clear, int seed, double life0) {
        if (dpx < 0) return Float.NaN;
        double w = width.applyAsDouble(a);
        if (w <= 0.4 || dpx >= w) return Float.NaN;
        double s = a / len, d = dpx / w, tau = t - pass, band = Math.max(2.5, w * 0.38);
        int sd = seed * 131;
        double life = (70 + 50 * vnoise((float) (a / 18), (float) Math.floor(dpx / LANE), 7 + sd)
                + (s < 0.25 ? 40 * (1 - s / 0.25) : 0)) * life0 * clear;
        double base;
        boolean dark = false;
        if (dpx < 1) {
            base = 0;
            if (s > 0.55 && (int) a % 3 == 0) return Float.NaN;
        } else if (dpx < band) {
            double streak = vnoise((float) (a / 7), (float) (dpx / 0.6), 3 + sd);
            base = Math.max(0, (s < 0.15 ? 0 : 1) + (streak > 0.66 ? -1 : streak < 0.3 ? 1 : 0))
                    + (dpx > band - 1.5 ? 1 : 0) + 1.6 * Math.max(0, s - 0.4);
            if (a < 3) base = 0;
        } else if (dpx < band + 1) {
            base = 7;
            dark = true;
        } else {
            double r = (dpx - band - 1) % LANE;
            int lane = (int) Math.floor((dpx - band - 1) / LANE);
            double reach = len * (1 - 0.55 * d) * (0.72 + 0.28 * vnoise(lane * 3.1f, 1, sd));
            if (a > reach || a < 2) return Float.NaN;
            if (r < 1.5) base = 2 + d * 2 + 1.2 * s;
            else if (r < 2.5) {
                base = 7;
                dark = true;
            } else return Float.NaN;
        }
        if (tau > life) return tau < life + 30 && dpx < 2 && h32((int) a, sd, 5) > 0.9f ? 1 : Float.NaN;
        double k = Math.max(0, Math.min(1, (tau - 15) / (life - 15)));
        if (dpx >= 1 && d > 1.05 - 1.2 * k) return Float.NaN;
        if (dpx < 1 && k > 0.5 && ((int) (a / 2) + (int) Math.floor(t / 20)) % 3 == 0) return Float.NaN;
        if (dark) return k > 0.7 ? Float.NaN : (float) base;
        double idx = base + 2.2 * k;
        return idx < 6.6 ? (float) idx : Float.NaN;
    }
}
