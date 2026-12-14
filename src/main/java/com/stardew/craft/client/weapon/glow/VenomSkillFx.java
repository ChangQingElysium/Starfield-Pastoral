package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The wicked kris's skills, in the world. One motif: the kris keeps snakes in it.
 * <ul>
 * <li>Venom ripple: venom runs out over the ground from the caster's feet in three wavy rings, leaving
 * a stain that bubbles; a small snake ({@code venom_serpents} head, a pixel body behind it) darts
 * along the ground to every target the ripple poisons and bites.</li>
 * <li>Nest burst: the stab leaves a snake coiled round the target ({@code venom_serpents} coil, the
 * head raised on top). On the ground a pixel snake runs round the blast's edge, chasing its own tail;
 * the coil tightens and the head rears as it closes. When the server bursts the nest, the coil comes
 * apart into six snakes that strike outward, the ring's scales fly off and venom is thrown up.</li>
 * <li>Poisoned targets the local player owns drip venom.</li>
 * </ul>
 * Presentation only: who is hit, poisoned and burst is the server's.
 */
public final class VenomSkillFx {
    private static final FxMesh SNAKES = new FxMesh("venom_serpents");
    private static final int PALE = 0xE8FF9A, VENOM = 0xB6E85A, GREEN = 0x74C84E, DEEP = 0x3E8C50, TEAL = 0x2A5C4C,
            SCALE_LIGHT = 0x9A6A8E, PURPLE = 0x7C4F6E, DPURPLE = 0x4A354C, DARK = 0x2E2140, EYE = 0xE0583A;
    private static final float PX = 1 / 16f;
    private static final int[] DROP = {PALE, VENOM, GREEN, DEEP}, SCALES = {SCALE_LIGHT, PURPLE, DPURPLE, DARK},
            BUBBLE = {VENOM, GREEN, DEEP};
    private static final Vector3f FLAT_R = new Vector3f(1, 0, 0), FLAT_U = new Vector3f(0, 0, 1);
    /** The nest's fuse and blast radius: the server's (60 ticks, 3.5 blocks). */
    public static final double FUSE_MS = com.stardew.craft.combat.skill.WickedKrisPoisonTracker.DETONATE_DELAY_TICKS * 50.0;
    private static final double BLAST = com.stardew.craft.combat.skill.WickedKrisPoisonTracker.DETONATE_RADIUS;
    private static final double RIPPLE = 4.0;

    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    /** A stain dot on the ground that shows when the venom reaches it. */
    private record Stain(Vec3 at, double born, double life, int col) {}

    /** A ripple cast: the caster, where it spread from, when. */
    private record Ripple(int caster, Vec3 at, double start, long id) {}

    /** A snake darting from {@code from} to a target and biting; or striking outward from a burst when {@code target} < 0. */
    private static final class Dart {
        final Vec3 from;
        Vec3 to;
        final int target;
        final double start, run, life;
        final long id;

        Dart(Vec3 from, Vec3 to, int target, double start, double run, double life, long id) {
            this.from = from;
            this.to = to;
            this.target = target;
            this.start = start;
            this.run = run;
            this.life = life;
            this.id = id;
        }
    }

    /** A nest on a target: the caster, when it was set, when it burst (or NaN), the last place it was seen. */
    private static final class Nest {
        final int caster, target;
        final double start;
        double burst = Double.NaN;
        Vec3 at;
        float width = 0.6f;
        final long id;

        Nest(int caster, int target, Vec3 at, double start, long id) {
            this.caster = caster;
            this.target = target;
            this.at = at;
            this.start = start;
            this.id = id;
        }
    }

    private static final List<Mote> MOTES = new ArrayList<>();
    private static final List<Stain> STAINS = new ArrayList<>();
    private static final List<Ripple> RIPPLES = new ArrayList<>();
    private static final List<Dart> DARTS = new ArrayList<>();
    private static final List<Nest> NESTS = new ArrayList<>();
    private static long seed = 97, ids;

    private VenomSkillFx() {}

