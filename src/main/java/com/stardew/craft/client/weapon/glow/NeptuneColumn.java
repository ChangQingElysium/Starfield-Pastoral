package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.NeptunePixels;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The column the anchor throws up as it bites: about four blocks of water that blooms at the top
 * into a drooping bell, then falls back. A lathed surface reshaped every 20 ms and painted texel by
 * texel: a foam skirt, the body with streaks flowing up and bulges climbing it, a foam head, the
 * bell thinning outward and splitting into fingers; a crown of water flung out at the foot; drops
 * and clods of dirt. 0–130 ms it rises, 100–380 the bell opens, 380–760 it collapses.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/neptune_column.js}.
 */
final class NeptuneColumn {
    static final float RISE = 130, OPEN = 380, END = 760, H = 64;
    private static final int NA = 48, TWC = 48, KS = 4, KBODY = 12, KH = 4, KBELL = 9, KC = KS + KBODY + KH + 1 + KBELL, THC = 128,
            KR = 7, THR = 24;
    private static final int[] DIRT = {0x4E3420, 0x6B4A2E, 0x8A6440};
    private static final double TAU = Math.PI * 2;

    private enum Kind { UP, SIDE, BELL, RAIN, DIRT }

    private record Bit(Kind kind, float th, float born, float life, float vr, float vy, float y, int sz) {}

    private static final Bit[] PAR = new Bit[500];

    static {
        for (int i = 0; i < PAR.length; i++) {
            final int ii = i;
            java.util.function.IntFunction<Float> r = k -> h32(ii, k, 613);
            float th = (float) (r.apply(9) * TAU);
            if (i < 110) PAR[i] = new Bit(Kind.UP, th, 10 + 200 * r.apply(1), 360 + 220 * r.apply(2), 0.5f + 2.2f * r.apply(3), 2.5f + 4 * r.apply(4), 0, r.apply(5) < 0.2f ? 2 : 1);
            else if (i < 170) PAR[i] = new Bit(Kind.SIDE, th, 30 + 330 * r.apply(1), 220 + 200 * r.apply(2), 1 + 1.8f * r.apply(3), 0.5f + 2.5f * r.apply(4), 0.25f + 0.7f * r.apply(6), 1);
            else if (i < 290) PAR[i] = new Bit(Kind.BELL, th, 260 + 220 * r.apply(1), 320 + 240 * r.apply(2), 1 + 1.8f * r.apply(3), -0.4f + 1.8f * r.apply(4), 0, r.apply(5) < 0.2f ? 2 : 1);
            else if (i < 450) PAR[i] = new Bit(Kind.RAIN, th, 380 + 330 * r.apply(1), 280 + 220 * r.apply(2), 0.2f + 1.1f * r.apply(3), -0.6f + 1.4f * r.apply(4), r.apply(6), r.apply(5) < 0.25f ? 2 : 1);
            else PAR[i] = new Bit(Kind.DIRT, th, 5 * r.apply(1), 260 + 160 * r.apply(2), 1.2f + 2.4f * r.apply(3), 2 + 2.6f * r.apply(4), 0, r.apply(5) < 0.4f ? 2 : 1);
        }
    }

    private final NeptuneSheet C = new NeptuneSheet(NA, KC, TWC, THC, new float[] {0.8f, 0.87f, 0.94f});
    private final NeptuneSheet R = new NeptuneSheet(NA, KR, TWC, THR, new float[] {0.8f, 0.87f, 0.94f});
    /** Arc length down each column's section, pixels. */
    private final float[] cv = new float[(NA + 1) * KC], rv = new float[(NA + 1) * KR];
    private int lastT = Integer.MIN_VALUE;

    NeptuneColumn() {
        // The body faces out, the bell faces up.
        for (int k = 0; k < KC; k++) C.ccwFront[k] = k >= KC - KBELL;
    }

    void close() {
        C.close();
        R.close();
    }

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    private static float ss(double q) {
        float x = clamp(q);
        return x * x * (3 - 2 * x);
    }

    private static float eo(double q) {
        return (float) (1 - Math.pow(1 - clamp(q), 3));
    }

    private static float frac(double x) {
        return (float) (x - Math.floor(x));
    }

    /** The top of the column, pixels. */
    static float colH(float a) {
        return a < 0 ? 0 : a < RISE ? H * eo(a / RISE) : a < OPEN ? H + 1.5f * (float) Math.sin((a - RISE) / 45)
                : H * (1 - (float) Math.pow(clamp((a - OPEN) / (END - OPEN)), 1.5));
    }

    private static float bellR(float a) {
        return 3 + 24 * ss((a - 100) / 260);
    }

    private static float bellD(float a) {
        return 2 + 26 * ss((a - 140) / 260);
    }

