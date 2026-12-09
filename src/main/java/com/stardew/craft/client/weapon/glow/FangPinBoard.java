package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.YetiFreezeClientState;
import com.stardew.craft.client.weapon.firstperson.ShivPixels;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dragontooth shiv's fang pin: while its stab holds a target, a curved bone-white fang sits
 * driven in from the upper right (sliding in over 60 ms), five short purple cracks round the entry
 * pulse, a white glint runs down its back every 700 ms and three purple wisps rise from the wound
 * in turn. In the last 300 ms of the hold it breaks in two places and the pieces fall and darken.
 * It sits on the target's surface toward the camera. The server decides the hold; this only shows
 * the dragon freezes of {@link YetiFreezeClientState}.
 *
 * <p>Mirrors {@code paintFangPin} and {@code fangPinGlow} in
 * {@code build/work/weapon-vfx-craft/preview/shiv_paint.js}.
 */
public final class FangPinBoard extends KnifeBoard {
    /** The break at the end. */
    private static final int BREAK = 300;
    /** Where the fang points, x right and y up: down and to the left. */
    private static final double DX = -0.7071, DY = -0.7071;
    private static final Map<Integer, FangPinBoard> BOARDS = new HashMap<>();
    @Nullable private static ClientLevel activeLevel;

    private final int seed;
    private final long freezeStart;
    private double life = Double.MAX_VALUE;
    private boolean ended;
    @Nullable private Vec3 origin;

    private FangPinBoard(double start, long freezeStart) {
        super(start, false);
        this.seed = 3;
        this.freezeStart = freezeStart;
    }

