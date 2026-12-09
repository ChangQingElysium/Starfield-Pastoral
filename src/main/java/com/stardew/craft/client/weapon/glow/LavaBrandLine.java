package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The molten brand's heat line: at contact a jagged pixel bolt joins the blade tip to the target
 * for two frames, then snaps into three pieces that cool and shed sparks. The brand lands from
 * up to 5.5 blocks away, and the line is what ties the cut to the target it hit. The strip is
 * as many texels long as the gap, so it keeps the grain of the slash; a soft glow under it is
 * the light.
 *
 * <p>Mirrors {@code paintLine} in {@code build/work/weapon-vfx-craft/preview/fx.html}.
 */
public final class LavaBrandLine {
    private static final float FULL_MS = 45, LIFE_MS = 240;
    private static final int MAX_LEN = 96, ROWS = 9, MID = 4, STEP = 5;
    private static final List<LavaBrandLine> ACTIVE = new ArrayList<>();

    private final Vec3 target, worldStart;
    @Nullable private final Vector3f handStart;
    private final double start;
    private final int seed;
    @Nullable private PixelCanvas canvas;
    private int paintedLen;

    private LavaBrandLine(Vec3 target, Vec3 worldStart, @Nullable Vector3f handStart, double start) {
        this.target = target;
        this.worldStart = worldStart;
        this.handStart = handStart;
        this.start = start;
        seed = (int) Math.floor(target.x * 16) * 73 ^ (int) Math.floor(target.z * 16) * 31 ^ (int) start;
    }

    /**
     * {@code handStart}: the blade tip in hand-camera space when the local player's own line
     * is drawn in the hand pass; otherwise null and the line leaves from {@code worldStart}.
     */
    public static void spawn(Vec3 target, Vec3 worldStart, @Nullable Vector3f handStart, double startMs) {
        if (ACTIVE.size() >= 8) ACTIVE.removeFirst().close();
        ACTIVE.add(new LavaBrandLine(target, worldStart, handStart, startMs));
    }

    public static void clear() {
        ACTIVE.forEach(LavaBrandLine::close);
        ACTIVE.clear();
    }

    private void close() {
        if (canvas != null) canvas.release();
        canvas = null;
    }

