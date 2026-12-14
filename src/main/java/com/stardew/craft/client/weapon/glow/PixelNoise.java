package com.stardew.craft.client.weapon.glow;

/** Hash and value noise shared by the pixel effects, so the offline previews can mirror them exactly. */
public final class PixelNoise {
    private PixelNoise() {}

    /** A repeatable value in [0, 1] for any list of integers. */
    public static float h32(int... values) {
        int x = 0x9E3779B9;
        for (int k : values) {
            x = (x ^ k) * 0x85EBCA6B;
            x ^= x >>> 13;
        }
        return (float) (((x * 0xC2B2AE35) & 0xFFFFFFFFL) / 4294967295.0);
    }

    /** Smooth value noise in [0, 1] on the integer lattice. */
    public static float vnoise(float x, float y, int seed) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = h32(ix, iy, seed), b = h32(ix + 1, iy, seed);
        float c = h32(ix, iy + 1, seed), d = h32(ix + 1, iy + 1, seed);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }
}
