package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.NeptunePixels;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The tide mark: a thread of water flicked from the tip strikes the target; from its feet a ring of
 * wave curls up in a spiral to the waist and closes into a tide line, a band of water carrying four
 * small crests that roll round the target once every 1.6 s. The water level is the countdown: over
 * the last 1.5 s it sinks from the waist to the feet like an ebbing tide. Drops fall off its lower
 * edge and gather in a small puddle that dries at the end.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/neptune_ring.js}; the radius and the waist
 * follow the target's size.
 */
final class NeptuneRing {
    static final float RISE = 290, TURN = 1600, MARK = 5000, SINK = 1500;
    private static final int NC = 96, K = 10, TW = 72, TH = 28, KP = 2, TWP = 72, THP = 12;
    private static final double TAU = Math.PI * 2;
    /** A thin upright band of water, not a tube: section points (out, up). */
    private static final float[][] PRO = {{-0.5f, 0}, {-0.7f, 0.35f}, {-0.7f, 0.7f}, {-0.45f, 0.93f}, {0, 1.04f}, {0.55f, 0.95f},
            {0.85f, 0.7f}, {0.9f, 0.35f}, {0.7f, 0}, {0.35f, -0.1f}};

    private record Drip(float ph, float born, float life) {}

    private static final Drip[] DR = new Drip[90];

    static {
        for (int i = 0; i < DR.length; i++) {
            float r1 = h32(i, 1, 331), r2 = h32(i, 2, 331);
            DR[i] = new Drip((float) (r1 * TAU), 380 + (i < 60 ? 3400 * r2 : MARK - SINK + SINK * r2), 260);
        }
    }

    private final NeptuneSheet B = new NeptuneSheet(NC, K, TW, TH, new float[] {0.62f, 0.7f, 0.84f});
    private final NeptuneSheet F = new NeptuneSheet(NC, KP, TWP, THP, new float[] {0.62f, 0.7f, 0.84f});
    private final float[] bv = new float[(NC + 1) * K];
    /** Ring radius and waist height, pixels. */
    private final float ringR, waist;
    private int lastT = Integer.MIN_VALUE;
    private float up, sink, base, cov, spin, hk;

    NeptuneRing(float ringR, float waist) {
        this.ringR = ringR;
        this.waist = waist;
    }

