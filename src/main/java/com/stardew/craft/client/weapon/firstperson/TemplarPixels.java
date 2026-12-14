package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import java.util.function.DoubleUnaryOperator;

/**
 * The templar's blade's hand-drawn swing: a band of forged steel. A gold hairline on the outer edge
 * (the order's trim), white steel behind it, steel deepening inward with a dark fuller groove run
 * along the middle, and a sapphire rim on the inside. It cools: the gold goes first, the steel
 * darkens to slate, the sapphire rim lingers longest; then it breaks into angular steel chips that
 * tumble and fall, with a few sapphire glints left hanging.
 *
 * <p>The counter (style {@code templar_strike}) cuts twice at once: a gold arc outside and a
 * sapphire arc inside, a clean dark gap between them.
 */
public final class TemplarPixels {
    /** White steel, light steel, steel, slate, dark slate, deep slate; ice sapphire, sapphire, deep sapphire, navy; pale gold, gold, dark gold. */
    public static final int[] PAL = {0xF4F8FF, 0xC9D3E3, 0x9AA8BE, 0x707C93, 0x4C566B, 0x2E3446, 0x9CC4FF, 0x5A8CF0,
            0x3054B8, 0x1E2C6E, 0xFFE7A0, 0xE8B84A, 0xA87428};
    /** Chips: rows in from the edge, columns back toward the tail; digits are palette indices. */
    private static final String[][] CHIPS = {{"12.", "234"}, {".1", "23", "4."}, {"013", ".24"}};

    private TemplarPixels() {}

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    private static int digit(String row, int c) {
        char ch = row.charAt(c);
        return ch == '.' ? -1 : ch - '0';
    }

    /** Steel darkened {@code n} steps (stays within the steel run). */
    private static int steel(int i, int n) {
        return Math.min(5, i + n);
    }

    static float slash(float a, float dpx, float t, float h, float len, DoubleUnaryOperator wAt, float cut, float pass,
            float clear, BladeMotion.SlashStyle st) {
        if (a < 0) return Float.NaN;
        float tau = t - pass;
        if (tau < 0) return Float.NaN;
        boolean twin = "templar_strike".equals(st.style());
        int sd = st.seed() * 197, ia = (int) Math.floor(a), id = (int) Math.floor(dpx);
        float s = len > 0 ? a / len : 0;
        float life = st.life() > 0 ? st.life() : 1;
        float L = (260 + 180 * (1 - s)) * life * clear, k = tau / L;
        // Chips: angular bits of steel breaking off, tumbling inward and falling
        if (k > 0.5f) {
            for (int cx = (int) Math.floor((a - 8) / 5); cx <= (int) Math.floor(a / 5); cx++) {
                for (int cy = Math.max(0, (int) Math.floor((dpx - 14) / 4)); cy <= (int) Math.floor(dpx / 4); cy++) {
                    if (cx * 5 < 0 || cx * 5 > len || cy * 4 >= wAt.applyAsDouble(cx * 5)) continue;
                    if (h32(cx, cy, sd + 41) > 0.24f) continue;
                    float born = 0.55f + 0.3f * h32(cx, cy, sd + 42), q = (k - born) / 0.5f;
                    if (q < 0 || q >= 1) continue;
                    int x0 = cx * 5 + (int) Math.floor(h32(cx, cy, sd + 43) * 3) + (int) Math.floor(q * (1 + 3 * h32(cx, cy, sd + 44)));
                    int y0 = cy * 4 + (int) Math.floor(q * q * (7 + 8 * h32(cx, cy, sd + 45)) + q);
                    String[] F = CHIPS[(int) Math.floor(h32(cx, cy, sd + 46) * 3)];
                    int r = id - y0, c = ia - x0;
                    if (r < 0 || r >= F.length || c < 0 || c >= F[0].length()) continue;
                    int ch = digit(F[r], c);
                    if (ch < 0) continue;
                    return steel(ch, q < 0.4f ? 0 : q < 0.75f ? 1 : 2);
                }
            }
            // A sapphire glint left hanging here and there
            if (dpx >= 0 && dpx < 16 && a <= len && h32(ia / 7, id / 6, sd + 51) < 0.12f && ia % 7 == 3 && id % 6 == 2 && k < 1.25f)
                return k < 1 ? 6 : 7;
        }
        if (dpx < 0 || a > len) return Float.NaN;
        float w = (float) wAt.applyAsDouble(a);
        if (w <= 0.4f || dpx >= w) return Float.NaN;
        // A white point at the head while the cut runs
        if (a < 3 && dpx < 2.5f && t < cut + 40) return a + dpx < 1.6f ? 0 : 1;
        float n = vnoise(a / 4, dpx / 2.5f, sd + 3);
        // Goes from the outer edge last: the sapphire rim outlives the steel
        float steelGone = 1.0f - clamp((k - 0.3f) / 0.4f) - 0.2f * (n - 0.5f) - 0.12f * s;
        float dd = dpx / Math.max(1, w);
        int cool = k < 0.3f ? 0 : k < 0.55f ? 1 : 2;
        if (twin) {
            // Gold arc outside, a dark gap, sapphire arc inside
            float gold = w * 0.42f, gap = gold + 1.5f;
            if (dpx < gold) {
                if (k > 0.75f + 0.15f * n) return Float.NaN;
                if (dpx < 1) return k < 0.3f ? 0 : 10;
                return dpx < gold * 0.5f ? (k < 0.35f ? 10 : 11) : (k < 0.45f ? 11 : 12);
            }
            // The sapphire arc: as thin as the gold one, nothing past it
            float sw = Math.min(w - gap, gold + 1);
            if (dpx < gap || dpx >= gap + sw) return Float.NaN;
            if (k > 1.05f + 0.15f * n) return Float.NaN;
            float di = (dpx - gap) / Math.max(1, sw);
            if (di >= 0.75f) return k < 0.6f ? 8 : 9;
            return di < 0.3f ? (k < 0.3f ? 6 : 7) : 7;
        }
        // The sapphire rim, two texels, the last to go
        if (dpx >= w - 2 && w >= 5) {
            if (k > 1.0f + 0.2f * n) return Float.NaN;
            return dpx >= w - 1 ? (k < 0.6f ? 8 : 9) : (k < 0.4f ? 7 : 8);
        }
        if (dd > steelGone) return Float.NaN;
        // The gold hairline goes first
        if (dpx < 1) return k < 0.25f ? (s < 0.4f ? 10 : 11) : k < 0.45f ? 12 : steel(3, cool);
        if (dpx < 2) return steel(s < 0.4f ? 0 : 1, cool);
        // The fuller: one dark line along the middle of the band, one tone end to end
        float mid = w * 0.5f;
        if (w >= 6 && dpx >= mid - 0.5f && dpx < mid + 0.5f) return steel(4, cool / 2);
        int v = dd < 0.3f ? 1 : dd < 0.55f ? 2 : 3;
        if (dpx >= 2.5f) v += n > 0.74f ? -1 : n < 0.3f ? 1 : 0;
        if (s > 0.72f) v++;
        return steel(Math.max(1, Math.min(4, v)), cool);
    }
}
