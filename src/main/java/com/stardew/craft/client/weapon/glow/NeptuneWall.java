package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.NeptunePixels;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The tide wall: once the anchor lands a ring of curling wave runs out from it to the edge of the
 * 9×9 square it strikes, curls over, crashes and draws back. A wave section swept round a rounded
 * square, reshaped every 20 ms (rising, the tongue curling, the crash, the backwash) and painted
 * texel by texel in the swing's wave language: sheet A is the back, crest and tongue, sheet B the
 * hollow face under the tongue, F the foam line left on the edge, plus drops off the lip and the
 * spray of the crash. Times are from the landing; sections in pixels, r outward.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/neptune_wall.js}.
 */
final class NeptuneWall {
    static final float START = 80, EDGE = 520, CRASH = 600, END = 1400, LINE_END = 1900, R = 4.5f;
    private static final int NC = 200, KB = 18, KT = 14, KA = KB + KT, KF = 13, TW = 576, THA = 96, THB = 48, THF = 10;
    private static final int SP = 6, NT = 2048;
    private static final float[] SQX = new float[NT + 1], SQZ = new float[NT + 1], CUM = new float[NT + 1];
    private static final float PER;

    static {
        for (int i = 0; i <= NT; i++) {
            double a = (double) i / NT * 2 * Math.PI, c = Math.cos(a), s = Math.sin(a);
            SQX[i] = (float) (Math.signum(c) * Math.pow(Math.abs(c), 2.0 / SP));
            SQZ[i] = (float) (Math.signum(s) * Math.pow(Math.abs(s), 2.0 / SP));
            if (i > 0) CUM[i] = CUM[i - 1] + (float) Math.hypot(SQX[i] - SQX[i - 1], SQZ[i] - SQZ[i - 1]);
        }
        PER = CUM[NT];
    }

    /** The rounded square at fraction {@code f} of its perimeter. */
    private static float[] sqAt(double f) {
        double L = (f - Math.floor(f)) * PER;
        int lo = 0, hi = NT;
        while (hi - lo > 1) {
            int m = (lo + hi) >> 1;
            if (CUM[m] <= L) lo = m;
            else hi = m;
        }
        double k = (L - CUM[lo]) / Math.max(1e-9, CUM[hi] - CUM[lo]);
        return new float[] {(float) (SQX[lo] + (SQX[hi] - SQX[lo]) * k), (float) (SQZ[lo] + (SQZ[hi] - SQZ[lo]) * k)};
    }

    private static final class Prof {
        final float[] A = new float[KA * 2], vA = new float[KA], B = new float[KF * 2], vB = new float[KF];
        float hf, rad, nx, nz, curl, fall, H, Rr, vC, vB0, back;
        boolean drain, shaped;
    }

    private record Drop(float f, float born, float life, float vr, float vy, float y0, int sz, boolean lip) {}

    private static final Drop[] PAR = new Drop[440];

    static {
        for (int i = 0; i < PAR.length; i++) {
            final int ii = i;
            java.util.function.IntFunction<Float> r = k -> h32(ii, k, 907);
            boolean lip = i < 90;
            PAR[i] = lip
                    ? new Drop(r.apply(1), 470 + 90 * r.apply(2), 260 + 200 * r.apply(3), 1 + 2.2f * r.apply(4), -0.5f + 2.6f * r.apply(5), 0, 1, true)
                    : new Drop(r.apply(1), 560 + 70 * r.apply(2), 320 + 260 * r.apply(3), -1 + 3.4f * r.apply(4),
                            2.8f + 4.6f * r.apply(5) * r.apply(5), 3 * r.apply(7), r.apply(6) < 0.15f ? 2 : 1, false);
        }
    }

