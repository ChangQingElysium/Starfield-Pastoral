package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.NeptunePixels;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Water chains: the links trailing the anchor, the chain that hauls the marked target in and the
 * one wrapped round its feet, plus the small whirlpool under them. A link is no rigid model: a
 * 5×9 ring of one-pixel cubes with its corners cut, the water stepping round it one cube at a time;
 * it breaks up cube by cube, and links the current rushes through flash white. The whirlpool is a
 * small pixel plate on the ground, four thin foam arms turning round a dark eye.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/neptune_chain.js}.
 */
final class NeptuneChains {
    private static final double TAU = Math.PI * 2;
    private static final float PX = 1 / 16f;
    /** The ring's cubes (x, y in pixels from its centre), their place round it and their break-up order. */
    private static final float[] RX, RY, RS, RN;
    /** The water stepping round a link, hand-ordered: a white fleck, then lighter water, the rest mid to deep. */
    private static final int[] FLOW = {1, 2, 3, 3, 4, 4, 3, 5, 4, 3, 0, 2, 3, 4, 4, 5, 4, 3, 2, 3};
    private static final int WS = 28;

    static {
        java.util.List<int[]> o = new java.util.ArrayList<>();
        for (int x = 1; x <= 3; x++) {
            o.add(new int[] {x, 0});
            o.add(new int[] {x, 8});
        }
        for (int y = 1; y <= 7; y++) {
            o.add(new int[] {0, y});
            o.add(new int[] {4, y});
        }
        RX = new float[o.size()];
        RY = new float[o.size()];
        RS = new float[o.size()];
        RN = new float[o.size()];
        for (int i = 0; i < o.size(); i++) {
            int x = o.get(i)[0], y = o.get(i)[1];
            float cx = x - 2, cy = y - 4;
            RX[i] = cx;
            RY[i] = cy;
            double s = Math.atan2(cy, cx * 1.8) / TAU + 1;
            RS[i] = (float) (s - Math.floor(s));
            RN[i] = h32(x, y, 131);
        }
    }

    private PixelCanvas whirl;
    private int lastW = Integer.MIN_VALUE;
    /** Links drawn this frame, to stagger their flow. */
    private int used;

    void close() {
        if (whirl != null) whirl.release();
        whirl = null;
    }

    void begin() {
        used = 0;
    }

    /**
     * A link centred on {@code pos} (relative to the eye) lying along {@code dir}, turned
     * {@code twist} about it; {@code scale} its size, {@code dis} how far it has broken up, {@code flash}
     * how white the current has made it. {@code t} is the clip time for the flow.
     */
    void link(VertexConsumer out, Matrix4f m, Vector3f pos, Vector3f dir, float twist, float scale, float dis, float flash,
            float t) {
        used++;
        Quaternionf q = new Quaternionf().rotationTo(0, 1, 0, dir.x, dir.y, dir.z).rotateY(twist);
        float phase = (float) Math.floor(t / 45 + used * 7) / FLOW.length, s = PX * scale;
        Vector3f c = new Vector3f();
        for (int i = 0; i < RX.length; i++) {
            if (RN[i] < dis) continue;
            q.transform(c.set(RX[i] * s, RY[i] * s, 0)).add(pos);
            double f = RS[i] + phase;
            int idx = (int) Math.floor((f - Math.floor(f)) * FLOW.length) % FLOW.length;
            NeptuneSheet.cube(out, m, c, q, s, NeptunePixels.PAL[FLOW[idx]], flash);
        }
    }

    static void drop(VertexConsumer out, Matrix4f m, Vector3f p, int ci, int sz) {
        float z = sz * PX;
        NeptuneSheet.cube(out, m, p.x, p.y, p.z, z, z, z, NeptunePixels.PAL[ci]);
    }

    /** A ring of splash round {@code c} (relative to the eye), {@code ms} after it began. */
    static void splash(VertexConsumer out, Matrix4f m, Vector3f c, float ms, int seed, int n, float sp, float up) {
        if (ms < 0 || ms > 420) return;
        float s = ms / 1000;
        for (int j = 0; j < n; j++) {
            double ph = (double) j / n * TAU + h32(j, seed, 1);
            float v = sp * (0.5f + h32(j, seed, 2)), vy = up * (0.5f + h32(j, seed, 3)), y = vy * s - 10 * s * s;
            if (y < -0.05f) continue;
            drop(out, m, new Vector3f(c.x + (float) Math.cos(ph) * v * s, c.y + y, c.z + (float) Math.sin(ph) * v * s),
                    ms < 120 ? 0 : ms < 250 ? 1 : 2, 1);
        }
    }

    /** The whirlpool on the ground at {@code c} (relative to the eye), {@code age} ms old, {@code fade} 0–1 as it dies. */
    void whirl(MultiBufferSource buffers, Matrix4f m, Vector3f c, float age, float fade) {
        if (whirl == null) whirl = PixelCanvas.obtain(WS, WS);
        int tqi = (int) Math.floor(age / 40);
        if (tqi != lastW) {
            lastW = tqi;
            paintWhirl(whirl.grid, age, fade);
            whirl.upload(whirl.grid, NeptunePixels.PAL);
        }
        float h = WS * PX / 2;
        whirl.quad(buffers, m, new Vector3f(c.x, c.y + 0.03f, c.z), new Vector3f(h, 0, 0), new Vector3f(0, 0, h), 1);
    }

    private static void paintWhirl(PixelGrid g, float age, float fade) {
        g.clear();
        float tq = (float) Math.floor(age / 40) * 40;
        for (int y = 0; y < WS; y++) {
            for (int x = 0; x < WS; x++) {
                float dx = x + 0.5f - WS / 2f, dy = y + 0.5f - WS / 2f, r = (float) Math.hypot(dx, dy) / (WS / 2f);
                float th = (float) Math.atan2(dy, dx);
                float edge = 0.55f + 0.4f * Math.min(1, age / 500) * (1 - 0.6f * fade) + 0.08f * (vnoise(th * 2, 0, 9) - 0.5f);
                if (r > edge || r < 0.14f) continue;
                double armd = th / TAU * 4 + r * 2.2 - tq / 1100 + 0.25 * vnoise(r * 4, th, 13);
                float arm = (float) (armd - Math.floor(armd)), n = vnoise(x / 2.5f, y / 2.5f + tq / 300, 111),
                        n2 = h32(x, y, (int) (tq / 120));
                // A deep eye, lighter outward; four thin foam arms each trailed by bright water, mid-deep water between
                int deep = r < 0.3f ? 2 : r < 0.5f ? 1 : 0;
                int c = arm < 0.09f ? (r > edge - 0.15f || n2 < 0.3f ? 0 : 1) : arm < 0.2f ? 2 + (n < 0.4f ? 1 : 0)
                        : 3 + deep + (n < 0.35f ? 1 : n > 0.72f ? -1 : 0);
                if (arm > 0.5f && arm < 0.58f && n > 0.55f) c = 2;
                c = Math.max(0, Math.min(7, c));
                if (r > edge - 0.1f && n < 0.5f) continue;
                if (n < fade * 1.1f - 0.05f) continue;
                g.put(x, y, c);
            }
        }
    }
}