    /** Places a lathe from its section points {@code P[(c*K+k)*2]} and fills its arc lengths. */
    private static void lathe(NeptuneSheet S, float[] P, float[] V, float base) {
        int K = S.rows;
        for (int c = 0; c <= NA; c++) {
            double th = c / (double) NA * TAU;
            float cs = (float) Math.cos(th), sn = (float) Math.sin(th), v = 0;
            for (int k = 0; k < K; k++) {
                int i = c * K + k;
                float r = P[2 * i], y = P[2 * i + 1];
                if (k > 0) v += (float) Math.hypot(r - P[2 * i - 2], y - P[2 * i - 1]);
                V[i] = v;
                S.set(c, k, cs * r, y, sn * r);
                S.u[i] = (float) c / NA;
                S.v[i] = Math.min(v, S.th - 0.5f) / S.th;
            }
        }
        S.shadeClosed(base);
    }

    private final float[] cp = new float[(NA + 1) * KC * 2], rp = new float[(NA + 1) * KR * 2];

    private float w(double th, float y, float a) {
        return 1 + 0.2f * (vnoise((float) (Math.cos(th) * 4 + 7), (float) (Math.sin(th) * 4 + y / 4.5 - a / 40), 13) * 2 - 1)
                + 0.1f * (vnoise((float) (Math.cos(th) * 9), (float) (Math.sin(th) * 9 + y / 2 - a / 25), 14) * 2 - 1);
    }

    private void shape(float a) {
        float Hh = colH(a), fall = clamp((a - OPEN) / (END - OPEN)), bR = bellR(a), bD = bellD(a), thin = 1 - 0.4f * fall;
        float[][] skirt = {{19, 0}, {16, 1.5f}, {13.5f, 3}, {12, 5}};
        float[][] head = {{10.5f, -7}, {12, -4}, {11, -1.2f}, {7, 1.2f}, {2, 2.6f}};
        for (int c = 0; c <= NA; c++) {
            double th = (c % NA) / (double) NA * TAU;
            int k = 0, b = c * KC;
            // The foam skirt
            for (float[] s : skirt) {
                cp[2 * (b + k)] = s[0] * w(th, s[1], a) * (0.7f + 0.3f * eo(a / 60));
                cp[2 * (b + k) + 1] = Math.min(s[1], Hh);
                k++;
            }
            // The body: bulges climbing it
            for (int j = 1; j <= KBODY; j++) {
                float y = 5 + (Math.max(5, Hh - 9) - 5) * j / KBODY, yq = (y - 5) / Math.max(1, Hh - 14);
                cp[2 * (b + k)] = (12 - 4.5f * (float) Math.sin(Math.min(1, yq) * Math.PI * 0.8) + 1.5f * yq * yq) * w(th, y, a) * thin;
                cp[2 * (b + k) + 1] = y;
                k++;
            }
            // The head and the top
            for (float[] s : head) {
                cp[2 * (b + k)] = s[0] * w(th, Hh + s[1], a) * thin;
                cp[2 * (b + k) + 1] = Math.max(0, Hh + s[1]);
                k++;
            }
            // The bell: out from the top and drooping, its fingers uneven
            float finger = 0.75f + 0.5f * vnoise((float) (Math.cos(th) * 3 + 2), (float) (Math.sin(th) * 3), 17);
            for (int j = 1; j <= KBELL; j++) {
                float q = (float) j / KBELL;
                cp[2 * (b + k)] = 1.2f + bR * q * finger;
                cp[2 * (b + k) + 1] = Math.max(0, Hh + 1.2f - bD * (float) Math.pow(q, 1.6) * finger);
                k++;
            }
        }
        lathe(C, cp, cv, 0.64f);
        // The crown at the foot: flung out as the anchor bites, then falling
        R.visible = a < 300;
        if (R.visible) {
            float s = eo(a / 90), down = ss((a - 120) / 170);
            for (int c = 0; c <= NA; c++) {
                double th = (c % NA) / (double) NA * TAU;
                float f = 0.8f + 0.4f * vnoise((float) (Math.cos(th) * 3), (float) (Math.sin(th) * 3 + 5), 19);
                for (int k = 0; k < KR; k++) {
                    float q = (float) k / (KR - 1);
                    int i = c * KR + k;
                    rp[2 * i] = 12 + (9 + 18 * down) * s * q * f;
                    rp[2 * i + 1] = Math.max(0, 13 * s * f * (float) Math.sin(q * Math.PI * 0.55) * (1 - down));
                }
            }
            lathe(R, rp, rv, 0.64f);
        }
    }