    private final Prof[] prof = new Prof[NC + 1];
    private final NeptuneSheet A = new NeptuneSheet(NC, KA, TW, THA, new float[] {0.52f, 0.62f, 0.78f});
    private final NeptuneSheet B = new NeptuneSheet(NC, KF, TW, THB, new float[] {0.52f, 0.62f, 0.78f});
    private final NeptuneSheet F = new NeptuneSheet(NC, 2, TW, THF, new float[] {0.52f, 0.62f, 0.78f});
    private int lastT = Integer.MIN_VALUE;
    private boolean flipSet;

    NeptuneWall() {
        for (int c = 0; c <= NC; c++) prof[c] = new Prof();
    }

    void close() {
        A.close();
        B.close();
        F.close();
    }

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    private static float ss(double q) {
        float x = clamp(q);
        return x * x * (3 - 2 * x);
    }

    private static float frac(double x) {
        return (float) (x - Math.floor(x));
    }

    private static float top(float q) {
        return q < 0.55f ? 0.35f * q / 0.55f : 0.35f + 0.65f * (float) Math.sin((q - 0.55f) / 0.45f * Math.PI / 2);
    }

    private static void arc(float[] P, float[] V, int K) {
        V[0] = 0;
        for (int k = 1; k < K; k++) V[k] = V[k - 1] + (float) Math.hypot(P[2 * k] - P[2 * k - 2], P[2 * k + 1] - P[2 * k - 1]);
    }

    private void profiles(float a, float Rg) {
        boolean drain = a > CRASH;
        float back = clamp((a - CRASH) / (END - CRASH));
        for (int c = 0; c <= NC; c++) {
            float f = (float) (c % NC) / NC;
            Prof p = prof[c];
            float[] u = sqAt(f);
            float rad = (float) Math.hypot(u[0], u[1]);
            // The ring is not even: crests 25–40 pixels wide along the edge, curling at staggered times
            float us = f * 560, hf = 0.3f + 0.7f * (float) Math.pow(clamp(vnoise(us / 15, 2.5f, 23) * 1.25f - 0.1f), 1.5);
            float ph = 80 * (vnoise(us / 34, 0.5f, 7) * 2 - 1), ac = a + ph;
            p.hf = hf;
            p.rad = rad;
            p.nx = u[0] / rad;
            p.nz = u[1] / rad;
            p.drain = drain;
            p.back = back;
            if (!drain) {
                float Hb = 4 + 20 * ss((ac - START) / 380), H0 = Hb * hf;
                float curl = clamp((ac - 400) / 140) * ss((hf - 0.42f) / 0.3f), fall = clamp((ac - 540) / 120), H = H0 * (1 - 0.8f * fall), Rr = 0.42f * H;
                float Lb = Math.min((1.25f * Hb * (0.6f + 0.4f * hf) + 3) * (1 - 0.5f * fall), Rg * rad * 16 * 0.7f);
                float sweep = (float) Math.max(0.04, curl * 1.25 * Math.PI * (1 - 0.4 * fall));
                p.curl = curl;
                p.fall = fall;
                p.H = H;
                p.Rr = Rr;
                for (int k = 0; k < KB; k++) {
                    float q = (float) k / (KB - 1);
                    p.A[2 * k] = -Lb + Lb * q;
                    p.A[2 * k + 1] = H * top(q);
                }
                for (int j = 1; j <= KT; j++) {
                    float s2 = sweep * j / KT;
                    double th = Math.PI / 2 - s2;
                    float pr = (float) (s2 / (1.25 * Math.PI)), rr = Rr * (1 - 0.42f * pr);
                    int k = KB - 1 + j;
                    p.A[2 * k] = (float) Math.cos(th) * rr;
                    p.A[2 * k + 1] = H - Rr + (float) Math.sin(th) * rr;
                }
                float cy = H - Rr * curl;
                for (int k = 0; k < 10; k++) {
                    float g = k / 9f;
                    p.B[2 * k] = -3 * (float) Math.sin(g * Math.PI) * curl * H / 16;
                    p.B[2 * k + 1] = g * cy;
                }
                float[][] ex = {{-0.35f, 0.45f}, {-0.45f, 0.8f}, {-0.2f, 1}};
                for (int j = 0; j < 3; j++) {
                    p.B[2 * (10 + j)] = ex[j][0] * Rr * curl;
                    p.B[2 * (10 + j) + 1] = j == 2 ? H - 0.6f : cy + ex[j][1] * Rr * curl;
                }
                arc(p.A, p.vA, KA);
                arc(p.B, p.vB, KF);
                p.vC = p.vA[KB - 1];
                p.vB0 = p.vB[9];
            } else {
                // The backwash: a thin sheet, foam edge inward, drawing back to the anchor
                float Hd = (2 + 2.2f * vnoise(f * 13, a / 500, 5)) * (1 - back);
                for (int k = 0; k < KA; k++) {
                    float q = (float) k / (KA - 1);
                    p.A[2 * k] = 9 - 15 * q;
                    p.A[2 * k + 1] = Hd * (q < 0.6f ? (float) Math.sin(q / 0.6f * Math.PI / 2) : 1 - 0.85f * (q - 0.6f) / 0.4f);
                }
                arc(p.A, p.vA, KA);
                p.vC = p.vA[Math.round(0.6f * (KA - 1))];
                p.curl = 0;
                p.fall = 0;
                p.H = Hd;
            }
            p.shaped = true;
        }
    }

