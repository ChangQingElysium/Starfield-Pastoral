package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.TideMarkClientState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The two skills of Neptune's glaive, timed from the server's events. The tide mark is a ring of
 * wave round each marked target ({@link NeptuneRing}); the anchor flies trailing water links, bites
 * into the ground throwing up a column ({@link NeptuneColumn}) and a tide wall to the edge of the
 * square it strikes ({@link NeptuneWall}), hauls the marked target in on a chain of water and wraps
 * its feet over a small whirlpool while it is rooted ({@link NeptuneChains}).
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/neptune_skill.js}.
 */
public final class NeptuneSkillFx {
    /** How long the thread flies from the tip to the target. */
    static final float FLIGHT = 110;
    /** The root, and how long the anchor stays planted when nobody was hauled in. */
    static final float ROOT = 5000, BARE = 1800;
    private static final float U = 1 / 16f;
    private static final double TAU = Math.PI * 2;
    private static final FxMesh ANCHOR = new FxMesh("neptune_anchor");
    private static final String[] PARTS = {"shank", "eye", "stock", "stockEnd-1", "stockEnd1", "crown", "armL", "armR", "barn0",
            "barn1", "barn2", "barn3", "barn4", "barn5", "barn6", "weed0", "weed1", "weed2"};
    private static final Quaternionf LANDED = new Quaternionf().rotateX(-0.32f).rotateY(0.5f).rotateZ(0.12f);
    private static final NeptuneChains FLYING = new NeptuneChains();

    private static final class Mark {
        final NeptuneRing ring;
        final long end;
        final double start;
        final int caster;
        boolean heard;

        Mark(NeptuneRing ring, long end, double start, int caster) {
            this.ring = ring;
            this.end = end;
            this.start = start;
            this.caster = caster;
        }
    }

    private record Transfer(Vec3 from, Vec3 to, boolean empowered) {}

    private static final class Anchor {
        final Vec3 ground;
        final Vector3f fwd;
        final double land;
        final NeptuneWall wall = new NeptuneWall();
        final NeptuneColumn column = new NeptuneColumn();
        final NeptuneChains chains = new NeptuneChains();
        @Nullable Transfer transfer;
        float end = BARE;
        int clinks;
        boolean emptied;

        Anchor(Vec3 ground, Vector3f fwd, double land) {
            this.ground = ground;
            this.fwd = fwd;
            this.land = land;
        }

        void close() {
            wall.close();
            column.close();
            chains.close();
        }
    }

    private static final Map<Integer, Mark> MARKS = new HashMap<>();
    private static final List<Anchor> ANCHORS = new ArrayList<>();
    private static int markCaster = -1;
    private static double markCastAt = Double.NEGATIVE_INFINITY;

    private NeptuneSkillFx() {}

    private static float cl01(double k) {
        return (float) Math.max(0, Math.min(1, k));
    }

    private static float ease(double k) {
        return (float) (1 - Math.pow(1 - cl01(k), 3));
    }

    public static void clear() {
        MARKS.values().forEach(m -> m.ring.close());
        MARKS.clear();
        ANCHORS.forEach(Anchor::close);
        ANCHORS.clear();
        FLYING.close();
        markCaster = -1;
    }

    /** {@code caster} began the tide mark: the next fresh mark flies from its tip. */
    public static void markCast(int caster, double now) {
        markCaster = caster;
        markCastAt = now;
    }

