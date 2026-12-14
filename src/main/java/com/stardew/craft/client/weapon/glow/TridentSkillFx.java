package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.BrokenTridentCatchClientState;
import com.stardew.craft.client.weapon.firstperson.BrokenTridentHands;
import com.stardew.craft.client.weapon.firstperson.TridentPixels;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The broken trident's two skills, drawn in the world. The only model is a small fish
 * ({@code effect_mesh/trident_fish}); everything else is pixels, each a 1/16-block cube in the
 * trails' palette, the same grain as Neptune's drops.
 *
 * <p>Fish catch: when the server opens the catch (it tells only the caster), a fish leaps out of the
 * stab with a flip, arcs back and lands on the broken tine, then swims a flat loop round the head
 * while the catch lasts, flicking a drop now and then; in its last second it melts tail first into
 * drops. Drops hang on the three tine points at the ready and are flung off by the first stab; the
 * slowed target drips. Tide reel: with a catch the fish darts into the target first; a water line
 * snaps taut from the broken tine to the target with a bead running back along it, then breaks from
 * the middle into drops; the hauled target drags three tine streaks over the ground that dry from the
 * far end. A target that resists control snaps the line in the middle and both halves spring back.
 *
 * <p>Presentation only. Mirrors {@code build/work/weapon-vfx-craft/preview/trident_skill.js}; see
 * {@code 建模试作/_Claude建模工作区/作品/残破三叉戟技能/设计.md}.
 */
public final class TridentSkillFx {
    private static final float PX = 1 / 16f, GRAV = 10, TAU = (float) (Math.PI * 2);
    private static final float LEAP = 80, BACK = 300, FADE = 1000, DART = 60, SLOW = 5000;
    private static final FxMesh FISH = new FxMesh("trident_fish");
    private static final Vector3f FISH_CENTRE = new Vector3f(0, 0.125f, 0);

    /** A falling drop: from {@code p0} with {@code v} blocks/s; lands on {@code floor} and leaves a small print. */
    private record Drop(Vec3 p0, Vector3f v, double born, float life, int c0, double floor, boolean print) {}

    private static final List<Drop> DROPS = new ArrayList<>();

    /** A target soaked by the catch's or the empowered reel's slow: it drips. */
    private record Wet(int entity, double start, float life, int seed) {}

    private static final List<Wet> WET = new ArrayList<>();

    private static final class Fish {
        final Vec3 hit;
        final double start;
        double fadeStart = -1, dartStart = -1;
        @Nullable Vec3 dartFrom, dartTo;
        double lastFlight, lastSwim;
        boolean landed;
        int bursts;

        Fish(Vec3 hit, double start) {
            this.hit = hit;
            this.start = start;
        }
    }

    @Nullable private static Fish fish;

    private static final class Reel {
        final int caster, target;
        final double start;
        final boolean own;
        final Vec3 ground;
        @Nullable Vec3 groundEnd;
        boolean pulled, empowered, sounded, snapped;

        Reel(int caster, int target, double start, boolean own, Vec3 ground) {
            this.caster = caster;
            this.target = target;
            this.start = start;
            this.own = own;
            this.ground = ground;
        }
    }

    private static final List<Reel> REELS = new ArrayList<>();
    @Nullable private static Vec3 lastStab;
    private static int lastStabTarget = -1;
    private static double lastStabAt = Double.NEGATIVE_INFINITY, readyAt = Double.NEGATIVE_INFINITY;
    private static boolean readyFlung = true;
    @Nullable private static Vec3 pendingPullFrom;
    private static double pendingPullAt = Double.NEGATIVE_INFINITY;
    private static boolean pendingEmpowered;
    private static int pendingPullCaster = -1;
    private static double catchSeenAt = Double.NEGATIVE_INFINITY;
    /** A fish already came out of this catch: once it darts off or melts it does not come back. */
    private static boolean caught;

    private TridentSkillFx() {}