    /** Sheet A: back, foam crest and tongue. Returns a palette index, or -1 for none. */
    private static int pixA(float us, float v, Prof p, int t) {
        float e = v - p.vC, tl = p.vA[KA - 1] - p.vC;
        int c;
        boolean al = true;
        if (p.drain) {
            // The draining water: a lace of foam on the inward front, thinner water behind
            float n = vnoise(us / 3, v / 2, 31);
            if (e > -2.5f) {
                c = e > 2 ? 2 : n > 0.55f ? 0 : 1;
                if (n < 0.3f + 0.4f * p.back) al = false;
            } else {
                float n2 = vnoise(us / 4, v / 3 + t / 90f, 61);
                c = Math.min(5, 3 + (int) Math.floor(-e / 5) + (n > 0.65f ? -1 : 0));
                if (n2 < 0.3f + 0.6f * p.back) al = false;
                else if (n2 < 0.42f + 0.6f * p.back) c = 2;
            }
            if (v < 1.5f && h32((int) us, 1, 9) < 0.5f) al = false;
            return al ? c : -1;
        }
        // The scalloped foam edge: a saw of 12–18 pixels, the foam reaching furthest down the back just past each tooth
        float saw = frac((us + 7 * vnoise(us / 37, 0, 11)) / 14), fw = 1.4f + (1 - saw) * 2.8f * (0.45f + 0.55f * clamp(p.H / 14));
        if (e >= 0) {
            if (tl - e < 1.3f) c = 0;
            else if (e < 2) c = 1;
            else c = e / tl < 0.5f ? 2 : 3;
            if (p.curl > 0.55f && tl - e < 3 && h32((int) us, (int) v, 41) < (p.curl - 0.55f) * 1.4f) al = false;
        } else {
            float dd = -e;
            if (dd < 1) c = 0;
            else if (dd < fw) c = dd < fw - 1 ? 1 : 2;
            else {
                // Bright streaks parallel to the crest, climbing toward it
                float z = dd - fw, fl = frac((z + t / 45f) / 5);
                if (z > 1.2f && fl < 0.22f
                        && ((int) us + (int) (h32((int) (us / 9), (int) Math.floor((z + t / 45f) / 5), 3) * 9)) % 9 < 6) c = z < 6 ? 3 : 4;
                else {
                    float nv = vnoise(us / 4, dd / 3, 17);
                    c = Math.min(5, 3 + (int) Math.floor(z / 4) + (nv > 0.62f ? -1 : nv < 0.3f ? 1 : 0));
                }
                // The foot is thin, ragged and bright
                if (v < 3.5f) {
                    if (vnoise(us / 2.5f, v, 9) < 0.45f - v * 0.08f) al = false;
                    else c = Math.min(c, 3);
                }
            }
        }
        if (p.fall > 0) {
            float n = vnoise(us / 3, v / 2.5f + t / 60f, 47), th = p.fall * (e > -5 ? 1.25f : 0.8f) - 0.12f;
            if (n < th) al = false;
            else if (p.fall > 0.25f) c = n > th + 0.3f ? (n > 0.75f ? 0 : 1) : 2;
        }
        return al ? c : -1;
    }

