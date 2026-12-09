package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.CutlassPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The dragon breath thrust's trail, laid in the world where the blade tip really went: whoever
 * draws the blade feeds the tip each frame, so a dash cut short by a wall leaves a short trail.
 * A bone lance rides ahead of the tip until the dash ends; behind it a narrow purple breath band,
 * and nine thin wisps either side of the path that the eye rushes past in first person. Mirrors
 * {@code BreathThrust} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
public final class BreathRibbon {
    private static final float LANCE = 0.34f, FIRST_MS = 35, STEP_MS = 4, FADE_MS = 500;
    private static final int WISPS = 9;

    private record Wisp(PixStrip strip, Vec3 head, Vec3 back, float len, float born, int seed) {}

    private final int seed;
    private final float dashEnd;
    private final PixStrip main;
    private final List<Vec3> points = new ArrayList<>();
    private final List<Float> born = new ArrayList<>();
    private final List<Wisp> wisps = new ArrayList<>();
    private Vec3 tip, dir;
    private float clock = -1;
    private double fedAt, unfedSince = -1;

    /** {@code dashEnd}: clip time the dash stops, ms; {@code dashBlocks}: how far it can go. */
    public BreathRibbon(int seed, float dashEnd, float dashBlocks) {
        this.seed = seed;
        this.dashEnd = dashEnd;
        main = new PixStrip((int) Math.ceil((dashBlocks + 2) * PixStrip.PPB), CutlassPixels.BREATH_ROWS, 0.7f);
    }

    /** The blade at clip time {@code t}: tip and unit blade direction in world space. */
    public void feed(float t, Vec3 tipAt, Vec3 bladeDir, double nowMs) {
        clock = t;
        fedAt = nowMs;
        if (t < FIRST_MS) return;
        tip = tipAt;
        dir = bladeDir;
        if (t <= dashEnd + 20 && (born.isEmpty() || t - born.get(born.size() - 1) >= STEP_MS)) {
            points.add(tipAt);
            born.add(t);
        }
        // Wisps come off the path just behind the tip, left and right in turn, high and low.
        Vec3 flat = new Vec3(bladeDir.x, 0, bladeDir.z);
        if (flat.lengthSqr() < 1.0E-6) return;
        Vec3 fwd = flat.normalize(), side = new Vec3(-fwd.z, 0, fwd.x), back = fwd.scale(-1);
        while (wisps.size() < WISPS) {
            int i = wisps.size();
            float at = 45 + i * (dashEnd - 45) / WISPS;
            if (t < at) break;
            int sd = seed;
            double off = (i % 2 == 1 ? 1 : -1) * (0.55 + 0.55 * h32(i, sd, 1)), up = -0.55 + 0.75 * h32(i, sd, 2);
            float len = 0.6f + 0.5f * h32(i, sd, 3);
            Vec3 head = tipAt.add(side.scale(off)).add(0, up, 0).add(back.scale(0.25));
            wisps.add(new Wisp(new PixStrip((int) Math.ceil(len * PixStrip.PPB) + 2, CutlassPixels.WISP_ROWS, 1.2f),
                    head, back, len, at, sd + i * 7));
        }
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
        return time(nowMs) > dashEnd + FADE_MS;
    }

    public void close() {
        main.close();
        for (Wisp w : wisps) w.strip.close();
    }

    public void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs) {
        if (clock < FIRST_MS || points.isEmpty()) return;
        float t = time(nowMs);
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        boolean lance = t <= dashEnd + 40 && tip != null;
        List<Vec3> pts = new ArrayList<>();
        List<Float> when = new ArrayList<>();
        if (lance) {
            pts.add(tip.add(dir.scale(LANCE)));
            when.add(t);
        }
        for (int i = points.size() - 1; i >= 0; i--) {
            pts.add(points.get(i));
            when.add(born.get(i));
        }
        float lancePx = lance ? LANCE * PixStrip.PPB : 0;
        main.draw(buffers, m, eye, pts, when, t, (a, row, age, ft) ->
                CutlassPixels.breath(a, row, age, ft, lancePx, seed, CutlassPixels.BREATH_ROWS / 2, false));
        main.endBatch(buffers);
        for (Wisp w : wisps) {
            if (t < w.born) continue;
            List<Vec3> wp = new ArrayList<>();
            List<Float> wb = new ArrayList<>();
            for (int i = 0; i <= 6; i++) {
                wp.add(w.head.add(w.back.scale(w.len * i / 6.0)));
                wb.add(w.born - 30 * i / 6f);
            }
            w.strip.draw(buffers, m, eye, wp, wb, t, (a, row, age, ft) ->
                    CutlassPixels.breath(a, row, age, ft, 0, w.seed, CutlassPixels.WISP_ROWS / 2, true));
            w.strip.endBatch(buffers);
        }
        // Soft light at the lance while it flies: the only smooth part.
        if (tip != null && t <= dashEnd + 60) {
            float fade = t < dashEnd ? 1 : 1 - (t - dashEnd) / 60;
            var right = new org.joml.Vector3f(camera.getLeftVector()).negate();
            var up = new org.joml.Vector3f(camera.getUpVector());
            Vec3 c1 = tip.add(dir.scale(0.25)).subtract(eye), c2 = tip.add(dir.scale(0.3)).subtract(eye);
            var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            SoftFx.billboard(out, m, new org.joml.Vector3f((float) c1.x, (float) c1.y, (float) c1.z), right, up, 0.2f, 0,
                    0xB070F0, 0.45f * fade);
            SoftFx.billboard(out, m, new org.joml.Vector3f((float) c2.x, (float) c2.y, (float) c2.z), right, up, 0.07f, 0,
                    0xFFF0F6, 0.5f * fade);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
    }
}