    private static float cl01(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    private static float ease(double k) {
        return 1 - (float) Math.pow(1 - cl01(k), 3);
    }

    private static float inout(double k) {
        float q = cl01(k);
        return q * q * (3 - 2 * q);
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    private static Vec3 abs(Vector3f r, Vec3 cam) {
        return new Vec3(cam.x + r.x, cam.y + r.y, cam.z + r.z);
    }

    // ---------------------------------------------------------------- events

    /** The local player readied the fish catch: drops gather on the three tine points. */
    public static void ready(double now) {
        readyAt = now;
        readyFlung = false;
    }

    /** A stab of the fish catch landed on {@code target}. */
    public static void stab(Entity target, Vec3 point, double at) {
        lastStab = point;
        lastStabTarget = target.getId();
        lastStabAt = at;
        // While a catch is on, every stab slows and soaks its target.
        Player player = Minecraft.getInstance().player;
        if (player != null && fish != null && BrokenTridentCatchClientState.isActive(player)) wet(target.getId(), at);
    }

    /** The local player began the tide reel: a fish on the fork darts into the target first. */
    public static void reelCast(double now) {
        Fish f = fish;
        if (f == null || f.dartStart >= 0 || f.fadeStart >= 0 && now - f.fadeStart > 600) return;
        var mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;
        Vec3 to = mc.hitResult instanceof EntityHitResult eh ? eh.getEntity().getBoundingBox().getCenter()
                : player.getEyePosition().add(player.getLookAngle().scale(2.5));
        f.dartStart = now;
        f.dartTo = to;
    }

    /** The reel's hook landed on {@code target}. */
    public static void reelHit(int caster, Entity target, double at, boolean own) {
        if (REELS.size() >= 8) com.stardew.craft.port.PortJava.removeFirst(REELS);
        Reel r = new Reel(caster, target.getId(), at, own, target.position());
        if (pendingPullFrom != null && pendingPullCaster == caster && at - pendingPullAt < 400) {
            r.pulled = true;
            r.empowered = pendingEmpowered;
            pendingPullFrom = null;
            pendingPullCaster = -1;
        }
        REELS.add(r);
        if (r.empowered) wet(target.getId(), at);
    }

    /**
     * The server pulled the target of {@code caster}'s reel from {@code from}. Everyone near either end
     * hears of it, some twice (once per end); a reel already pulled ignores the repeat.
     */
    public static void reelPull(int caster, Vec3 from, boolean empowered, double now) {
        for (Reel r : REELS) {
            if (r.caster != caster || now - r.start > 400) continue;
            if (r.pulled) return;
            r.pulled = true;
            r.empowered = empowered;
            if (empowered) wet(r.target, r.start);
            return;
        }
        if (pendingPullCaster == caster && now - pendingPullAt < 400) return;
        pendingPullCaster = caster;
        pendingPullFrom = from;
        pendingPullAt = now;
        pendingEmpowered = empowered;
    }

    private static void wet(int entity, double start) {
        WET.removeIf(w -> w.entity == entity);
        WET.add(new Wet(entity, start, SLOW, entity * 7 + 3));
    }

    public static void clear() {
        DROPS.clear();
        WET.clear();
        FED.clear();
        FED_AT.clear();
        REELS.clear();
        fish = null;
        caught = false;
        catchSeenAt = Double.NEGATIVE_INFINITY;
        lastStab = null;
        lastStabTarget = -1;
        readyFlung = true;
        pendingPullFrom = null;
    }

    private static void drop(Vec3 p0, Vector3f v, double born, float life, int c0, double floor, boolean print) {
        if (DROPS.size() >= 400) com.stardew.craft.port.PortJava.removeFirst(DROPS);
        DROPS.add(new Drop(p0, v, born, life, c0, floor, print));
    }

    // ---------------------------------------------------------------- where the fork is

    /** The tine points as last drawn by the third-person blade, per caster, and when. */
    private static final java.util.Map<Integer, Vec3[]> FED = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Double> FED_AT = new java.util.HashMap<>();

    /** The third-person blade drew the trident of {@code entity} with its tines at {@code tines}. */
    public static void feedTines(int entity, Vec3[] tines, double now) {
        FED.put(entity, tines);
        FED_AT.put(entity, now);
    }

    /**
     * Tine {@code i} relative to the camera: as drawn in first person; else as the third-person blade
     * last drew it; else where a trident held at rest sits, by the caster's right hand.
     */
    private static Vector3f tine(int i, @Nullable Entity caster, Camera camera, double now, float partial) {
        var mc = Minecraft.getInstance();
        if (caster == mc.player && BrokenTridentHands.drawsHand()) {
            Vector3f view = BrokenTridentHands.tineView(i, now);
            if (view != null) return camera.rotation().transform(view);
        }
        if (caster == null) return new Vector3f();
        Double fedAt = FED_AT.get(caster.getId());
        if (fedAt != null && now - fedAt < 60) return rel(FED.get(caster.getId())[i], camera.getPosition());
        float yaw = caster instanceof net.minecraft.world.entity.LivingEntity le
                ? net.minecraft.util.Mth.rotLerp(partial, le.yBodyRotO, le.yBodyRot) : caster.getViewYRot(partial);
        double r = Math.toRadians(yaw);
        Vec3 fwd = new Vec3(-Math.sin(r), 0, Math.cos(r)), right = new Vec3(-Math.cos(r), 0, -Math.sin(r));
        boolean left = caster instanceof Player p && p.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
        double side = (left ? -1 : 1) * 0.36 + (i - 1) * 0.06;
        Vec3 p = caster.getPosition(partial).add(fwd.scale(0.55)).add(right.scale(side))
                .add(0, (caster.isCrouching() ? 0.7 : 0.85) + 0.04 * (1 - Math.abs(i - 1)), 0);
        return rel(p, camera.getPosition());
    }

    private static Vector3f head(@Nullable Entity caster, Camera camera, double now, float partial) {
        return tine(1, caster, camera, now, partial).add(0, 0.03f, 0);
    }

    // ---------------------------------------------------------------- drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now, float partial) {
        var mc = Minecraft.getInstance();
        Player player = mc.player;
        Vec3 cam = camera.getPosition();
        Matrix4f m = pose.last().pose();
        if (player != null) updateFish(level, player, camera, now, partial);
        // The fish first: its own texture; the cubes after, fetched fresh (one batch per render type).
        if (fish != null && player != null) drawFish(buffers, m, camera, player, now, partial);
        VertexConsumer out = NeptuneSheet.cubes(buffers);
        if (player != null && now - readyAt < 60 && !readyFlung) {
            // Drops gathering on the three tine points, flung off by the first stab
            float age = (float) (now - readyAt);
            if (age > 10) for (int i = 0; i < 3; i++) {
                Vector3f p = tine(i, player, camera, now, partial).add(0, -PX, 0);
                px(out, m, p, age < 30 ? 2 : 1, 1);
            }
        }
        if (player != null && !readyFlung && now - readyAt >= 50) {
            readyFlung = true;
            for (int i = 0; i < 3; i++) {
                Vector3f p = tine(i, player, camera, now, partial).add(0, -PX, 0);
                Vector3f fwd = camera.rotation().transform(new Vector3f((i - 1) * 0.4f, 0.5f, -0.6f));
                drop(abs(p, cam), fwd, now, 380, 1, player.getY(), false);
            }
        }
        drawReels(out, m, level, camera, now, partial);
        drawWet(level, now);
        drawDrops(out, m, cam, now);
        buffers.endBatch();
    }

    private static void px(VertexConsumer out, Matrix4f m, Vector3f p, int ci, float sy) {
        NeptuneSheet.cube(out, m, p.x, p.y, p.z, PX, PX * sy, PX, TridentPixels.PAL[Math.max(0, Math.min(8, ci))]);
    }

    private static void drawDrops(VertexConsumer out, Matrix4f m, Vec3 cam, double now) {
        for (Iterator<Drop> it = DROPS.iterator(); it.hasNext();) {
            Drop d = it.next();
            double ms = now - d.born;
            if (ms < 0) continue;
            float s = (float) (ms / 1000);
            double y = d.p0.y + d.v.y * s - GRAV * s * s;
            if (y < d.floor) {
                // Landed: a small wet print for 220 ms, then gone
                if (!d.print) {
                    it.remove();
                    continue;
                }
                double fall = landTime(d);
                double pm = ms - fall;
                if (pm > 220) {
                    it.remove();
                    continue;
                }
                int ci = pm < 80 ? 2 : pm < 160 ? 3 : 4;
                float sx = (float) (fall / 1000);
                Vector3f c = rel(new Vec3(d.p0.x + d.v.x * sx, d.floor + PX * 0.3, d.p0.z + d.v.z * sx), cam);
                px(out, m, c, ci, 0.3f);
                if (pm > 30) {
                    px(out, m, new Vector3f(c).add(-PX, 0, 0), Math.min(5, ci + 1), 0.3f);
                    px(out, m, new Vector3f(c).add(PX, 0, 0), Math.min(5, ci + 1), 0.3f);
                }
                continue;
            }
            if (ms > d.life) {
                it.remove();
                continue;
            }
            float f = (float) (ms / d.life);
            Vector3f p = rel(new Vec3(d.p0.x + d.v.x * s, y, d.p0.z + d.v.z * s), cam);
            px(out, m, p, Math.min(5, d.c0 + (f < 0.3f ? 0 : f < 0.7f ? 1 : 2)), 1);
        }
    }

    private static double landTime(Drop d) {
        // y0 + vy s - g s^2 = floor
        double a = GRAV, b = -d.v.y, c = d.floor - d.p0.y, disc = b * b - 4 * a * c;
        return disc < 0 ? 0 : (-b + Math.sqrt(disc)) / (2 * a) * 1000;
    }

    // ---------------------------------------------------------------- the fish

    private static void updateFish(ClientLevel level, Player player, Camera camera, double now, float partial) {
        boolean active = BrokenTridentCatchClientState.isActive(player);
        Fish f = fish;
        if (f == null) {
            if (!active) {
                catchSeenAt = Double.NEGATIVE_INFINITY;
                caught = false;
                return;
            }
            if (caught) return;
            if (catchSeenAt < 0) catchSeenAt = now;
            boolean fresh = lastStab != null && now - lastStabAt < 600;
            // The catch opens on a stab's hit; its packet may beat the hit's, so wait a moment for it.
            if (!fresh && now - catchSeenAt < 150) return;
            Vec3 hit = fresh ? lastStab : abs(head(player, camera, now, partial), camera.getPosition());
            fish = f = new Fish(hit, fresh ? Math.max(lastStabAt, now - 60) : now);
            caught = true;
            level.playLocalSound(hit.x, hit.y, hit.z, SoundEvents.SALMON_FLOP, SoundSource.PLAYERS, 0.6f, 1.2f, false);
            if (fresh && lastStabTarget >= 0) wet(lastStabTarget, f.start);
            return;
        }
        if (f.dartStart >= 0) {
            if (now - f.dartStart > DART + 20) fish = null;
            return;
        }
        if (active) {
            int remaining = BrokenTridentCatchClientState.getRemainingTicks(player) * 50;
            if (remaining <= FADE && f.fadeStart < 0) f.fadeStart = now - (FADE - remaining);
        } else if (f.fadeStart < 0) {
            f.fadeStart = now;
        }
        if (f.fadeStart >= 0 && now - f.fadeStart > FADE) fish = null;
    }

    private static void drawFish(MultiBufferSource buffers, Matrix4f m, Camera camera, Player player, double now, float partial) {
        Fish f = fish;
        Vec3 cam = camera.getPosition();
        Vector3f hit = rel(f.hit, cam);
        double age = now - f.start;
        if (age < 0) return;
        float land = LEAP + BACK;
        Vector3f head = head(player, camera, now, partial);
        if (f.dartStart >= 0) {
            float q = cl01((now - f.dartStart) / DART);
            if (f.dartFrom == null) f.dartFrom = abs(swimPos(age - land, head), cam);
            Vector3f a = rel(f.dartFrom, cam), b = rel(f.dartTo, cam);
            Vector3f p = new Vector3f(a).lerp(b, ease(q));
            if (q >= 1 && f.bursts < 100) {
                f.bursts = 100;
                for (int j = 0; j < 6; j++) drop(f.dartTo, new Vector3f((h32(j, 2, 2) - 0.5f) * 1.6f, 0.6f + h32(j, 3, 3),
                        (h32(j, 4, 4) - 0.5f) * 0.8f), now, 420, 0, f.dartTo.y - 1.2, false);
                return;
            }
            fishAt(buffers, m, p, new Vector3f(b).sub(a), 0, 0.5f + 0.5f * q, (float) (now - f.dartStart), 12, 1, 0);
            return;
        }
        if (age < land) {
            Vector3f p, d;
            float s, roll = 0;
            if (age < LEAP) {
                float q = (float) (age / LEAP);
                p = new Vector3f(hit).add(0.05f * q, 0.8f * ease(q), 0.02f);
                d = new Vector3f(0.2f, 1 - q * 1.2f, 0.1f);
                s = 1;
                roll = TAU * ease(q);
            } else {
                float q = (float) ((age - LEAP) / BACK);
                Vector3f apex = new Vector3f(hit).add(0.05f, 0.8f, 0.02f);
                Vector3f ctrl = new Vector3f(apex).lerp(head, 0.5f).add(0, 0.55f, 0);
                p = bez(apex, ctrl, head, inout(q));
                d = bez(apex, ctrl, head, inout(Math.min(1, q + 0.03f))).sub(p);
                s = 1 - 0.5f * inout(q);
            }
            fishAt(buffers, m, p, d, roll, s, (float) age, age < LEAP ? 9 : 6, 1, 0);
            // A drop shaken off every 25 ms along the flight
            if (now - f.lastFlight >= 25) {
                f.lastFlight = now;
                int n = (int) (age / 25);
                drop(abs(p, cam), new Vector3f((h32(n, 1, 2) - 0.5f) * 0.5f, 0.2f, (h32(n, 3, 4) - 0.5f) * 0.4f), now, 320,
                        age < LEAP ? 0 : 1, f.hit.y - 1.6, false);
            }
            return;
        }
        if (!f.landed) {
            f.landed = true;
            Vec3 h = abs(head, cam);
            for (int j = 0; j < 3; j++) drop(h, camera.rotation().transform(new Vector3f((j - 1) * 0.5f, 0.9f + 0.2f * j, 0.2f)),
                    now, 360, 0, player.getY(), false);
            var level = Minecraft.getInstance().level;
            if (level != null) {
                level.playLocalSound(h.x, h.y, h.z, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 0.35f, 1.4f, false);
                level.playLocalSound(h.x, h.y, h.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.35f, 2.0f, false);
            }
        }
        double sw = age - land;
        float k = f.fadeStart < 0 ? 0 : cl01((now - f.fadeStart) / FADE);
        if (k >= 1) return;
        float a = (float) (sw / 1400 * TAU);
        Vector3f p = swimPos(sw, head);
        Vector3f d = camera.rotation().transform(new Vector3f((float) -Math.sin(a), (float) Math.cos(a * 2) * 0.2f, (float) Math.cos(a) * 0.7f));
        float scale = k > 0.6f ? 0.5f * (1 - (k - 0.6f) / 0.4f) : 0.5f;
        fishAt(buffers, m, p, d, 0, scale, (float) sw, 2.2f, 0.8f, k > 0.6f ? 2 : k > 0.3f ? 1 : 0);
        // A drop flicked off the tail every 700 ms; the melt drops in four handfuls
        if (k == 0 && now - f.lastSwim >= 700) {
            f.lastSwim = now;
            drop(abs(p, cam), new Vector3f(0, 0.3f, 0), now, 420, 2, player.getY(), false);
        }
        float[][] steps = {{0.3f, 3, 2}, {0.6f, 4, 2}, {0.8f, 4, 1}, {0.95f, 5, 1}};
        for (int i = 0; i < steps.length; i++) {
            if (k < steps[i][0] || (f.bursts & 1 << i) != 0) continue;
            f.bursts |= 1 << i;
            Vec3 at = abs(p, cam);
            for (int j = 0; j < (int) steps[i][1]; j++) drop(at, new Vector3f((h32(j, i * 3, 3) - 0.5f) * 0.9f,
                    0.4f + 0.6f * h32(j, 7, i * 3), (h32(j, 5, 9) - 0.5f) * 0.6f), now + j * 15, 500, (int) steps[i][2], player.getY(), false);
            if (i == 3) {
                var level = Minecraft.getInstance().level;
                if (level != null) level.playLocalSound(at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.15f, 1.6f, false);
            }
        }
    }

    private static Vector3f swimPos(double age, Vector3f head) {
        // A flat loop round the head, in the view's frame so it reads the same however you look
        float a = (float) (age / 1400 * TAU), r = 0.13f;
        Vector3f off = new Vector3f((float) Math.cos(a) * r, 0.04f + (float) Math.sin(a * 2) * 0.025f, (float) Math.sin(a) * r * 0.7f);
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        return cam.rotation().transform(off).add(head);
    }

    private static Vector3f bez(Vector3f a, Vector3f c, Vector3f b, float k) {
        return new Vector3f(a).mul((1 - k) * (1 - k)).add(new Vector3f(c).mul(2 * k * (1 - k))).add(new Vector3f(b).mul(k * k));
    }

    /**
     * The fish at {@code p} heading along {@code dir}, back up, rolled {@code roll}, {@code scale} of
     * full size; tail and fin wag out of phase at {@code rate} Hz. {@code shed}: 1 drops the tail fin, 2
     * the whole tail as it melts.
     */
    private static void fishAt(MultiBufferSource buffers, Matrix4f m, Vector3f p, Vector3f dir, float roll, float scale,
            float ms, float rate, float amp, int shed) {
        if (scale <= 0.01f || dir.lengthSquared() < 1e-8f) return;
        Vector3f f = new Vector3f(dir).normalize();
        Vector3f up0 = Math.abs(f.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f z = new Vector3f(f).cross(up0).normalize(), y = new Vector3f(z).cross(f).normalize();
        if (roll != 0) {
            Quaternionf rq = new Quaternionf().rotateAxis(roll, f);
            rq.transform(y);
            rq.transform(z);
        }
        Matrix4f frame = FxMesh.frame(p, f, y, z, scale);
        float w = ms / 1000 * TAU * rate;
        Quaternionf qt = new Quaternionf().rotateY((float) Math.sin(w) * 0.35f * amp);
        Quaternionf qf = new Quaternionf().rotateY((float) Math.sin(w - 1.3f) * 0.55f * amp);
        Vector3f tailPivot = FISH.pivot("tail"), finPivot = FISH.pivot("fin");
        VertexConsumer out = FISH.begin(buffers);
        FISH.part(out, m, frame, "body", new Vector3f(0, 0.125f, 0).sub(FISH_CENTRE), null, 1, 1, 1);
        if (tailPivot != null && finPivot != null) {
            Vector3f tailAt = new Vector3f(tailPivot).sub(FISH_CENTRE);
            if (shed < 2) FISH.part(out, m, frame, "tail", tailAt, qt, 1, 1, 1);
            if (shed < 1) {
                Vector3f finAt = qt.transform(new Vector3f(finPivot).sub(tailPivot)).add(tailAt);
                FISH.part(out, m, frame, "fin", finAt, new Quaternionf(qt).mul(qf), 1, 1, 1);
            }
        }
        FISH.end(buffers);
    }

    // ---------------------------------------------------------------- the soaked targets

    private static void drawWet(ClientLevel level, double now) {
        for (Iterator<Wet> it = WET.iterator(); it.hasNext();) {
            Wet w = it.next();
            double age = now - w.start;
            if (age > w.life) {
                it.remove();
                continue;
            }
            Entity e = level.getEntity(w.entity);
            if (e == null || !e.isAlive()) {
                it.remove();
                continue;
            }
            int n = (int) (age / 260);
            // One drip per 260 ms, spawned once when its slot comes up
            double slot = w.start + n * 260;
            if (now - slot > 50 || DROPS.stream().anyMatch(d -> d.born == slot && d.print)) continue;
            var bb = e.getBoundingBox();
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            Vec3 toCam = cam.subtract(bb.getCenter()).multiply(1, 0, 1);
            toCam = toCam.lengthSqr() < 1e-6 ? Vec3.ZERO : toCam.normalize().scale(bb.getXsize() * 0.45);
            Vec3 side = new Vec3(-toCam.z, 0, toCam.x).normalize();
            double h = bb.getYsize();
            Vec3 p0 = new Vec3(bb.getCenter().x, e.getY() + h * (0.2 + 0.25 * h32(n, w.seed, 2)), bb.getCenter().z)
                    .add(toCam).add(side.scale((h32(n, w.seed, 1) - 0.5) * bb.getXsize()));
            drop(p0, new Vector3f(), slot, 2000, 2, e.getY(), true);
        }
    }

    // ---------------------------------------------------------------- the reel

    private static void drawReels(VertexConsumer out, Matrix4f m, ClientLevel level, Camera camera, double now, float partial) {
        Vec3 cam = camera.getPosition();
        for (Iterator<Reel> it = REELS.iterator(); it.hasNext();) {
            Reel r = it.next();
            double age = now - r.start;
            if (age > 2400) {
                it.remove();
                continue;
            }
            if (age < 0) continue;
            Entity target = level.getEntity(r.target), caster = level.getEntity(r.caster);
            if (target == null || caster == null) continue;
            Vector3f tip = tine(1, caster, camera, now, partial);
            Vector3f to = rel(target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0), cam);
            // Everyone near hears of the pull; a hook with no pull 60 ms later was resisted.
            boolean resist = !r.pulled && age > 60;
            if (!r.sounded && r.pulled) {
                r.sounded = true;
                Vec3 tp = target.getPosition(partial);
                if (r.pulled) {
                    level.playLocalSound(caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.6f, 1.0f, false);
                    level.playLocalSound(tp.x, tp.y, tp.z, SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.35f, 1.3f, false);
                    if (r.empowered) level.playLocalSound(tp.x, tp.y, tp.z, SoundEvents.SALMON_FLOP, SoundSource.PLAYERS, 0.6f, 0.9f, false);
                }
            }
            if (!resist) {
                int ci = r.empowered ? 1 : 2;
                if (age >= 40 && age < 100) line(out, m, tip, to, 0, 1, ci, r.empowered, 0.25f * (1 - ease((age - 40) / 60)), -1);
                else if (age >= 100 && age < 200) line(out, m, tip, to, 0, 1, ci, r.empowered, 0, 1 - (float) (age - 100) / 100);
                else if (age >= 200 && age < 360) {
                    float g = (float) (age - 200) / 160 * 0.5f;
                    line(out, m, tip, to, 0, 0.5f - g, ci + 1, r.empowered, 0, -1);
                    line(out, m, tip, to, 0.5f + g, 1, ci + 1, r.empowered, 0, -1);
                }
                if (!r.snapped && age >= 200) {
                    r.snapped = true;
                    for (int j = 0; j < 10; j++) {
                        float f = (j + 0.5f) / 10;
                        drop(abs(new Vector3f(tip).lerp(to, f), cam), new Vector3f(0, 0.2f, 0), r.start + 200 + Math.abs(f - 0.5) * 2 * 160,
                                380, ci, target.getY() - 0.05, false);
                    }
                }
                if (r.pulled) streaks(out, m, r, target, cam, age, partial);
            } else {
                // Resisted: taut, then it snaps in the middle and both halves spring back
                if (age < 80) line(out, m, tip, to, 0, 1, 1, false, 0, -1);
                else if (age < 240) {
                    float g = ease((age - 80) / 160);
                    line(out, m, tip, to, 0, 0.5f * (1 - g), 2, false, -0.06f * g, -1);
                    line(out, m, tip, to, 0.5f + 0.5f * g, 1, 2, false, -0.06f * g, -1);
                }
                if (!r.snapped && age >= 80) {
                    r.snapped = true;
                    Vec3 mid = abs(new Vector3f(tip).lerp(to, 0.5f), cam);
                    level.playLocalSound(mid.x, mid.y, mid.z, SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 0.6f, 1.2f, false);
                    for (int j = 0; j < 6; j++) drop(mid, new Vector3f((h32(j, 9, 1) - 0.5f) * 1.4f, 0.4f + 0.8f * h32(j, 8, 2),
                            (h32(j, 7, 3) - 0.5f) * 1.4f), now, 400, 0, target.getY(), false);
                }
            }
        }
    }

    /**
     * A one-texel water line from {@code a} to {@code b}, kept between {@code f0} and {@code f1}, sagging
     * {@code sag} at the middle; a bright bead at {@code bead} (0 at {@code a}), none when negative.
     */
    private static void line(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, float f0, float f1, int ci, boolean wide,
            float sag, float bead) {
        float len = a.distance(b);
        int n = Math.max(2, Math.round(len / PX));
        Vector3f side = new Vector3f(b).sub(a).cross(0, 1, 0);
        side = side.lengthSquared() < 1e-8f ? new Vector3f(PX, 0, 0) : side.normalize(PX);
        for (int i = 0; i <= n; i++) {
            float f = (float) i / n;
            if (f < f0 || f > f1) continue;
            Vector3f p = new Vector3f(a).lerp(b, f).sub(0, sag * 4 * f * (1 - f), 0);
            float near = bead >= 0 ? Math.abs(f - bead) * len / PX : 99;
            px(out, m, p, near < 2.5f ? 0 : ci, 1);
            if (wide) px(out, m, new Vector3f(p).add(side), near < 2.5f ? 1 : ci + 1, 1);
        }
    }

    /** Three tine streaks dragged over the ground by the hauled target; they dry from the far end. */
    private static void streaks(VertexConsumer out, Matrix4f m, Reel r, Entity target, Vec3 cam, double age, float partial) {
        if (r.groundEnd == null && age > 400) r.groundEnd = target.position();
        Vec3 end = r.groundEnd != null ? r.groundEnd : target.getPosition(partial);
        Vec3 dv = new Vec3(end.x - r.ground.x, 0, end.z - r.ground.z);
        double L = dv.length();
        if (L < PX) return;
        Vec3 dir = dv.scale(1 / L), nrm = new Vec3(-dir.z, 0, dir.x).scale(PX);
        int n = (int) Math.round(L / PX);
        float dry = (float) ((age - 600) / (r.empowered ? 1400 : 900));
        if (dry >= 1) return;
        for (int j = -1; j <= 1; j++) {
            for (int i = 0; i <= n; i++) {
                float f = (float) i / n;
                if (j == 0 && (f > 0.42f || i % 3 == 2)) continue;
                if (f < dry) continue;
                int wob = h32(i, j + 4, 7) < 0.15f ? (h32(i, j, 8) < 0.5f ? -1 : 1) : 0;
                Vec3 p = r.ground.add(dir.scale(i * PX)).add(nrm.scale(j * 3 + wob)).add(0, PX * 0.3, 0);
                boolean headPx = n - i < 2 && age < 400;
                int c = headPx ? 1 : f - dry < 0.1f ? 4 : j == 0 ? 3 : r.empowered ? 2 : 3;
                px(out, m, rel(p, cam), c, 0.3f);
            }
        }
    }
}