    /** Sheet B: the hollow face, dark, with streaks of water drawn upward. */
    private static int pixB(float us, float v, Prof p, int t) {
        int c;
        boolean al = true;
        if (v > p.vB0) c = 7;
        else {
            float g = v / Math.max(1, p.vB0), nv = vnoise(us / 2.2f, v / 7 - t / 110f, 29);
            c = Math.max(3, Math.min(6, Math.round(4 + (1 - g) * 2 - (g > 0.85f ? 1 : 0) + (nv - 0.5f) * 1.8f)));
            if (v < 2) {
                float n = vnoise(us / 2.5f, v * 0.8f + t / 80f, 53);
                if (n < 0.3f) al = false;
                else c = n > 0.78f ? 1 : n > 0.52f ? 2 : 3;
            }
        }
        if (p.fall > 0) {
            float n = vnoise(us / 3, v / 2.5f + t / 60f, 49);
            if (n < p.fall * 1.1f - 0.1f) al = false;
            else if (p.fall > 0.25f) c = n > 0.7f ? 1 : 2;
        }
        return al ? c : -1;
    }

    /** The foam line left on the edge, popping bubble by bubble. */
    private static int pixF(float us, float v, int age) {
        float n = vnoise(us / 3, v / 2, 31), gone = clamp((age - 700) / 1200.0);
        if (n < 0.33f || h32((int) us, (int) v, 55) < gone) return -1;
        return n > 0.72f ? 0 : n > 0.52f ? 1 : 2;
    }

    private interface Pix {
        int at(float us, float v, Prof p);
    }

    private void paint(NeptuneSheet S, float ppx, Pix fn) {
        PixelGrid g = S.begin();
        int W = Math.min(TW, (int) Math.ceil(ppx));
        for (int i = 0; i < W; i++) {
            float f = i / ppx;
            Prof p = prof[Math.round(f * NC) % NC];
            float us = f * 560;
            for (int v = 0; v < S.th; v++) {
                int c = fn.at(us, v, p);
                if (c >= 0) g.put(i, v, c);
            }
        }
        S.upload();
    }

    private interface Get {
        /** r, y, v for row k of a column. */
        float[] at(Prof p, int k);
    }

    private void place(NeptuneSheet S, float Rg, float ppx, Get get) {
        int K = S.rows;
        for (int c = 0; c <= NC; c++) {
            Prof p = prof[c];
            float R0 = Rg * p.rad * 16;
            for (int k = 0; k < K; k++) {
                float[] r = get.at(p, k);
                float rr = R0 + r[0];
                S.set(c, k, p.nx * rr, r[1], p.nz * rr);
                int i = c * K + k;
                S.u[i] = ((float) c / NC * ppx) / TW;
                S.v[i] = (r[2] + 0.001f) / S.th;
            }
        }
        S.shadeClosed(0.66f);
    }

