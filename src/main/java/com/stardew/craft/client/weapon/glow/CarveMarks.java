package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelGrid.lump;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The marks the carving thrust cuts into its target, on the same board and palette as the hit:
 * each base strike carves a slant, side by side as "///", and the bonus strike draws a bar left
 * to right through them. A mark is a bright core with a highlight above and a navy shadow below,
 * so it reads as cut in; it is white as it is cut, cools to ice after 0.2 s and a glint walks
 * along it. One second after the last mark the set shakes, crumbles in lumps and drops its chips.
 * The set follows the target as it moves.
 *
 * <p>Mirrors {@code paintCarveMarks} in {@code build/work/weapon-vfx-craft/preview/knife_paint.js}.
 */
public final class CarveMarks extends KnifeBoard {
    private static final List<CarveMarks> ACTIVE = new ArrayList<>();
    private static final int MAX = 8;
    /** A set takes new marks for this long after its last one. */
    private static final double JOIN_MS = 700;

    private record Mark(double at, boolean bar, int i) {}

    private final int casterId, targetId, seed;
    private final Vec3 offset;
    private Vec3 lastOrigin;
    private final List<Mark> marks = new ArrayList<>();

    private CarveMarks(double start, boolean own, int casterId, int targetId, Vec3 point, int seed) {
        super(start, own);
        this.casterId = casterId;
        this.targetId = targetId;
        this.seed = seed;
        lastOrigin = point;
        Entity target = target();
        offset = target == null ? Vec3.ZERO : point.subtract(target.position());
    }