    /** Draws every pin in the world pass. */
    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            ClientLevel level, double nowMs, float partial) {
        if (activeLevel != level) clear();
        activeLevel = level;
        long tick = level.getGameTime();
        Vec3 eye = camera.getPosition();
        var all = YetiFreezeClientState.all();
        for (var entry : all.entrySet()) {
            int id = entry.getKey();
            var freeze = entry.getValue();
            FangPinBoard board = BOARDS.get(id);
            if (board != null && board.freezeStart != freeze.start()) {
                board.close();
                BOARDS.remove(id);
                board = null;
            }
            if (board == null && YetiFreezeClientState.isDragon(id) && tick < freeze.end())
                BOARDS.put(id, new FangPinBoard(nowMs, freeze.start()));
        }
        BOARDS.entrySet().removeIf(entry -> {
            FangPinBoard board = entry.getValue();
            double age = nowMs - board.start;
            var freeze = all.get(entry.getKey());
            if (!board.ended) {
                if (freeze != null && freeze.end() > tick) {
                    board.life = age + Math.max(BREAK, (freeze.end() - tick - partial) * 50.0);
                } else {
                    board.ended = true;
                    board.life = Math.min(board.life, age + BREAK);
                }
            }
            board.origin = level.getEntity(entry.getKey()) instanceof LivingEntity target && target.isAlive()
                    && !target.isInvisible() && target.getType() != EntityType.WARDEN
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

    /** Drawn a size up, so the fang reads on the target. */
    @Override
    float scale() {
        return 1.35f;
    }

    @Override
    int[] palette() {
        return ShivPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        if (age > life) return;
        float fade = 1 - (float) clamp((age - (life - BREAK)) / BREAK);
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        SoftFx.billboard(out, m, at, right, up, 0.75f * 1.35f, 0, 0xB070F0, (0.26f + 0.08f * (float) Math.sin(age / 140)) * fade);
        if (age < 120) SoftFx.billboard(out, m, at, right, up, 0.45f * 1.35f, 0, 0xFFF0F6, 0.7f * (1 - age / 120));
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        paint(g, t, (int) Math.min(life, Integer.MAX_VALUE), seed);
    }

    private static double easeOut(double q) {
        return 1 - Math.pow(1 - q, 3);
    }

    /** The fang from {@code from} to {@code to} texels along it (0 is the point, at the entry, 20 the root). */
    private static void fang(PixelGrid g, double ox, double oy, double from, double to, int shade) {
        double len = 20;
        for (int y = -16; y <= 22; y++) {
            for (int x = -16; x <= 22; x++) {
                double px = x + 0.5 - ox, py = y + 0.5 - oy, u = -(px * DX + py * DY), v = -px * DY + py * DX;
                if (u < from || u > to || u < 0 || u > len) continue;
                double f = u / len, bend = f * f * 5, vv = v - bend, hw = 0.5 + Math.sqrt(f) * 3.2 - (f > 0.9 ? (f - 0.9) * 20 : 0);
                if (hw <= 0 || Math.abs(vv) > hw) continue;
                int c = vv > hw - 1 ? 0 : vv > 0 ? 1 : Math.abs(vv) < 0.6 ? 2 : vv < -hw + 1 ? 7 : 4;
                if (f < 0.12) c = Math.min(c, 1);
                g.set(x(x), y(y) - 1, Math.min(8, c + shade));
            }
        }
    }

    /** Frame {@code age} ms into a hold of {@code life} ms. */
    static void paint(PixelGrid g, int age, int life, int seed) {
        int t = (int) Math.floor(age / 20.0) * 20;
        if (t < 0 || t >= life) return;
        double end = clamp((t - (life - 300)) / 300.0), slide = t < 60 ? (1 - easeOut(t / 60.0)) * 8 : 0;
        // Cracks round the entry
        if (end < 0.6) {
            for (int i = 0; i < 5; i++) {
                double a = i / 5.0 * 6.2832 + h32(i, seed, 81) * 0.8;
                double len = (5 + 4 * h32(i, seed, 82)) * Math.min(1, t / 60.0) * (1 - end * 1.6);
                int pulse = (t + i * 90) / 240 % 2;
                double x0 = 0, y0 = 0;
                for (int s = 1; s <= len; s++) {
                    double th = a + (h32(i, s, seed) - 0.5) * 0.5, x1 = x0 + Math.cos(th), y1 = y0 + Math.sin(th);
                    ShivPixels.set(g, x(Math.round(x1)), y(Math.round(y1)) - 1,
                            s < 2 ? 1 : Math.min(8, (pulse != 0 ? 3 : 5) + s / len * 2 + end * 3));
                    x0 = x1;
                    y0 = y1;
                }
            }
        }
        // The fang
        double ox = -DX * slide, oy = -DY * slide;
        if (end <= 0) {
            fang(g, ox, oy, 0, 20, 0);
        } else {
            double[][] brk = {{0, 6, 0}, {7, 13, 1}, {14, 20, 2}};
            for (double[] p : brk) {
                int i = (int) p[2];
                double fall = end * end * (10 + 6 * i), drift = end * (i - 1) * 3;
                if (h32(i, seed, 85) < end * 0.8) continue;
                fang(g, ox + drift, oy - fall, p[0], p[1], (int) Math.round(end * 3));
            }
        }
        // A glint down its back
        if (end <= 0 && t > 120) {
            double gl = ((t - 120) % 700) / 700.0 * 28 - 4;
            if (gl >= 0 && gl <= 18) {
                double f = gl / 20, vv = f * f * 5 + Math.sqrt(f) * 3.2;
                double gx = -DX * gl - DY * vv, gy = -DY * gl + DX * vv;
                g.set(x(Math.round(gx)), y(Math.round(gy)) - 1, 0);
                g.set(x(Math.round(gx - DX)), y(Math.round(gy - DY)) - 1, 0);
            }
        }
        // Wisps rising round the fang from the wound
        for (int j = 0; j < 3; j++) {
            double per = 520, ph = (t + j * per / 3) % per, q = ph / per, spread = end > 0 ? 1 + end * 3 : 1;
            double bx = (j - 1) * 4 * spread, by = -1;
            int n = 6 - (int) Math.floor(q * 4);
            for (int s = 0; s < n; s++) {
                double rise = q * 12 + s;
                long x = Math.round(bx + Math.sin(q * 4 + s * 0.45 + j * 2) * 1.4 * spread), y = Math.round(by + rise);
                if (!(end > 0.6)) ShivPixels.set(g, x(x), y(y) - 1, Math.min(8, (s < 1 ? 2 : s < 3 ? 3 : 5) + q * 2.5 + end * 2));
            }
        }
    }
}
