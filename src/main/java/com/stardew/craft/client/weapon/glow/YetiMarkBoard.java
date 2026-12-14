package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.YetiMarkClientState;
import com.stardew.craft.client.weapon.firstperson.YetiPixels;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The yeti tooth's frost mark: a jaw of ice teeth that bites shut on the target, glints while it
 * holds, and shatters when it runs out or is spent. It sits on the target's surface toward the
 * camera, so the target's own body never hides it. The server decides the mark; this only shows
 * {@link YetiMarkClientState}.
 *
 * <p>Mirrors {@code paintFrostMark} and {@code frostMarkGlow} in
 * {@code build/work/weapon-vfx-craft/preview/yeti_paint.js}.
 */
public final class YetiMarkBoard extends KnifeBoard {
    /** The shatter at the end. */
    private static final int SHATTER = 350;
    private static final Map<Integer, YetiMarkBoard> BOARDS = new HashMap<>();
    @Nullable private static ClientLevel activeLevel;

    private final int seed;
    private double life;
    private boolean spent;
    @Nullable private Vec3 origin;

    private YetiMarkBoard(double start, int seed, double life) {
        super(start, false);
        this.seed = seed;
        this.life = life;
    }

    /** Draws every mark in the world pass. */
    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            ClientLevel level, double nowMs, float partial) {
        if (activeLevel != level) clear();
        activeLevel = level;
        long tick = level.getGameTime();
        Vec3 eye = camera.getPosition();
        for (int id : YetiMarkClientState.markedEntityIds()) {
            if (!YetiMarkClientState.isMarked(id, tick) || BOARDS.containsKey(id)) continue;
            BOARDS.put(id, new YetiMarkBoard(nowMs, id * 7 + 5, Long.MAX_VALUE));
        }
        BOARDS.entrySet().removeIf(entry -> {
            YetiMarkBoard board = entry.getValue();
            double age = nowMs - board.start;
            long end = YetiMarkClientState.endTick(entry.getKey());
            if (!board.spent) {
                if (end > tick) {
                    board.life = age + (end - tick - partial) * 50.0;
                } else {
                    board.spent = true;
                    board.life = Math.min(board.life, age + SHATTER);
                }
            }
            board.origin = level.getEntity(entry.getKey()) instanceof LivingEntity target && target.isAlive()
                    && target.distanceToSqr(eye) < 32 * 32 ? surface(target, eye, partial) : null;
            boolean gone = board.origin == null || board.done(nowMs);
            if (gone) board.close();
            return gone;
        });
        if (BOARDS.isEmpty()) return;
        KnifeBoard.renderWorld(new java.util.ArrayList<>(BOARDS.values()), pose, buffers, camera, nowMs, false);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    public static void clear() {
        BOARDS.values().forEach(KnifeBoard::close);
        BOARDS.clear();
    }

    /** The point of the target's box nearest the camera along the line to its centre, a hair outside. */
    private static Vec3 surface(LivingEntity target, Vec3 eye, float partial) {
        var bounds = target.getBoundingBox().move(target.getPosition(partial).subtract(target.position()));
        Vec3 center = bounds.getCenter();
        return bounds.clip(eye, center).orElse(center).add(eye.subtract(center).normalize().scale(0.04));
    }

    @Override
    @Nullable
    Vec3 origin() {
        return origin;
    }

    @Override
    Vector3f cut() {
        return new Vector3f(1, 0, 0);
    }

    @Override
    float lifeMs() {
        return (float) Math.min(life, Float.MAX_VALUE);
    }

    /** Drawn a size up, so the bite reads on the target. */
    @Override
    float scale() {
        return 1.35f;
    }

    @Override
    int[] palette() {
        return YetiPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        if (age > life) return;
        float fade = 1 - (float) clamp((age - (life - SHATTER)) / SHATTER);
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        SoftFx.billboard(out, m, at, right, up, 0.95f, 0, 0x2CB4FF, (0.36f + 0.1f * (float) Math.sin(age / 160)) * fade);
        if (age < 140) SoftFx.billboard(out, m, at, right, up, 0.6f, 0, 0xF0FCFF, 0.85f * (1 - age / 140));
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        YetiPixels.mark(g, t, (int) Math.min(life, Integer.MAX_VALUE), seed);
    }
}