    private int pixC(int i, int v, int c, float a, int t) {
        int base = c * KC;
        float vS = cv[base + KS - 1], vH = cv[base + KS + KBODY], vT = cv[base + KS + KBODY + KH], vE = cv[base + KC - 1];
        if (v > vE + 0.5f) return -1;
        float fall = clamp((a - OPEN) / (END - OPEN));
        int cc;
        boolean al = true;
        if (v < vS) {
            float n = vnoise(i / 2f, v / 1.5f + t / 50f, 71);
            if (n < 0.3f) al = false;
            cc = n > 0.7f ? 0 : n > 0.5f ? 1 : 2;
        } else if (v < vH) {
            // The body: streaks flowing up
            float n = vnoise(i / 1.6f, v / 16f - t / 30f, 81);
            cc = 3 + (n < 0.42f ? 1 : 0) + (n < 0.24f ? 1 : 0) - (n > 0.72f ? 1 : 0);
            if (v > vH - 4 && n > 0.5f) cc = 2;
        } else if (v < vT) {
            float e = (v - vH) / Math.max(1, vT - vH), sc = frac(i / 7f + 0.4f * vnoise(i / 9f, 0, 3)), n = vnoise(i / 1.5f, v / 1.5f + t / 30f, 5);
            cc = e > 0.45f || sc < 0.3f ? 0 : 1;
            if (e > 0.55f && n < 0.45f) al = false;
        } else {
            float e = (v - vT) / Math.max(1, vE - vT), n = vnoise(i / 2.2f, v / 2.5f + t / 70f, 77), fg = frac(i / 3.5f + 0.35f * vnoise(i / 6f, 1, 5));
            cc = e > 0.9f ? 0 : e < 0.3f ? 1 : e < 0.65f ? 2 : 3;
            if (e > 0.3f && fg > 0.45f + 0.3f * (1 - e)) al = false;       // split into fingers
            if (n < clamp((a - 220) / 200) * 1.15f - 0.1f) al = false;       // the bell turns to rain
        }
        if (fall > 0) {
            float n = vnoise(i / 2.5f, v / 3f + t / 60f, 91);
            if (n < fall * 1.15f - 0.12f) al = false;
            else if (fall > 0.3f && n < fall * 1.15f + 0.1f) cc = Math.min(cc, 2);
        }
        return al ? cc : -1;
    }

    private static int pixR(int i, int v, float a, int t) {
        float n = vnoise(i / 2f, v / 1.6f + t / 40f, 23), gone = ss((a - 140) / 150);
        if (v > 14 || n < 0.28f + 0.7f * gone) return -1;
        if (v > 5 && frac(i / 3f + 0.3f * vnoise(i / 5f, 2, 9)) > 0.55f) return -1;   // fingers on the crown
        return v > 8 ? 0 : n > 0.65f ? 1 : v < 3 ? 3 : 2;
    }

    /** Renders frame {@code age} ms after the landing at {@code o} (relative to the eye); false once over. */
    boolean render(MultiBufferSource buffers, Matrix4f m, Vector3f o, float age) {
        if (age < 0) return true;
        if (age > END + 520) return false;
        int t = (int) Math.floor(age / 20) * 20;
        C.visible = colH(t) > 6 && t < END;
        if (t != lastT) {
            lastT = t;
            shape(t);
            if (C.visible) {
                PixelGrid g = C.begin();
                for (int i = 0; i < TWC; i++) {
                    int c = Math.round((float) i / TWC * NA);
                    for (int v = 0; v < THC; v++) {
                        int cc = pixC(i, v, c, t, t);
                        if (cc >= 0) g.put(i, v, cc);
                    }
                }
                C.upload();
            }
            if (R.visible) {
                PixelGrid g = R.begin();
                for (int i = 0; i < TWC; i++) {
                    for (int v = 0; v < THR; v++) {
                        int cc = pixR(i, v, t, t);
                        if (cc >= 0) g.put(i, v, cc);
                    }
                }
                R.upload();
            }
        }
        C.draw(buffers, m, o);
        R.draw(buffers, m, o);
        VertexConsumer cubes = NeptuneSheet.cubes(buffers);
        float px = 1 / 16f;
        for (Bit d : PAR) {
            float ms = age - d.born;
            if (ms < 0 || ms > d.life) continue;
            float s = ms / 1000, q = ms / d.life, r0, y0;
            switch (d.kind) {
                case UP -> {
                    r0 = 6 + 4 * (d.th % 1);
                    y0 = colH(d.born) + 1;
                }
                case BELL -> {
                    r0 = bellR(d.born);
                    y0 = Math.max(2, colH(d.born) - bellD(d.born) * 0.8f);
                }
                case SIDE -> {
                    r0 = 11;
                    y0 = colH(d.born) * d.y;
                }
                case RAIN -> {
                    r0 = 10;
                    y0 = colH(d.born) * d.y;
                }
                default -> {
                    r0 = 8;
                    y0 = 1;
                }
            }
            float rr = r0 * px + d.vr * s, y = y0 * px + d.vy * s - 10 * s * s;
            if (y < 0) continue;
            float z = d.sz * px * (1 - 0.4f * q);
            int rgb = d.kind == Kind.DIRT ? DIRT[(int) (d.th * 7) % 3] : NeptunePixels.PAL[q < 0.3f ? 0 : q < 0.55f ? 1 : q < 0.8f ? 2 : 3];
            NeptuneSheet.cube(cubes, m, o.x + (float) Math.cos(d.th) * rr, o.y + y, o.z + (float) Math.sin(d.th) * rr, z, z, z, rgb);
        }
        return true;
    }
}
