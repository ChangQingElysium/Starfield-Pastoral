package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.CutlassPixels;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dragon breath judgement's fan: a flat band of fangs lying at the caster's waist where the
 * cast began, opening angle by angle as the blade sweeps across it. The fangs on the rim are the
 * breath stacks spent. Its clock is fed by whoever draws the blade, so it waits out the hit-stop
 * with the blade. Mirrors {@code fanFx} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
public final class BreathFan {
    private static final float PPB = 16;

    private final Vec3 center, forward, right;
    private final float radius, half;
    private final int teeth, seed, w, h;
    /** Tip angle through the sweep, degrees left of forward, against clip time. */
    private final float[] sweepT, sweepPhi;
    private final float endMs;
    private final PixelCanvas canvas;
    private float clock = -1;
    private double fedAt, unfedSince = -1;
    private int drawn = Integer.MIN_VALUE;

    /**
     * {@code center}: the caster at the waist; {@code forward}: horizontal unit facing at the cast;
     * {@code sweepT}/{@code sweepPhi}: where the tip pointed when, rising from right to left;
     * {@code mirror}: a left-handed caster, whose sweep runs from left to right.
     */
    public BreathFan(Vec3 center, Vec3 forward, float radius, float angle, int teeth, int seed, float[] sweepT,
            float[] sweepPhi, float endMs, boolean mirror) {
        this.center = center;
        this.forward = forward;
        // A left-handed swing runs the other way: the same fan, seen in a mirror.
        right = new Vec3(-forward.z, 0, forward.x).scale(mirror ? -1 : 1);
        this.radius = radius;
        half = angle / 2;
        this.teeth = teeth;
        this.seed = seed;
        this.sweepT = sweepT;
        this.sweepPhi = sweepPhi;
        this.endMs = endMs;
        float r = radius + 0.6f;
        w = (int) Math.ceil(2 * r * Math.sin(Math.toRadians(half)) * PPB) + 4;
        h = (int) Math.ceil(r * PPB) + 2;
        canvas = PixelCanvas.obtain(w, h);
    }

    public void feed(float t, double nowMs) {
        clock = t;
        fedAt = nowMs;
    }

    private float time(double nowMs) {
        return clock + (float) (nowMs - fedAt);
    }

    public boolean done(double nowMs) {
        if (clock < 0) {
            // Nobody draws the blade (the caster is out of sight): give up after a while.
            if (unfedSince < 0) unfedSince = nowMs;
            return nowMs - unfedSince > 2000;
        }
        return time(nowMs) > endMs;
    }

    public void close() {
        canvas.release();
    }

    /** When the tip swept angle {@code phi}; never if it never got there. */
    private float passAt(float phi) {
        for (int i = 1; i < sweepT.length; i++) {
            if (sweepPhi[i] >= phi && sweepPhi[i - 1] < phi) {
                float f = (phi - sweepPhi[i - 1]) / (sweepPhi[i] - sweepPhi[i - 1]);
                return sweepT[i - 1] + (sweepT[i] - sweepT[i - 1]) * f;
            }
        }
        return phi <= sweepPhi[0] ? sweepT[0] : 1.0E9f;
    }

    public void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs) {
        if (clock < 0) return;
        float t = time(nowMs);
        if (t < sweepT[0] || t > endMs) return;
        int frame = (int) Math.floor(t / 20) * 20 + 10;
        if (frame != drawn) {
            drawn = frame;
            PixelGrid g = canvas.grid;
            g.clear();
            float bigR = radius * PPB;
            float[] pass = new float[(int) (half * 8) + 41];
            boolean[] have = new boolean[pass.length];
            for (int j = 0; j < h; j++) {
                for (int i = 0; i < w; i++) {
                    float x = (i + 0.5f) - w / 2f, z = h - (j + 0.5f), r = (float) Math.hypot(x, z);
                    if (r > bigR + 2) continue;
                    float phi = (float) Math.toDegrees(Math.atan2(-x, z));
                    int key = Math.round(phi * 4), slot = key + (int) (half * 4) + 20;
                    if (slot < 0 || slot >= pass.length) continue;
                    if (!have[slot]) {
                        pass[slot] = passAt(key / 4f);
                        have[slot] = true;
                    }
                    float idx = CutlassPixels.fan(r, phi, frame, pass[slot], bigR, teeth, seed, half);
                    if (!Float.isNaN(idx)) g.a[j * w + i] = (byte) Math.min(8, Math.round(idx));
                }
            }
            canvas.upload(g, CutlassPixels.PAL);
        }
        Vec3 eye = camera.getPosition();
        float depth = h / PPB, span = w / PPB;
        Vec3 c = center.add(forward.scale(depth / 2)).subtract(eye);
        Vector3f halfU = new Vector3f((float) right.x, 0, (float) right.z).mul(span / 2);
        Vector3f halfV = new Vector3f((float) -forward.x, 0, (float) -forward.z).mul(depth / 2);
        Matrix4f m = pose.last().pose();
        canvas.quad(buffers, m, new Vector3f((float) c.x, (float) c.y, (float) c.z), halfU, halfV, 1);
        buffers.endBatch(canvas.type());
    }
}