    /**
     * A strike of {@code casterId}'s thrust carved {@code targetId} at {@code atMs}: a slant
     * for a base strike, the bar for the bonus.
     */
    public static void carve(int casterId, int targetId, Vec3 point, double atMs, boolean bar, boolean own) {
        CarveMarks set = null;
        for (CarveMarks candidate : ACTIVE) {
            if (candidate.casterId == casterId && candidate.targetId == targetId
                    && atMs - candidate.lastAt() < JOIN_MS && !candidate.hasBar()
                    && (bar || candidate.slants() < 3)) {
                set = candidate;
            }
        }
        if (set == null) {
            if (ACTIVE.size() >= MAX) ACTIVE.remove(0).close();
            set = new CarveMarks(atMs, own, casterId, targetId, point, 3);
            ACTIVE.add(set);
        }
        set.marks.add(new Mark(atMs, bar, bar ? 3 : set.slants()));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
    }

    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs,
            float fovScale) {
        KnifeBoard.renderHand(ACTIVE, pose, buffers, camera, nowMs, fovScale);
    }

    private double lastAt() {
        double last = start;
        for (Mark mark : marks) last = Math.max(last, mark.at());
        return last;
    }

    private boolean hasBar() {
        for (Mark mark : marks) if (mark.bar()) return true;
        return false;
    }

    private int slants() {
        int n = 0;
        for (Mark mark : marks) if (!mark.bar()) n++;
        return n;
    }

    @Nullable
    private Entity target() {
        var level = Minecraft.getInstance().level;
        return level == null ? null : level.getEntity(targetId);
    }

    @Override
    Vec3 origin() {
        Entity target = target();
        if (target != null && target.isAlive()) {
            float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
            lastOrigin = target.getPosition(partial).add(offset);
        }
        return lastOrigin;
    }

    @Override
    Vector3f cut() {
        return new Vector3f(1, 0, 0);
    }

    @Override
    boolean done(double nowMs) {
        return nowMs - (lastAt() + 1000) > 1.4 * 300 + 20;
    }

    @Override
    float lifeMs() {
        return Float.MAX_VALUE;
    }

    /** {@code t}: ms since the first mark; mark times are relative to it too. */
    @Override
    void paint(PixelGrid g, int t, double ux, double uy) {
        if (marks.isEmpty()) return;
        double endAt = lastAt() - start + 1000, d = (t - endAt) / 300;
        if (d > 1.4) return;
        for (Mark mark : marks) {
            double a = t - (mark.at() - start);
            if (a < 0) continue;
            int sd = seed * 7 + mark.i();
            boolean bar = mark.bar();
            // Shakes for 0.15 s before it breaks, a new offset every 40 ms.
            int shake = d > -0.5 ? (int) Math.round((h32(sd, (int) Math.floor(t / 40.0), 1) - 0.5) * 2.4) : 0;
            int shy = d > -0.5 ? (int) Math.round((h32(sd, (int) Math.floor(t / 40.0), 2) - 0.5) * 1.6) : 0;
            double x0, y0, x1, y1;
            int thick;
            if (bar) {
                x0 = -16;
                y0 = 0;
                x1 = 16;
                y1 = -1;
                thick = 2;
            } else {
                double mx = (mark.i() - 1) * 7;
                x0 = mx - 4;
                y0 = -7;
                x1 = mx + 4;
                y1 = 7;
                thick = 1;
            }
            // Cut in: the bar left to right, a slant top down.
            double draw = clamp(a / (bar ? 40 : 30));
            int core = a < 40 ? 0 : a < 200 ? 1 : 3, light = a < 200 ? 0 : 2;
            // A glint walks along the mark, one pass every 700 ms.
            double run = a > 200 ? ((a - 200) / 700 + mark.i() * 0.31) % 1 : -1;
            Plot plot = (f, ox, oy, c) -> {
                double q = bar ? f : 1 - f;
                if (q > draw) return;
                double px = cx(x0 + (x1 - x0) * f + ox + shake), py = cy(y0 + (y1 - y0) * f + oy + shy);
                if (d > 0 && !lump(px, py, sd + 40, 1 - d * 1.15)) return;
                int cc = c;
                if (run >= 0 && c <= 3 && Math.abs(f - run) < 0.06) cc = 0;
                else if (run >= 0 && c <= 3 && Math.abs(f - run) < 0.12) cc = Math.min(cc, 1);
                if (q > draw - 0.12 && a < 40) cc = 0;
                g.set(px, py, cc);
            };
            int n = (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 2);
            for (int s = 0; s <= n; s++) {
                double f = (double) s / n;
                int th = bar && Math.abs(f - 0.5) > 0.36 ? 1 : thick;
                for (int k = 0; k < th; k++) plot.at(f, 0, -k, core);
                if (bar) {
                    plot.at(f, 0, 1, light);
                    plot.at(f, 0, -th, 7);
                } else {
                    plot.at(f, -1, 0, light);
                    plot.at(f, 1, 0, 7);
                    plot.at(f, 1, -1, 7);
                }
            }
            // The star as it is cut; the bar flashes a large one at its centre.
            double sa = a - (bar ? 10 : 0), sl = bar ? 130 : 70;
            if (sa >= 0 && sa < sl) {
                double q = sa / sl;
                int arm = (int) Math.max(1, Math.round((bar ? 7 : 3) * Math.sin(Math.PI * Math.min(1, 0.2 + q * 0.8))));
                double sx = bar ? cx(0) : cx((x0 + x1) / 2), sy = cy(0);
                g.set(sx, sy, 0);
                for (int k = 1; k <= arm; k++) {
                    int c = k <= arm / 2.0 ? 1 : 3;
                    g.set(sx + k, sy, c);
                    g.set(sx - k, sy, c);
                    g.set(sx, sy + k, c);
                    g.set(sx, sy - k, c);
                }
                if (arm >= 3) {
                    g.set(sx + 1, sy + 1, 2);
                    g.set(sx - 1, sy + 1, 2);
                    g.set(sx + 1, sy - 1, 2);
                    g.set(sx - 1, sy - 1, 2);
                }
            }
            // Chips drop off the mark as it crumbles.
            if (d > 0) {
                for (int j = 0; j < (bar ? 7 : 4); j++) {
                    double f = h32(sd, j, 9), dt = (t - endAt) - h32(sd, j, 10) * 150;
                    if (dt < 0 || dt > 380) continue;
                    double fall = 0.5 * 120 * Math.pow(dt / 1000, 2) * 16;
                    double px = x0 + (x1 - x0) * f + (h32(sd, j, 11) - 0.5) * 2, py = y0 + (y1 - y0) * f - fall / 16 * 6;
                    g.set(cx(px), cy(py), dt < 200 ? 8 : 9);
                }
            }
        }
    }

    private interface Plot {
        void at(double f, double ox, double oy, int c);
    }

    private static double cx(double v) {
        return C + v;
    }

    private static double cy(double v) {
        return C - v - 1;
    }
}
