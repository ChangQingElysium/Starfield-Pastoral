package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A 64 by 64 camera-facing pixel board of the carving knife's, 16 texels a block, repainted on
 * 20 ms frames in its own ice-and-steel palette. The local player's own boards are drawn in the
 * hand pass, the rest in the world.
 */
abstract class KnifeBoard {
    static final int SIZE = 64, C = 32;
    /** White, ice blues to deep navy (7 is the rim), then bright, mid and dark steel chips. */
    static final int[] PAL = {0xFFFFFF, 0xE4F4FF, 0xB9E1F7, 0x86C3EA, 0x5C9BD1, 0x3F6FA8, 0x2C4878, 0x1D2B4C,
            0xC8D4DC, 0x8E9BA8, 0x56606E};
    /** Indices from here on are steel dust and never cover colour. */
    static final int DUST = 9;
    private static final PixelGrid GRID = new PixelGrid(SIZE, SIZE, DUST);

    final double start;
    final boolean own;
    @Nullable private PixelCanvas canvas;

    KnifeBoard(double start, boolean own) {
        this.start = start;
        this.own = own;
    }

    /** Paints frame {@code t} (ms since {@link #start}); {@code (cx, cy)}: the cut on screen, x right, y up. */
    abstract void paint(PixelGrid g, int t, double cx, double cy);

    /** Where the board sits in the world, or null when it has nothing to sit on any more. */
    @Nullable
    abstract Vec3 origin();

    /** The cut in world space, which the paint turns into a screen direction. */
    abstract Vector3f cut();

    boolean done(double nowMs) {
        return nowMs - start > lifeMs();
    }

    abstract float lifeMs();

    /** How much bigger than 16 texels a block the board is drawn. */
    float scale() {
        return 1;
    }

    void close() {
        if (canvas != null) canvas.release();
        canvas = null;
    }

    static void renderWorld(List<? extends KnifeBoard> boards, PoseStack pose, MultiBufferSource.BufferSource buffers,
            Camera camera, double nowMs, boolean ownInHand) {
        boards.removeIf(board -> {
            boolean done = board.done(nowMs);
            if (done) board.close();
            return done;
        });
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m = pose.last().pose();
        for (KnifeBoard board : boards) {
            if (!(ownInHand && board.own)) board.draw(m, buffers, camera.getPosition(), new Matrix3f(), right, up, nowMs);
        }
        for (KnifeBoard board : boards) {
            if (board.canvas != null) buffers.endBatch(board.canvas.type());
        }
    }

    /**
     * Draws the local player's boards in the hand pass, in camera space spread by
     * {@code fovScale} so each lands on the same pixels as its target.
     */
    static void renderHand(List<? extends KnifeBoard> boards, PoseStack pose, MultiBufferSource buffers,
            Camera camera, double nowMs, float fovScale) {
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f back = new Vector3f(camera.getLookVector()).negate();
        Matrix3f toCamera = new Matrix3f(right.x, up.x, back.x, right.y, up.y, back.y, right.z, up.z, back.z);
        pose.pushPose();
        pose.scale(fovScale, fovScale, 1);
        Matrix4f m = pose.last().pose();
        Vector3f x = new Vector3f(1, 0, 0), y = new Vector3f(0, 1, 0);
        for (KnifeBoard board : boards) {
            if (board.own && !board.done(nowMs)) board.draw(m, buffers, camera.getPosition(), toCamera, x, y, nowMs);
        }
        pose.popPose();
    }

    private void draw(Matrix4f m, MultiBufferSource buffers, Vec3 eye, Matrix3f map, Vector3f right, Vector3f up,
            double nowMs) {
        float age = (float) (nowMs - start);
        Vec3 origin = origin();
        if (age < 0 || origin == null) return;
        if (canvas == null) canvas = PixelCanvas.obtain(SIZE, SIZE);
        int frame = (int) Math.floor(age / 20) * 20;
        if (frame != canvas.frame) {
            Vector3f onScreen = new Vector3f(cut()).mul(map);
            double cx = onScreen.dot(right), cy = onScreen.dot(up), len = Math.hypot(cx, cy);
            if (len < 1.0E-4) {
                cx = -0.8;
                cy = -0.6;
            } else {
                cx /= len;
                cy /= len;
            }
            canvas.frame = frame;
            GRID.clear();
            paint(GRID, frame, cx, cy);
            canvas.upload(GRID, palette());
        }
        Vector3f at = new Vector3f((float) (origin.x - eye.x), (float) (origin.y - eye.y), (float) (origin.z - eye.z))
                .mul(map);
        light(buffers, m, at, right, up, age);
        canvas.billboard(buffers, m, at, right, up, scale());
    }

    /** The board's colours, index for index. */
    int[] palette() {
        return PAL;
    }

    /** Soft light drawn under the board, at its centre {@code at}; none by default. */
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {}

    static double x(double v) {
        return C + v;
    }

    static double y(double v) {
        return C - v;
    }
}