    /** World pass; the pose holds the view rotation only. */
    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double nowMs) {
        ACTIVE.removeIf(line -> {
            boolean done = nowMs - line.start > LIFE_MS;
            if (done) line.close();
            return done;
        });
        Vec3 eye = camera.getPosition();
        Matrix4f m = pose.last().pose();
        for (LavaBrandLine line : ACTIVE) {
            if (line.handStart == null) {
                line.drawLight(buffers, m, offset(line.worldStart, eye), offset(line.target, eye),
                        (float) (nowMs - line.start), false);
            }
        }
        buffers.endBatch(SoftFx.Sprite.STREAK.add(false));
        buffers.endBatch(SoftFx.Sprite.GLOW.add(false));
        for (LavaBrandLine line : ACTIVE) {
            if (line.handStart != null) continue;
            line.drawPixels(buffers, m, offset(line.worldStart, eye), offset(line.target, eye),
                    (float) (nowMs - line.start));
            if (line.canvas != null) buffers.endBatch(line.canvas.type());
        }
    }

    /** Hand pass: the local player's lines, from the blade tip to the target's place on screen. */
    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs,
            float fovScale) {
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f back = new Vector3f(camera.getLookVector()).negate();
        Matrix3f toCamera = new Matrix3f(right.x, up.x, back.x, right.y, up.y, back.y, right.z, up.z, back.z);
        Vec3 eye = camera.getPosition();
        Matrix4f m = pose.last().pose();
        for (LavaBrandLine line : ACTIVE) {
            if (line.handStart == null) continue;
            Vector3f end = offset(line.target, eye).mul(toCamera);
            end.x *= fovScale;
            end.y *= fovScale;
            float age = (float) (nowMs - line.start);
            line.drawLight(buffers, m, line.handStart, end, age, true);
            line.drawPixels(buffers, m, line.handStart, end, age);
        }
    }

    private static Vector3f offset(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    private void drawLight(MultiBufferSource buffers, Matrix4f m, Vector3f a, Vector3f b, float age, boolean top) {
        if (age < 0 || age > LIFE_MS) return;
        Vector3f view = new Vector3f(a).add(b).mul(-0.5f).normalize();
        if (age < FULL_MS) {
            SoftFx.streak(buffers.getBuffer(SoftFx.Sprite.STREAK.add(top)), m, a, b, view, 0.16f, 0xFF7A1A, 0.35f);
        }
        if (age < 70) {
            float k = 1 - age / 70;
            Vector3f right = new Vector3f(view).cross(0, 1, 0);
            if (right.lengthSquared() < 1.0E-6f) right.set(1, 0, 0);
            right.normalize();
            Vector3f up = new Vector3f(right).cross(view).normalize();
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add(top)), m, a, right, up, 0.14f, 0, 0xFFD890,
                    0.6f * k);
        }
    }

    private void drawPixels(MultiBufferSource buffers, Matrix4f m, Vector3f a, Vector3f b, float age) {
        if (age < 0 || age > LIFE_MS) return;
        Vector3f along = new Vector3f(b).sub(a);
        float dist = along.length();
        if (dist < 1.0E-3f) return;
        int len = Math.max(8, Math.min(MAX_LEN, Math.round(dist * PixelCanvas.TEXELS_PER_BLOCK)));
        if (canvas == null) canvas = PixelCanvas.obtain(MAX_LEN, ROWS);
        int frame = (int) Math.floor(age / 20) * 20;
        if (frame != canvas.frame || len != paintedLen) {
            canvas.frame = frame;
            paintedLen = len;
            paint(canvas.grid, frame, len);
            canvas.upload();
        }
        Vector3f view = new Vector3f(a).add(b).mul(-0.5f).normalize();
        Vector3f across = new Vector3f(along).cross(view);
        if (across.lengthSquared() < 1.0E-8f) return;
        across.normalize(ROWS / PixelCanvas.TEXELS_PER_BLOCK / 2);
        Vector3f c = new Vector3f(a).add(b).mul(0.5f);
        canvas.quad(buffers, m, c, along.mul(0.5f), across, len / (float) MAX_LEN);
    }

    /** Paints frame {@code t} over the first {@code len} columns; column 0 is the blade end. */
    private void paint(PixelGrid g, int t, int len) {
        g.clear();
        if (t > LIFE_MS) return;
        double q = t < FULL_MS ? 0 : (t - FULL_MS) / (LIFE_MS - FULL_MS), gap = 0.28 * (1 - (1 - q) * (1 - q));
        int flick = t / 40;
        // Kink points every five texels; both ends stay pinned to the middle row.
        int n = (int) Math.ceil(len / (double) STEP);
        int[] ys = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            ys[i] = i == 0 || i == n ? MID : MID + (int) Math.round((h32(seed, i, flick) - 0.5) * 5);
        }
        int prev = Integer.MIN_VALUE;
        for (int x = 0; x < len; x++) {
            double u = (x + 0.5) / len, m = 0;
            if (t >= FULL_MS) {
                int k = Math.min(2, (int) Math.floor(u * 3));
                double from = k / 3.0 + gap / 2, to = (k + 1) / 3.0 - gap / 2;
                if (u < from || u > to) {
                    prev = Integer.MIN_VALUE;
                    continue;
                }
                m = Math.abs((u - from) / (to - from) - 0.5) * 2;
            }
            int i = Math.min(n - 1, x / STEP);
            double f = (x - i * STEP) / (double) STEP;
            int y = (int) Math.round(ys[i] + (ys[i + 1] - ys[i]) * f);
            int c = Math.min(9, (int) Math.round(q * 5 + m * 2));
            // Join the steps so the bolt stays one connected line.
            if (prev != Integer.MIN_VALUE) {
                for (int yy = Math.min(prev, y); yy <= Math.max(prev, y); yy++) g.set(x, yy, c);
            } else {
                g.set(x, y, c);
            }
            if (q < 0.5) {
                g.set(x, y - 1, Math.min(9, c + 3));
                g.set(x, y + 1, Math.min(9, c + 3));
            }
            prev = y;
        }
        // Sparks shed from the breaks.
        if (t >= FULL_MS) {
            for (int i = 0; i < 6; i++) {
                double u = (i / 2 + 1) / 3.0 - (i % 2 == 1 ? 0 : gap);
                int x = (int) Math.floor(u * len) + (int) Math.round((h32(seed, i) - 0.5) * 4);
                int y = MID + (i % 2 == 1 ? -1 : 1) * (int) Math.round(1 + q * 3);
                g.set(x, y, (int) Math.round(2 + q * 6));
            }
        }
    }
}
