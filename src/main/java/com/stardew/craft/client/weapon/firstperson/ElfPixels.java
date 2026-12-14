package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The elf blade's hand-drawn trails: a small amber dagger with a leaf guard, dabbing dew among night
 * grass. A second-tier dagger, so each cut is one line of moonlight, a few dew drops and a firefly or
 * two. Thrusts shoot a thin moon-white needle that leaves a dew drop hanging and sliding off its point;
 * the flick draws a thin crescent with a short gold sheen behind its head and drops dew off its inner
 * edge, some of which turn into fireflies.
 *
 * <p>Mirrors {@code dewNeedlePixel}, {@code dewPunctPixel} and {@code moonPixel} in
 * {@code build/work/weapon-vfx-craft/preview/elf_paint.js}.
 */
public final class ElfPixels {
    /** Moon white, pale moon green, mint, jade, deep jade, teal shadow; firefly yellow, firefly green; blade gold. */
    public static final int[] PAL = {0xFFFDF0, 0xE2F4D6, 0xAEE2B0, 0x72C69A, 0x469A86, 0x2C6466, 0xF6EE8A, 0xBFE268,
            0xE0AE48};
    static final int NEEDLE_ROWS = 11, NEEDLE_MID = 5;
    static final float NEEDLE_TAIL = 140;
    static final int PUNCT = 33, PUNCT_MID = 16;
    static final float PUNCT_END = 120;

    private ElfPixels() {}

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static float put(float best, int i) {
        return Float.isNaN(best) || i < best ? i : best;
    }

    /** Whether firefly {@code i} is lit {@code ms} into its life: each blinks to its own beat. */
    public static boolean lit(double ms, int i, int seed) {
        return (ms + Math.floor(h32(i, seed, 77) * 120)) % (110 + Math.floor(h32(i, seed, 78) * 40)) < 75;
    }

    /** One texel of a thrust: {@code a} texels from the point, {@code row}, {@code t} ms in, {@code len} long, landing at {@code land}. */
    static float needle(double a, int row, float t, float len, float land) {
        int off = row - NEEDLE_MID, ia = (int) Math.floor(a);
        double s = a / Math.max(1, len), tau = t - land, q = tau <= 0 ? 0 : tau / 70;
        float best = Float.NaN;
        if (a < 0 || a > len) return Float.NaN;
        if (tau > 0) {
            // A dew drop hangs on the point and slides off it
            double dq = clamp(tau / NEEDLE_TAIL);
            int dy = 1 + (int) Math.floor(dq * dq * 4), dx = 1 + (int) Math.floor(dq * 1.5);
            if (dq < 0.55) {
                if (ia == dx && off == dy) best = put(best, 0);
                if (ia == dx + 1 && off == dy) best = put(best, 2);
                if (ia == dx && off == dy + 1) best = put(best, 2);
                if (ia == dx + 1 && off == dy + 1) best = put(best, 3);
            } else if (ia == dx && off == dy) best = put(best, dq < 0.8 ? 3 : 4);
            // Two fireflies rise off the middle of the line
            for (int i = 0; i < 2; i++) {
                double born = 10 + 25 * i, ms = tau - born;
                if (ms < 0) continue;
                double k = ms / (NEEDLE_TAIL - born);
                if (k >= 1) continue;
                long x = Math.round(len * (0.35 + 0.25 * i) - k * 3), y = Math.round(-1 - k * (3 + i) + Math.sin(ms / 45 + i) * 0.6);
                if (ia == x && off == y && lit(ms, i, 3)) best = put(best, 6);
            }
        }
        // The line draws back from the hand toward the point
        double keep = len * (1 - clamp(q));
        if (a > keep && a >= 4) return best;
        if (tau > 70) return best;
        int cool = (int) Math.round(q * 2);
        // The head: a small diamond, lit above and dark below
        if (a < 3.2 && Math.abs(off) == 1 && a >= 1) best = put(best, off < 0 ? Math.min(5, 1 + cool) : Math.min(5, 3 + cool));
        if (off == 0) {
            if (s > 0.6 && ia % 3 == 0) return best;
            best = put(best, Math.min(5, (a < 2 ? 0 : s < 0.3 ? 1 : s < 0.6 ? 2 : 3) + cool));
        }
        return best;
    }