    void close() {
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

    private static float eo(double q) {
        return (float) (1 - Math.pow(1 - clamp(q), 3));
    }

    private static float frac(double x) {
        return (float) (x - Math.floor(x));
    }

    /** A crest's height at {@code psi} from its peak (ahead positive): a gentle back over 0.9 rad, a steep front over 0.16. */
    private static float crest(double psi) {
        psi = ((psi + Math.PI) % TAU + TAU) % TAU - Math.PI;
        return psi < -0.9 || psi > 0.16 ? 0 : psi < 0 ? (float) Math.pow(1 + psi / 0.9, 2) : (float) (1 - psi / 0.16);
    }

    private void state(float a) {
        up = eo(a / RISE);
        sink = ss((a - (MARK - SINK)) / SINK);
        base = 1 + (waist - 1) * up - (waist - 1) * sink;      // lower edge of the band, pixels
        cov = ss(a / RISE * 1.15);                              // rising, the ring has not closed yet
        spin = (float) (a / TURN * TAU);
        hk = (1 - 0.45f * sink) * (0.5f + 0.5f * up);
    }

    private void shape(float a) {
        state(a);
        for (int c = 0; c <= NC; c++) {
            double ph = (c % NC) / (double) NC * TAU;
            float cr = 0;
            for (int q = 0; q < 4; q++) cr = Math.max(cr, crest(ph - spin - q * TAU / 4) * (q % 2 != 0 ? 0.8f : 1));
            float h = (5.5f + 4 * cr) * hk, v = 0, pr0 = 0, pr1 = 0;
            // Rising, the ring is a spiral, its leading end higher
            float helix = (1 - up) * (float) (ph / TAU) * 7;
            for (int k = 0; k < K; k++) {
                float dr = PRO[k][0], fy = PRO[k][1], y = fy * h;
                // The upper part of a crest leans ahead: the curling lip
                float lean = cr > 0.55f && fy > 0.6f ? 0.12f * (cr - 0.55f) / 0.45f * (fy - 0.6f) / 0.48f : 0;
                float r = ringR + dr * (1 + 0.4f * cr) + 1.4f * cr * fy * fy, yy = base + helix + y;
                if (k > 0) v += (float) Math.hypot(r - pr0, yy - pr1);
                pr0 = r;
                pr1 = yy;
                int i = c * K + k;
                bv[i] = v;
                double phl = ph + lean;
                B.set(c, k, (float) Math.cos(phl) * r, yy, (float) Math.sin(phl) * r);
                B.u[i] = (float) c / NC;
                B.v[i] = Math.min(v, TH - 0.5f) / TH;
            }
        }
        B.shadeClosed(0.66f);
        for (int c = 0; c <= NC; c++) {
            double ph = (c % NC) / (double) NC * TAU;
            float v = 0;
            for (int k = 0; k < KP; k++) {
                float r = k > 0 ? 15 * ringR / 11 : 3;
                if (k > 0) v += r - 3;
                F.set(c, k, (float) Math.cos(ph) * r, 0.25f, (float) Math.sin(ph) * r);
                F.u[c * KP + k] = (float) c / NC;
                F.v[c * KP + k] = Math.min(v, THP - 0.5f) / THP;
            }
        }
        F.shadeClosed(0.66f);
    }

    private int pixB(int i, int v, int c, int t) {
        double ph = (c % NC) / (double) NC * TAU;
        float u = (float) i / TW;
        if (u > cov + 0.02f) return -1;                                     // the part not yet closed
        float cr = 0;
        for (int q = 0; q < 4; q++) cr = Math.max(cr, crest(ph - spin - q * TAU / 4));
        int base0 = c * K;
        float vC = bv[base0 + 4], vO = bv[base0 + 8], vE = bv[base0 + 9], e = v - vC;
        if (v > vE + 0.5f) return -1;
        int cc;
        boolean al = true;
        float saw = frac(i / 9f + 0.5f * vnoise(i / 12f, 0, 41)), fw = 0.8f + (1 - saw) * 1.1f + 1.6f * cr;
        // The top edge is cut in scallops, a ragged line of crests like the swing's lip
        if (Math.abs(e) < 1.3f && saw > 0.62f + 0.3f * cr) return -1;
        if (Math.abs(e) < fw * (e < 0 ? 0.5f : 1)) cc = Math.abs(e) < 0.8f || (cr > 0.75f && e > 0) ? 0 : 1;   // foam top, thick only on a curl
        else if (e > 0 && v <= vO) {
            // Outside: streaks flowing the way it turns
            float z = e - fw, n = vnoise(i / 9f - t / 120f, v / 1.1f, 57);
            cc = Math.min(5, 4 + (z > 4.5f ? 1 : 0) + (n > 0.7f ? -1 : n < 0.25f ? 1 : 0));
            if (z < 1) cc = 3;
        } else if (e > 0) cc = (i + t / 40) % 5 == 0 ? 2 : 4;              // the bright dripping edge
        else {
            float n = vnoise(i / 6f - t / 140f, v / 1.4f, 59);              // inside, dark
            cc = n > 0.6f ? 4 : 5;
        }
        if (sink > 0) {
            float n = vnoise(i / 2.5f, v / 2f + t / 70f, 63);
            if (n < sink * 0.55f - 0.05f) al = false;
        }
        if (u > cov - 0.06f) {                                              // the spiral's leading end breaks into foam
            if (vnoise(i, v, 3) < 0.5f) al = false;
            else cc = Math.min(cc, 1);
        }
        return al ? cc : -1;
    }

    private int pixF(int i, int v, float a) {
        float r = (float) v / THP, n = vnoise(i / 2.5f, v / 1.5f, 67), grow = clamp((a - 350) / 900) * (1 + 0.5f * sink),
                dry = clamp((a - MARK) / 300);
        float edge = 0.2f + 0.45f * grow * (0.75f + 0.5f * vnoise(i / 5f, 2, 7));
        if (r > edge || n < 0.38f + 0.6f * dry) return -1;
        return r > edge - 0.1f ? 2 : n > 0.72f ? 3 : n > 0.5f ? 4 : 5;
    }

    /**
     * Renders {@code a} ms after the mark took hold (negative: the thread is still flying) round the
     * feet at {@code o}; {@code tip} and {@code chest} are where the thread starts and lands, all
     * relative to the eye. {@code flight} is how long the thread flies. False once over.
     */
    boolean render(MultiBufferSource buffers, Matrix4f m, Vector3f o, float a, float flight, Vector3f tip, Vector3f chest) {
        if (a > MARK + 300) return false;
        float px = 1 / 16f;
        if (a < 0) {
            // The thread: a line of foam white from the tip, a few drops trailing
            float q = clamp(1 + a / flight);
            Vector3f hd = new Vector3f(tip).lerp(chest, q), dir = new Vector3f(chest).sub(tip).normalize();
            float reach = tip.distance(hd);
            int tq = (int) Math.floor((a + flight) / 20);
            VertexConsumer cubes = NeptuneSheet.cubes(buffers);
            for (int j = 0; j < 22; j++) {
                float back = j * 0.9f * px * (1 + j * 0.06f);
                if (back > reach) break;
                Vector3f p = new Vector3f(hd).fma(-back, dir);
                if (j > 10) p.y -= (j - 10) * 0.3f * px * q;
                if (j > 12 && h32(j, tq, 3) < 0.4f) continue;
                float z = (j < 2 ? 2 : 1) * px;
                NeptuneSheet.cube(cubes, m, p.x, p.y, p.z, z, z, z, NeptunePixels.PAL[j < 3 ? 0 : j < 8 ? 1 : j < 14 ? 2 : 3]);
            }
            return true;
        }
        int t = (int) Math.floor(a / 20) * 20;
        B.visible = true;
        F.visible = a > 350;
        if (t != lastT) {
            lastT = t;
            shape(t);
            PixelGrid g = B.begin();
            for (int i = 0; i < TW; i++) {
                int c = Math.round((float) i / TW * NC);
                for (int v = 0; v < TH; v++) {
                    int cc = pixB(i, v, c, t);
                    if (cc >= 0) g.put(i, v, cc);
                }
            }
            B.upload();
            if (F.visible) {
                PixelGrid gf = F.begin();
                for (int i = 0; i < TWP; i++) {
                    for (int v = 0; v < THP; v++) {
                        int cc = pixF(i, v, t);
                        if (cc >= 0) gf.put(i, v, cc);
                    }
                }
                F.upload();
            }
        }
        B.draw(buffers, m, o);
        F.draw(buffers, m, o);
        VertexConsumer cubes = NeptuneSheet.cubes(buffers);
        // The hit: a small ring of splash at the feet
        if (a < 200) {
            float s = a / 1000;
            for (int j = 0; j < 24; j++) {
                double ph = j / 24.0 * TAU + h32(j, 1, 5);
                float sp = 0.8f + 1.4f * h32(j, 2, 5), vy = 1.5f + 2 * h32(j, 3, 5);
                float r = 4 * px + sp * s, y = vy * s - 10 * s * s;
                if (y < 0) continue;
                NeptuneSheet.cube(cubes, m, o.x + (float) Math.cos(ph) * r, o.y + y, o.z + (float) Math.sin(ph) * r, px, px, px,
                        NeptunePixels.PAL[a < 80 ? 0 : 2]);
            }
        }
        // Drips off the lower edge
        for (Drip d : DR) {
            float ms = a - d.born;
            if (ms < 0 || ms > d.life) continue;
            state(Math.max(0, d.born));
            float s = ms / 1000, y = (base - 1) * px - 10 * s * s;
            if (y < 0) continue;
            float r = (ringR + 1.5f) * px;
            NeptuneSheet.cube(cubes, m, o.x + (float) Math.cos(d.ph) * r, o.y + y, o.z + (float) Math.sin(d.ph) * r, px, px * 1.5f, px,
                    NeptunePixels.PAL[2 + (ms > 120 ? 1 : 0)]);
        }
        state(t);
        return true;
    }
}