    /** Renders frame {@code age} ms after the landing at {@code o} (relative to the eye); false once over. */
    boolean render(MultiBufferSource buffers, Matrix4f m, Vector3f o, float age) {
        if (age < START) return true;
        if (age > LINE_END) return false;
        int t = (int) Math.floor(age / 20) * 20;
        float go = clamp((t - START) / (EDGE - START));
        float Rg = t <= CRASH ? 0.5f + (R - 0.5f) * (1 - (1 - go) * (1 - go)) : R - 3.6f * ss((t - CRASH) / (END - CRASH));
        float ppx = PER * Rg * 16;
        if (t != lastT) {
            lastT = t;
            profiles(t, Rg);
            boolean live = t <= END;
            A.visible = live;
            B.visible = live && t <= CRASH;
            if (live) {
                place(A, Rg, ppx, (p, k) -> new float[] {p.A[2 * k], p.A[2 * k + 1], p.vA[k]});
                final int tt = t;
                paint(A, ppx, (us, v, p) -> v > p.vA[KA - 1] + 0.5f ? -1 : pixA(us, v, p, tt));
                if (B.visible) {
                    place(B, Rg, ppx, (p, k) -> new float[] {p.B[2 * k] + 0.15f, p.B[2 * k + 1], p.vB[k]});
                    paint(B, ppx, (us, v, p) -> v > p.vB[KF - 1] + 0.5f ? -1 : pixB(us, v, p, tt));
                }
                if (!flipSet) {
                    // The back of the wave counts as the front
                    Vector3f a0 = new Vector3f(A.px(1, 3) - A.px(0, 3), A.py(1, 3) - A.py(0, 3), A.pz(1, 3) - A.pz(0, 3));
                    Vector3f a1 = new Vector3f(A.px(0, 4) - A.px(0, 3), A.py(0, 4) - A.py(0, 3), A.pz(0, 4) - A.pz(0, 3));
                    boolean fl = a0.cross(a1).y < 0;
                    java.util.Arrays.fill(A.ccwFront, !fl);
                    java.util.Arrays.fill(B.ccwFront, fl);
                    java.util.Arrays.fill(F.ccwFront, !fl);
                    flipSet = true;
                }
            }
            // The foam line stays on the edge after the crash
            F.visible = t >= CRASH;
            if (F.visible) {
                float fp = PER * R * 16;
                place(F, R, fp, (p, k) -> new float[] {k > 0 ? 6 : -3, 0.25f, k > 0 ? THF - 0.5f : 0});
                final int tt = t;
                paint(F, fp, (us, v, p) -> pixF(us, v, tt));
            }
        }
        A.draw(buffers, m, o);
        B.draw(buffers, m, o);
        F.draw(buffers, m, o);
        // Drops
        VertexConsumer cubes = NeptuneSheet.cubes(buffers);
        float px = 1 / 16f;
        for (Drop d : PAR) {
            float ms = age - d.born;
            if (ms < 0 || ms > d.life) continue;
            Prof p = prof[Math.round(d.f * NC) % NC];
            if (!p.shaped) continue;
            float q = ms / d.life, s = ms / 1000;
            float R0 = (d.lip ? 0.5f + (R - 0.5f) * (1 - (float) Math.pow(1 - clamp((d.born - START) / (EDGE - START)), 2)) : R) * p.rad;
            float Rr = p.Rr != 0 ? p.Rr : 4, H = p.H != 0 ? p.H : 8, Rr3 = p.Rr != 0 ? p.Rr : 3;
            float r0 = d.lip ? Rr * 0.9f : Rr + 2, y0 = d.lip ? Math.max(2, H - Rr3) : d.y0;
            float rr = R0 + r0 * px + d.vr * s, y = y0 * px + d.vy * s - 10 * s * s;
            if (y < 0) continue;
            float z = d.sz * px * (1 - 0.45f * q);
            int ci = (d.lip ? 1 : 0) + (q < 0.3f ? 0 : q < 0.55f ? 1 : q < 0.8f ? 2 : 3);
            NeptuneSheet.cube(cubes, m, o.x + p.nx * rr, o.y + y, o.z + p.nz * rr, z, z, z, NeptunePixels.PAL[ci]);
        }
        return true;
    }
}