    /** The anchor bit at {@code ground}, thrown along {@code fwd} (horizontal, unit). */
    public static void anchorLanded(ClientLevel level, Vec3 ground, Vector3f fwd, double now) {
        if (ANCHORS.size() >= 4) com.stardew.craft.port.PortJava.removeFirst(ANCHORS).close();
        ANCHORS.add(new Anchor(ground, fwd, now));
        // The anchor biting, the column, then the wall running out.
        level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.0f, 0.8f, false);
        level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8f, 0.6f, false);
        level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.7f, 0.8f, false);
    }

    /** The marked target was hauled from {@code from} to {@code to}; {@code empowered}: it is rooted. */
    public static void transfer(ClientLevel level, Vec3 from, Vec3 to, boolean empowered, double now) {
        Anchor best = null;
        for (Anchor a : ANCHORS) {
            if (now - a.land < 1000 && (best == null || a.ground.distanceToSqr(to) < best.ground.distanceToSqr(to))) best = a;
        }
        if (best == null) return;
        best.transfer = new Transfer(from, to, empowered);
        if (empowered) best.end = ROOT;
        // The ring on the hauled target becomes the chain.
        for (Iterator<Map.Entry<Integer, Mark>> it = MARKS.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            Entity target = level.getEntity(e.getKey());
            if (target == null || target.position().distanceToSqr(from.x, from.y - target.getBbHeight() / 2, from.z) < 4
                    || target.getBoundingBox().getCenter().distanceToSqr(to) < 4) {
                e.getValue().ring.close();
                it.remove();
            }
        }
        level.playLocalSound(to.x, to.y, to.z, SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.8f, 1.0f, false);
    }

    // ---------------------------------------------------------------- the mark

    /** Draws the tide rings on every marked target. */
    public static void renderMarks(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now, float partial) {
        long tick = level.getGameTime();
        for (int id : TideMarkClientState.markedEntityIds()) {
            long end = TideMarkClientState.endTick(id);
            Mark old = MARKS.get(id);
            if (end < 0 || old != null && Math.abs(old.end - end) <= 2) continue;
            if (old != null) old.ring.close();
            if (!(level.getEntity(id) instanceof LivingEntity target)) continue;
            float w = target.getBbWidth(), h = target.getBbHeight();
            NeptuneRing ring = new NeptuneRing(Math.max(8, w * 8 + 6), Math.max(5, h * 16 * 0.43f));
            boolean fresh = end - tick >= 95;
            // A fresh mark: the thread flies from the tip first. A mark heard late picks up where it is.
            double start = fresh ? now + FLIGHT : end * 50.0 - NeptuneRing.MARK;
            int caster = fresh && now - markCastAt < 1500 ? markCaster : -1;
            MARKS.put(id, new Mark(ring, end, start, caster));
        }
        if (MARKS.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Matrix4f m = pose.last().pose();
        for (Iterator<Map.Entry<Integer, Mark>> it = MARKS.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            Mark mk = e.getValue();
            float a = (float) (now - mk.start);
            if (!(level.getEntity(e.getKey()) instanceof LivingEntity target) || !target.isAlive() || a > NeptuneRing.MARK + 300) {
                mk.ring.close();
                it.remove();
                continue;
            }
            Vec3 feet = target.getPosition(partial);
            if (feet.distanceToSqr(cam) > 40 * 40) continue;
            if (a >= 0 && !mk.heard) {
                mk.heard = true;
                level.playLocalSound(feet.x, feet.y, feet.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.5f, 1.3f, false);
                level.playLocalSound(feet.x, feet.y, feet.z, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 0.7f, 1.1f,
                        false);
            }
            Vector3f o = rel(feet, cam);
            Vector3f chest = rel(feet.add(0, target.getBbHeight() * 0.55, 0), cam);
            Vector3f tip = chest;
            if (a < 0) {
                Entity caster = mk.caster >= 0 ? level.getEntity(mk.caster) : null;
                if (caster == null) continue;
                tip = tipOf(caster, camera, now, partial);
            }
            mk.ring.render(buffers, m, o, a, FLIGHT, tip, chest);
        }
        buffers.endBatch();
    }

    /** Where the glaive's tip is, relative to the eye. */
    private static Vector3f tipOf(Entity caster, Camera camera, double now, float partial) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (caster == mc.player && com.stardew.craft.client.weapon.firstperson.NeptuneGlaiveHands.drawsHand()) {
            Vector3f view = com.stardew.craft.client.weapon.firstperson.NeptuneGlaiveHands.tipView(now);
            if (view != null) return camera.rotation().transform(view);
        }
        Vec3 look = caster.getViewVector(partial), eye = caster.getEyePosition(partial);
        return rel(eye.add(look.scale(1.1)).add(0, -0.35, 0), camera.getPosition());
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    // ---------------------------------------------------------------- the anchor

    /**
     * The anchor in flight, drawn by its entity's renderer at the entity: turning slowly along its
     * path, a few water links trailing it, ever smaller, its tail breaking into drops.
     */
    public static void renderFlying(PoseStack pose, MultiBufferSource buffers, Vec3 motion, float ageMs, boolean trail) {
        Vector3f dir = new Vector3f((float) motion.x, (float) motion.y, (float) motion.z);
        if (dir.lengthSquared() < 1e-6f) return;
        dir.normalize();
        Vector3f fwd = new Vector3f(dir.x, 0, dir.z);
        if (fwd.lengthSquared() < 1e-6f) fwd.set(0, 0, -1);
        fwd.normalize();
        Matrix4f m = pose.last().pose();
        float q = cl01(ageMs / 300);
        drawAnchor(buffers, m, new Vector3f(), fwd, new Quaternionf().rotateX(-0.6f - q * 1.4f).rotateY(0.4f).rotateZ(0.25f));
        if (!trail) return;
        float P7 = 7 * U, back = ageMs / 1000 * 25;
        FLYING.begin();
        VertexConsumer out = NeptuneSheet.cubes(buffers);
        Vector3f p = new Vector3f();
        for (int k = 0; k < 6; k++) {
            float d = (k + 0.9f) * P7;
            if (d > back) break;
            FLYING.link(out, m, new Vector3f(p).fma(-d - 0.2f, dir), dir, k % 2 != 0 ? (float) Math.PI / 2 : 0, 1 - k * 0.07f,
                    cl01((k - 1) / 5.0) * 0.8f, 0, ageMs);
        }
        for (int j = 0; j < 10; j++) {
            float f = (j / 10f + ageMs / 160) % 1;
            Vector3f q2 = new Vector3f(p).fma(-Math.min(back, 6 * P7) - f * 0.35f, dir);
            q2.y -= f * f * 0.35f;
            q2.x += (h32(j, 1) - 0.5f) * 0.12f;
            q2.z += (h32(j, 2) - 0.5f) * 0.12f;
            NeptuneChains.drop(out, m, q2, f < 0.4f ? 1 : f < 0.75f ? 2 : 3, 1);
        }
    }

    /** The anchor model, its pivot mid-shank at {@code pos}, turned {@code rot} in the frame of the throw. */
    private static void drawAnchor(MultiBufferSource buffers, Matrix4f m, Vector3f pos, Vector3f fwd, Quaternionf rot) {
        Vector3f up = new Vector3f(0, 1, 0), right = new Vector3f(fwd).cross(up).normalize(), back = new Vector3f(fwd).negate();
        Matrix4f frame = FxMesh.frame(pos, right, up, back, 1).rotate(rot).translate(0, -14 * U, 0);
        VertexConsumer out = ANCHOR.begin(buffers);
        for (String part : PARTS) ANCHOR.part(out, m, frame, part);
    }

    /** Draws every planted anchor with its column, wall, chains and whirlpool. */
    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now) {
        if (ANCHORS.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        Matrix4f m = pose.last().pose();
        for (Iterator<Anchor> it = ANCHORS.iterator(); it.hasNext();) {
            Anchor an = it.next();
            float age = (float) (now - an.land);
            if (age > Math.max(an.end, NeptuneWall.LINE_END) + 600) {
                an.close();
                it.remove();
                continue;
            }
            if (an.ground.distanceToSqr(cam) > 56 * 56) continue;
            Vector3f g = rel(an.ground, cam);
            sounds(level, an, age);
            // Bitten in, leaning out a little; it sinks once the root ends.
            float sinkK = cl01((age - an.end + 900) / 900.0);
            if (sinkK < 1) {
                Vector3f p = new Vector3f(g).add(0, 11 * U - sinkK * 30 * U - Math.min(1, age / 50) * 2 * U, 0);
                drawAnchor(buffers, m, p, an.fwd, LANDED);
            }
            an.column.render(buffers, m, g, age);
            an.wall.render(buffers, m, g, age);
            Transfer tr = an.transfer;
            if (tr == null) continue;
            an.chains.begin();
            hauling(buffers, m, an, tr, cam, g, age, now);
            if (tr.empowered) {
                Vector3f target = new Vector3f((float) (tr.to.x - cam.x), g.y, (float) (tr.to.z - cam.z));
                if (age > 150 && age < an.end) an.chains.whirl(buffers, m, target, age - 150, cl01((age - (an.end - 1000)) / 1000.0));
                wrap(buffers, m, an, target, age);
            }
        }
        buffers.endBatch();
    }

    /** The chain the hauled target rides in on: it grows from the target, the current rushes down it, then it breaks into drops. */
    private static void hauling(MultiBufferSource buffers, Matrix4f m, Anchor an, Transfer tr, Vec3 cam, Vector3f g, float age,
            double now) {
        Vector3f from = rel(tr.from, cam), to = rel(tr.to, cam), dT = new Vector3f(to).sub(from);
        int n = Math.min(90, (int) Math.floor(dT.length() / (7 * U)));
        VertexConsumer out = NeptuneSheet.cubes(buffers);
        if (age > 120 && age < 760) {
            float grow = cl01((age - 120) / 140.0), head = cl01((age - 260) / 160.0);
            for (int k = 0; k < n; k++) {
                float f = (k + 0.5f) / n;
                if (f > grow) break;
                float flash = age > 260 && age < 450 ? Math.max(0, 1 - Math.abs(f - head) * n / 2.5f) : 0,
                        dk = cl01((age - 440 - f * 180) / 140.0);
                float sag = 0.35f * (1 - head) * 4 * f * (1 - f);
                Vector3f lp = new Vector3f(from).fma(f, dT);
                lp.y -= sag;
                if (dk < 1) an.chains.link(out, m, lp, new Vector3f(dT.x, dT.y - 1.4f * (1 - head) * (1 - 2 * f), dT.z),
                        k % 2 != 0 ? (float) Math.PI / 2 : 0, 0.9f, dk * 0.95f, flash, age);
            }
            if (head > 0 && head < 1) {
                int tq = (int) (age / 20);
                for (int j = 0; j < 12; j++) {
                    Vector3f hp = new Vector3f(from).fma(head - j * 0.012f, dT);
                    hp.x += (h32(j, tq) - 0.5f) * 0.3f;
                    hp.y += (h32(j + 9, tq) - 0.3f) * 0.3f;
                    hp.z += (h32(j + 3, tq) - 0.5f) * 0.3f;
                    NeptuneChains.drop(out, m, hp, j < 4 ? 0 : 1, j < 2 ? 2 : 1);
                }
            }
        }
        NeptuneChains.splash(out, m, new Vector3f(from.x, from.y - 0.45f, from.z), age - 260, 3, 22, 1.6f, 2.6f);
        NeptuneChains.splash(out, m, new Vector3f(g.x, g.y + 0.1f, g.z), age - 420, 4, 26, 2, 3);
    }

    /** Nine links wound up round the rooted feet, turning slowly; over the last second they fall one by one as water. */
    private static void wrap(MultiBufferSource buffers, Matrix4f m, Anchor an, Vector3f target, float age) {
        VertexConsumer out = NeptuneSheet.cubes(buffers);
        for (int k = 0; k < 9; k++) {
            float tin = 200 + k * 30, tout = an.end - 1000 + (8 - k) * 90;
            if (age < tin) continue;
            float dk = cl01((age - tout) / 220.0);
            if (dk >= 1) continue;
            double a = k / 9.0 * 2.3 * TAU + age / 2600.0;
            float R = 7.5f * U, grow = ease((age - tin) / 90.0);
            Vector3f pos = new Vector3f(target.x + (float) Math.cos(a) * R, target.y + (1.5f + k * 1.05f) * U,
                    target.z + (float) Math.sin(a) * R);
            an.chains.link(out, m, pos, new Vector3f((float) -Math.sin(a), 0.2f, (float) Math.cos(a)), k % 2 != 0 ? (float) Math.PI / 2 : 0,
                    0.7f * grow, dk, 0, age);
            if (dk > 0) {
                for (int j = 0; j < 3; j++) {
                    Vector3f q2 = new Vector3f(pos);
                    q2.y -= dk * dk * 0.25f + j * 0.03f;
                    q2.x += (h32(k, j) - 0.5f) * 0.1f;
                    if (q2.y > target.y) NeptuneChains.drop(out, m, q2, 2 + (dk > 0.5f ? 1 : 0), 1);
                }
            }
        }
    }

    private static void sounds(ClientLevel level, Anchor an, float age) {
        Vec3 p = an.ground;
        Transfer tr = an.transfer;
        // The chain creaking on the rooted feet; the water let go at the end.
        if (tr != null && tr.empowered) {
            int clinks = (int) Math.floor((age - 300) / 1100);
            if (age > 300 && age < an.end - 1000 && clinks >= an.clinks) {
                an.clinks = clinks + 1;
                level.playLocalSound(tr.to.x, tr.to.y, tr.to.z, SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.6f, 0.8f, false);
            }
        }
        if (!an.emptied && age > an.end - 1000) {
            an.emptied = true;
            Vec3 at = tr != null && tr.empowered ? tr.to : p;
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.6f, 0.9f, false);
        }
    }
}