    public static void clear() {
        MOTES.clear();
        STAINS.clear();
        RIPPLES.clear();
        DARTS.clear();
        NESTS.clear();
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    // ---------------------------------------------------------------- events

    /** A caster began the venom ripple at {@code at} (their feet). */
    public static void ripple(ClientLevel level, int caster, Vec3 at, double now) {
        long id = ++ids;
        RIPPLES.add(new Ripple(caster, at, now, id));
        while (RIPPLES.size() > 8) com.stardew.craft.port.PortJava.removeFirst(RIPPLES);
        // The stain the venom leaves, each dot showing as the rings pass it
        for (int i = 0; i < 70; i++) {
            double a = rnd() * Math.PI * 2, r = RIPPLE * Math.sqrt(rnd());
            double wob = 0.18 * Math.sin(a * 7 + i);
            r = Math.min(RIPPLE, r + wob);
            double hs = rnd();
            int col = hs < 0.35 ? DEEP : hs < 0.6 ? TEAL : hs < 0.85 ? DPURPLE : GREEN;
            STAINS.add(new Stain(at.add(Math.cos(a) * r, 0.02, Math.sin(a) * r), now + r / RIPPLE * 380, 1400 + rnd() * 900, col));
        }
        while (STAINS.size() > 600) com.stardew.craft.port.PortJava.removeFirst(STAINS);
        level.playLocalSound(at.x, at.y + 0.5, at.z, SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.45f, 0.7f, false);
        level.playLocalSound(at.x, at.y + 0.5, at.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.5f, 0.7f, false);
        level.playLocalSound(at.x, at.y + 0.5, at.z, SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.35f, 1.5f, false);
    }

    /** The ripple poisoned {@code target}: a snake runs to it from the caster's ripple. Returns when it bites (ms from now). */
    public static double rippleHit(ClientLevel level, int caster, Entity target, double now) {
        Vec3 from = null;
        for (Ripple r : RIPPLES) if (r.caster() == caster && now - r.start() < 600) from = r.at();
        if (from == null) {
            Entity c = level.getEntity(caster);
            if (c == null) return 0;
            from = c.position();
        }
        Vec3 to = target.position();
        double run = Math.min(260, 70 + 55 * from.distanceTo(to));
        DARTS.add(new Dart(from.add(0, 0.05, 0), to, target.getId(), now, run, run + 360, ++ids));
        while (DARTS.size() > 40) com.stardew.craft.port.PortJava.removeFirst(DARTS);
        return run;
    }

    /** The nest stab landed on {@code target}. */
    public static void nest(ClientLevel level, int caster, Entity target, double now) {
        NESTS.removeIf(n -> n.target == target.getId());
        Nest n = new Nest(caster, target.getId(), target.position(), now, ++ids);
        n.width = target.getBbWidth();
        NESTS.add(n);
        while (NESTS.size() > 12) com.stardew.craft.port.PortJava.removeFirst(NESTS);
        Vec3 p = target.position();
        level.playLocalSound(p.x, p.y + 1, p.z, SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.6f, 0.6f, false);
        level.playLocalSound(p.x, p.y + 1, p.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.7f, 0.8f, false);
    }

    /** A nest burst hit {@code target}: the first such hit from a caster near the end of a fuse bursts that nest. */
    public static void burstHit(ClientLevel level, int caster, Entity target, double now) {
        Nest best = null;
        for (Nest n : NESTS) {
            if (n.caster != caster || !Double.isNaN(n.burst)) continue;
            double t = now - n.start;
            if (t < FUSE_MS - 1200 || t > FUSE_MS + 1500) continue;
            if (best == null || n.target == target.getId()) best = n;
        }
        if (best == null) {
            // Someone else's nest we never saw set: burst at this target
            best = new Nest(caster, target.getId(), target.position(), now - FUSE_MS, ++ids);
            best.width = target.getBbWidth();
            NESTS.add(best);
        }
        burst(level, best, now);
    }

    private static void burst(ClientLevel level, Nest n, double now) {
        n.burst = now;
        Vec3 c = n.at;
        // Snakes strike out of the coil along the ground, not evenly: four or five, each its own reach, angle and moment
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double away = Math.atan2(c.z - eye.z, c.x - eye.x);
        int count = 4 + (rnd() < 0.5 ? 1 : 0);
        double a0 = rnd() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            double a = a0 + Math.PI * 2 * i / count + (rnd() - 0.5) * 0.9, reach = BLAST * (0.55 + 0.4 * rnd());
            Vec3 from = c.add(Math.cos(a) * 0.25, 0.4, Math.sin(a) * 0.25);
            Vec3 to = c.add(Math.cos(a) * reach, 0.15, Math.sin(a) * reach);
            DARTS.add(new Dart(from, to, -1, now + rnd() * 90, 170 + rnd() * 60, 600, ++ids));
        }
        // Venom thrown up and out, mostly away from the eye
        for (int i = 0; i < 18; i++) {
            double a = away + (rnd() - 0.5) * Math.PI * 1.6, sp = 1.2 + rnd() * 2.8;
            MOTES.add(new Mote(c.add(0, 0.6 + rnd() * 0.6, 0), new Vec3(Math.cos(a) * sp, 2.5 + rnd() * 3.5, Math.sin(a) * sp), now,
                    650 + rnd() * 450, 16, PX * (rnd() < 0.25 ? 1.6f : 1.1f), DROP));
        }
        // The ring's scales fly off where the snake on the ground was
        for (int i = 0; i < 36; i++) {
            double a = Math.PI * 2 * i / 36;
            Vec3 at = c.add(Math.cos(a) * BLAST, 0.06, Math.sin(a) * BLAST);
            MOTES.add(new Mote(at, new Vec3(Math.cos(a) * (0.8 + rnd()), 1.5 + rnd() * 2, Math.sin(a) * (0.8 + rnd())), now,
                    420 + rnd() * 300, 12, PX * 1.2f, i % 4 == 0 ? BUBBLE : SCALES));
        }
        // A stain where it burst
        for (int i = 0; i < 60; i++) {
            double a = rnd() * Math.PI * 2, r = 2.4 * Math.sqrt(rnd());
            double hs = rnd();
            STAINS.add(new Stain(c.add(Math.cos(a) * r, 0.02, Math.sin(a) * r), now + r * 60, 1600 + rnd() * 1000,
                    hs < 0.4 ? DEEP : hs < 0.65 ? TEAL : hs < 0.9 ? DPURPLE : GREEN));
        }
        while (MOTES.size() > 400) com.stardew.craft.port.PortJava.removeFirst(MOTES);
        level.playLocalSound(c.x, c.y + 1, c.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 0.9f, 0.7f, false);
        level.playLocalSound(c.x, c.y + 1, c.z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 0.9f, 1.0f, false);
        level.playLocalSound(c.x, c.y + 1, c.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.7f, 0.55f, false);
    }