    /** The dew point, facing the camera ({@link #PUNCT}², centre {@link #PUNCT_MID}): a cross, one broken ring, four splashes. */
    static float punct(int x, int y, float t, float land, int seed) {
        double tau = t - land;
        int dx = x - PUNCT_MID, dy = y - PUNCT_MID;
        double r = Math.hypot(dx, dy * 1.4), ang = Math.atan2(dy * 1.4, dx);
        float best = Float.NaN;
        if (tau < 0 || tau > 120) return Float.NaN;
        if (tau < 60) {
            int arm = tau < 20 ? 2 : tau < 40 ? 1 : 0;
            if ((dx == 0 && Math.abs(dy) <= arm) || (dy == 0 && Math.abs(dx) <= arm))
                best = put(best, dx == 0 && dy == 0 ? 0 : tau < 20 ? 1 : 2);
        }
        double k = (tau - 10) / 90;
        if (k >= 0 && k < 1) {
            double R = 3 + 6 * (1 - Math.pow(1 - k, 2));
            if (Math.abs(r - R) < 0.5) {
                int u = (int) Math.round((ang + Math.PI) * R / 2);
                if (h32(u, seed, 9) > 0.15 + k * 0.6) best = put(best, (int) Math.min(5, 1 + Math.round(k * 3)));
            }
        }
        for (int i = 0; i < 4; i++) {
            double an = i * 1.5708 + 0.6 + (h32(i, seed, 21) - 0.5) * 0.8, kk = (tau - 4) / (70 + 30 * h32(i, seed, 22));
            if (kk < 0 || kk >= 1) continue;
            double d = (4 + 5 * h32(i, seed, 23)) * (1 - Math.pow(1 - kk, 2));
            if (dx == Math.round(Math.cos(an) * d) && dy == Math.round(Math.sin(an) * d / 1.4))
                best = put(best, kk < 0.35 ? 0 : kk < 0.7 ? 2 : 3);
        }
        return best;
    }

    /**
     * One texel of the crescent flick. {@code a}: texels from the head; {@code dpx}: texels in from the
     * outer edge; {@code pass}: when the tip crossed this column.
     */
    static float moon(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (dpx < 0 || a < 0 || a > len) return Float.NaN;
        double w = wAt.applyAsDouble(a);
        if (w <= 0.4) return Float.NaN;
        double tau = t - pass;
        if (tau < 0) return Float.NaN;
        double s = a / len, L = (170 + 150 * (1 - s)) * st.life() * clear, k = tau / L;
        int sd = st.seed() * 131, ia = (int) Math.floor(a), id = (int) Math.floor(dpx), inner = Math.max(1, (int) Math.floor(w) - 1);
        float best = Float.NaN;
        // Dew hangs off the inner edge and slides inward; some of it becomes a firefly drifting toward the tail
        int cx = (int) Math.floor(a / 8);
        if (h32(cx, 1, sd + 31) < 0.6 && s > 0.1 && s < 0.85) {
            int x0 = cx * 8 + 2 + (int) Math.floor(h32(cx, 2, sd + 31) * 4);
            double born = 0.12 + 0.25 * h32(cx, 3, sd + 31), dq = (k - born) / 0.55;
            if (dq >= 0 && dq < 1) {
                int y0 = inner + 1 + (int) Math.floor(dq * dq * (3 + 4 * h32(cx, 4, sd + 31)));
                if (dq < 0.45) {
                    if (ia == x0 && id == y0) best = put(best, 0);
                    if (ia == x0 && id == y0 + 1) best = put(best, 3);
                } else if (ia == x0 && id == y0) best = put(best, dq < 0.8 ? 2 : 4);
            }
            if (h32(cx, 5, sd + 31) < 0.45) {
                double ms = (k - born - 0.55) * L, life = 320 + 160 * h32(cx, 6, sd + 31);
                if (ms >= 0 && ms < life) {
                    double f = ms / life;
                    long y = inner + 4 + Math.round(f * 5 + Math.sin(ms / 60 + cx) * 0.8), x = x0 + Math.round(f * 6);
                    if (ia == x && id == y && lit(ms, cx, sd)) best = put(best, f < 0.6 ? 6 : 7);
                }
            }
        }
        double die = 0.6 + 0.4 * (1 - s);
        if (k >= die) return best;
        // The outer edge: moonlight, dashed toward the tail
        if (id == 0) {
            if (s > 0.6 && ia % 3 == 0) return best;
            best = put(best, (int) Math.min(5, (a < 3 ? 0 : s < 0.35 ? 1 : 2) + Math.round(k / die * 2)));
        }
        // The blade's gold, a short sheen right behind the head
        if (id == 1 && w >= 4 && a >= 2 && s < 0.4 && k < 0.3) best = put(best, 8);
        // The inner edge: a dashed jade line; the band itself narrows to nothing at both horns
        if (id == inner && w >= 3 && s > 0.08 && s < 0.85) {
            if (ia % 4 != 0 && !(s > 0.55 && ia % 2 == 0)) best = put(best, (int) Math.min(5, 3 + Math.round(k / die * 1.5)));
        }
        // A few motes of moon mist just behind the head
        if (Float.isNaN(best) && k < 0.18 && id > 0 && id < inner && dpx < w * 0.45 && h32(ia, id, sd + 11) < 0.07)
            return vnoise(a / 3, dpx / 2, sd) > 0.5 ? 1 : 2;
        return best;
    }
}