    /** A poisoned target the local player owns: drip venom now and then. */
    public static void poisoned(LivingEntity target, double now, float partial) {
        if (rnd() > 0.09) return;
        var box = target.getBoundingBox();
        Vec3 p = target.getPosition(partial).add((rnd() - 0.5) * box.getXsize(), box.getYsize() * (0.35 + 0.55 * rnd()),
                (rnd() - 0.5) * box.getZsize());
        boolean bubble = rnd() < 0.3;
        MOTES.add(bubble ? new Mote(p, new Vec3(0, 0.6, 0), now, 420, -0.5, PX * 1.2f, BUBBLE)
                : new Mote(p, new Vec3(0, -0.2, 0), now, 520, 9, PX * 1.1f, DROP));
    }

    // ---------------------------------------------------------------- render

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    private static float near(Vector3f fromEye) {
        return (float) Math.max(0, Math.min(1, (fromEye.length() - 0.45) / 0.8));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    /** The snake's head at {@code v}, nose along {@code dir}, model block {@code s}. */
    private static void head(List<Runnable> meshes, VertexConsumer[] out, Matrix4f m0, Vector3f v, Vector3f dir, float s, int tint) {
        Vector3f f = new Vector3f(dir).normalize();
        Vector3f r = new Vector3f(f).cross(0, 1, 0);
        if (r.lengthSquared() < 1e-6f) r.set(1, 0, 0);
        r.normalize();
        Vector3f u = new Vector3f(r).cross(f).normalize();
        r.negate();
        Matrix4f frame = FxMesh.frame(v, r, u, f, s);
        meshes.add(() -> SNAKES.part(out[0], m0, frame, "head", null, null, 1, 1, 1, tint));
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), pixels = new ArrayList<>(), meshes = new ArrayList<>();

        // ------------------------------------------------ ripple rings, running out over the ground
        for (Iterator<Ripple> it = RIPPLES.iterator(); it.hasNext();) {
            Ripple rp = it.next();
            double t = now - rp.start();
            if (t > 900) {
                it.remove();
                continue;
            }
            for (int j = 0; j < 3; j++) {
                double tj = t - j * 80;
                if (tj < 0) continue;
                double f = clamp(tj / 420), R = 0.4 + (RIPPLE - 0.4) * (1 - Math.pow(1 - f, 2.2));
                double fade = clamp((tj - 420) / 300);
                if (fade >= 1) continue;
                int n = (int) Math.min(170, R * Math.PI * 2 / (PX * 1.7));
                for (int i = 0; i < n; i++) {
                    double a = Math.PI * 2 * i / n;
                    // Breaking into dashes as it dies
                    if (fade > 0 && h32(i, j, (int) rp.id()) < fade * 1.2) continue;
                    double rr = R + 0.16 * Math.sin(a * 7 + tj / 70 + j * 2);
                    Vec3 g = rp.at().add(Math.cos(a) * rr, 0.03 + 0.005 * j, Math.sin(a) * rr);
                    int col = j == 0 ? (f < 0.5 ? PALE : f < 1 ? VENOM : GREEN) : j == 1 ? (f < 1 ? GREEN : DEEP) : PURPLE;
                    Vector3f v = rel(g, cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, v, FLAT_R, FLAT_U, PX * 1.6f, col));
                }
            }
            if (t < 260) {
                Vector3f c = rel(rp.at().add(0, 0.2, 0), cam);
                float ga = (float) (0.2 * (1 - t / 260)) * near(c);
                glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.9f, 0, GREEN, ga));
            }
        }

        // ------------------------------------------------ stains, bubbling
        for (Iterator<Stain> it = STAINS.iterator(); it.hasNext();) {
            Stain s = it.next();
            double t = now - s.born();
            if (t > s.life()) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            double f = t / s.life();
            // Thinning out toward the end
            if (f > 0.6 && h32((int) (s.at().x * 97), (int) (s.at().z * 89), 5) < (f - 0.6) * 2.5) continue;
            Vector3f v = rel(s.at(), cam);
            int col = t < 90 ? VENOM : s.col();
            pixels.add(() -> PixelCanvas.square(buffers, m0, v, FLAT_R, FLAT_U, PX * 1.5f, col));
            if (f < 0.7 && rnd() < 0.004) MOTES.add(new Mote(s.at().add(0, 0.05, 0), new Vec3(0, 0.5, 0), now, 380, -0.4, PX, BUBBLE));
        }

        // ------------------------------------------------ nests
        for (Iterator<Nest> it = NESTS.iterator(); it.hasNext();) {
            Nest n = it.next();
            double t = now - n.start;
            Entity e = level.getEntity(n.target);
            boolean burst = !Double.isNaN(n.burst);
            double after = burst ? now - n.burst : -1;
            // Gone without a burst: the target died, or the nest never went off
            boolean lost = !burst && (e == null || !e.isAlive() || t > FUSE_MS + 1500);
            if (burst && after > 900 || lost && t > FUSE_MS + 2100) {
                it.remove();
                continue;
            }
            if (e != null && e.isAlive() && !burst) n.at = e.getPosition(partial);
            double fuse = clamp(t / FUSE_MS);
            Vec3 c = n.at;
            // The coil round the target: winds on, tightens, its head rearing as the fuse closes
            if (!burst && !lost) {
                double on = clamp(t / 260);
                float s = (float) ((n.width / 2 + 0.18) / (5.2 / 16) * (1.25 - 0.25 * on) * (1 - 0.12 * fuse));
                float squash = (float) (1 + 0.06 * Math.sin(t / (160 - 100 * fuse)) * fuse);
                double spin = t / 1000 * (0.6 + 3 * fuse * fuse) + n.id;
                Vector3f v = rel(c.add(0, 0.02, 0), cam);
                float nv = near(v);
                if (nv > 0 && on > 0) {
                    Vector3f r = new Vector3f((float) Math.cos(spin), 0, (float) Math.sin(spin));
                    Vector3f f = new Vector3f(r).cross(0, 1, 0).negate();
                    Matrix4f frame = FxMesh.frame(v, r, new Vector3f(0, 1, 0), f, s);
                    boolean flash = fuse > 0.8 && ((int) (t / 90)) % 2 == 0;
                    int tint = flash ? 0xE0FFC8 : 0xFFFFFF;
                    float so = (float) on;
                    meshes.add(() -> SNAKES.part(out[0], m0, frame, "coil", null, null, so, squash * so, so, tint));
                    // The head on top, looking round, then rearing back
                    double look = spin * 0.7 + Math.sin(t / 300) * 0.6;
                    double rear = fuse > 0.75 ? clamp((fuse - 0.75) / 0.2) : 0;
                    Vec3 top = c.add(0, (20 / 3.0 + 2.5) / 16 * s * squash, 0);
                    Vector3f hv = rel(top, cam);
                    Vector3f dir = new Vector3f((float) Math.cos(look), (float) (0.25 + 1.6 * rear), (float) Math.sin(look));
                    head(meshes, out, m0, hv, dir, s * 0.9f * so, tint);
                    if (fuse > 0.5) {
                        float ga = (float) (0.1 + 0.18 * (fuse - 0.5) / 0.5) * nv;
                        Vector3f gv = rel(c.add(0, 0.5, 0), cam);
                        glow.add(() -> SoftFx.billboard(out[0], m0, gv, right, up, 0.55f, 0, GREEN, ga));
                    }
                }
                if (rnd() < 0.12) MOTES.add(new Mote(c.add((rnd() - 0.5) * n.width * 1.2, 0.2 + rnd() * 0.5, (rnd() - 0.5) * n.width * 1.2),
                        new Vec3(0, -0.2, 0), now, 460, 9, PX * 1.1f, DROP));
            }
            // The ring on the ground: a snake runs round the blast's edge chasing its tail; ahead of it, dark dots
            if (!burst) {
                double fade = lost ? clamp((t - Math.min(t, FUSE_MS + 1500)) / 600) : 0;
                double headA = fuse * Math.PI * 2;
                int n2 = 110;
                for (int i = 0; i < n2; i++) {
                    double a = Math.PI * 2 * i / n2;
                    boolean body = a <= headA;
                    if (!body && i % 4 != 0) continue;
                    if (fade > 0 && h32(i, 3, (int) n.id) < fade * 1.2) continue;
                    double wob = body ? 0.07 * Math.sin(a * 22 - t / 60) : 0;
                    double rr = BLAST + wob;
                    Vec3 g = c.add(Math.cos(a) * rr, 0.04, Math.sin(a) * rr);
                    int col;
                    if (!body) col = DARK;
                    else if (headA - a < 0.08) col = PALE;
                    else col = (i % 3 == 0) ? SCALE_LIGHT : (i % 3 == 1) ? PURPLE : DPURPLE;
                    Vector3f v = rel(g, cam);
                    float sz = PX * (body ? 2 : 1.3f);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, v, FLAT_R, FLAT_U, sz, col));
                    // A green belly line inside the body
                    if (body && i % 2 == 0) {
                        Vector3f vi = rel(c.add(Math.cos(a) * (rr - 0.11), 0.045, Math.sin(a) * (rr - 0.11)), cam);
                        pixels.add(() -> PixelCanvas.square(buffers, m0, vi, FLAT_R, FLAT_U, PX, GREEN));
                    }
                }
                // Its head: wider, two red eyes
                if (fuse > 0.02 && !lost) {
                    for (int k = 0; k < 3; k++) {
                        double a = headA + 0.02 * k;
                        for (int side = -1; side <= 1; side++) {
                            double rr = BLAST + side * 0.08;
                            Vec3 g = c.add(Math.cos(a) * rr, 0.05, Math.sin(a) * rr);
                            int col = k == 1 && side != 0 ? EYE : k == 2 ? PALE : PURPLE;
                            Vector3f v = rel(g, cam);
                            pixels.add(() -> PixelCanvas.square(buffers, m0, v, FLAT_R, FLAT_U, PX * 1.5f, col));
                        }
                    }
                }
            } else if (after < 200) {
                Vector3f gv = rel(c.add(0, 0.7, 0), cam);
                float ga = (float) (0.38 * (1 - after / 200)) * near(gv);
                glow.add(() -> SoftFx.billboard(out[0], m0, gv, right, up, 1.3f, 0, GREEN, ga));
            }
            // The fuse's last hiss
            if (!burst && !lost && t > FUSE_MS - 700 && t - 50 <= FUSE_MS - 700) {
                level.playLocalSound(c.x, c.y + 1, c.z, SoundEvents.CAT_HISS, SoundSource.PLAYERS, 0.5f, 0.5f, false);
            }
        }

        // ------------------------------------------------ darting snakes
        for (Iterator<Dart> it = DARTS.iterator(); it.hasNext();) {
            Dart d = it.next();
            double t = now - d.start;
            if (t > d.life) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            if (d.target >= 0 && t < d.run) {
                Entity e = level.getEntity(d.target);
                if (e != null) d.to = e.getPosition(partial);
            }
            double f = clamp(t / d.run), ease = 1 - Math.pow(1 - f, 2);
            double back = clamp((t - d.run - 120) / (d.life - d.run - 120));
            Vec3 dirV = d.to.subtract(d.from);
            double len = dirV.length();
            if (len < 1e-3) continue;
            Vec3 dir = dirV.scale(1 / len), side = new Vec3(-dir.z, 0, dir.x);
            // The head: runs out, rises to bite at the end, then shrinks away
            double reach = d.target >= 0 ? Math.max(0, len - 0.35) : len;
            double along = reach * ease;
            double wig = 0.12 * Math.sin(t / 45) * (1 - f);
            Vec3 base = d.from.add(dir.scale(along)).add(side.scale(wig));
            double hy = d.target >= 0 ? d.from.y + (f >= 1 ? 0.55 + 0.2 * clamp((t - d.run) / 80) : 0.12 + 0.3 * f * f)
                    : base.y + 0.3 * Math.sin(f * Math.PI);
            Vec3 hp = new Vec3(base.x, hy, base.z);
            float s = (float) (0.85 * (1 - back) * Math.min(1, t / 60));
            Vector3f hv = rel(hp, cam);
            float nv = near(hv);
            if (s > 0.02f && nv > 0) {
                Vector3f hd = new Vector3f((float) dir.x, (float) (d.target >= 0 && f >= 1 ? 0.6 : 0.05), (float) dir.z);
                head(meshes, out, m0, hv, hd, s * nv, back > 0 ? 0xC8B8C8 : 0xFFFFFF);
                float ga = (float) (0.16 * (1 - back)) * nv;
                glow.add(() -> SoftFx.billboard(out[0], m0, hv, right, up, 0.3f, 0, GREEN, ga));
            }
            // The body: pixels from the start to the head, swaying, purple with a green belly, the tail end going first
            int nb = (int) Math.min(60, along / (PX * 1.4));
            double gone = back * nb;
            for (int i = 0; i < nb; i++) {
                if (i < gone) continue;
                double fb = i / (double) Math.max(1, nb);
                double sw = (d.target >= 0 ? 0.1 : 0.22) * Math.sin(fb * (d.target >= 0 ? 9 : 6) - t / 50 + d.id) * Math.sin(fb * Math.PI);
                Vec3 bp = d.from.add(dir.scale(along * fb)).add(side.scale(sw));
                double by = d.target >= 0 ? 0.08 + (hy - d.from.y - 0.08) * Math.pow(fb, 4) : (hy - d.from.y) * fb;
                bp = new Vec3(bp.x, d.from.y + by, bp.z);
                Vector3f v = rel(bp, cam);
                float bn = near(v);
                if (bn <= 0) continue;
                int col = i % 3 == 0 ? SCALE_LIGHT : i % 3 == 1 ? PURPLE : DPURPLE;
                if (i > gone && i < gone + 1.5 && back > 0) col = GREEN;
                int cc = col;
                float sz = PX * (1.4f + 0.8f * (float) fb) * bn;
                pixels.add(() -> PixelCanvas.square(buffers, m0, v, right, up, sz, cc));
                if (i % 2 == 0) {
                    Vector3f vb = rel(bp.add(0, -0.05, 0), cam);
                    float sb = PX * 0.9f * bn;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, vb, right, up, sb, GREEN));
                }
            }
            // A bite: venom spits where the head lands
            if (d.target >= 0 && t >= d.run && t - 50 < d.run) {
                for (int i = 0; i < 6; i++) MOTES.add(new Mote(hp, new Vec3((rnd() - 0.5) * 2, 1 + rnd() * 1.5, (rnd() - 0.5) * 2), now,
                        360 + rnd() * 200, 12, PX * 1.2f, DROP));
            }
        }

        // ------------------------------------------------ motes
        for (Iterator<Mote> it = MOTES.iterator(); it.hasNext();) {
            Mote mo = it.next();
            double t = now - mo.born();
            if (t > mo.life()) {
                it.remove();
                continue;
            }
            Vector3f at = rel(mo.pos(now), cam);
            float nn = near(at);
            if (nn <= 0) continue;
            int[] ramp = mo.ramp();
            int col = ramp[Math.min(ramp.length - 1, (int) (t / mo.life() * ramp.length))];
            float ps = mo.size() * (0.3f + 0.7f * nn);
            pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, ps, col));
        }
        while (MOTES.size() > 400) com.stardew.craft.port.PortJava.removeFirst(MOTES);

        if (!meshes.isEmpty()) {
            out[0] = SNAKES.begin(buffers);
            meshes.forEach(Runnable::run);
            SNAKES.end(buffers);
        }
        if (!glow.isEmpty()) {
            out[0] = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            glow.forEach(Runnable::run);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
    }
}
