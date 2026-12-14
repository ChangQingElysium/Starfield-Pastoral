package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The obsidian edge's crack, drawn from the server's three events (start, pulse, cancelled).
 *
 * <p>The blade is driven into the ground just ahead of the caster; from there a crack runs forward
 * to the server's line (three blocks ahead, six across) and splits both ways along it, throwing off
 * short branches. The crack is a hot violet core between two lips of black glass, laid on the
 * ground's real height pixel by pixel, with violet light seeping up along it. Small points of glass
 * peek and tremble in the crack as the pulse nears. On the pulse a row of obsidian spikes
 * ({@code obsidian_spike}) bursts out of it, tallest in the middle and leaning every which way, with
 * a wall of violet light rising behind them; they hold a moment, crack and crumble into falling glass,
 * and the crack cools from violet to dark and closes. Cancelled, the crack only fades.
 */
public final class ObsidianCrackFx {
    private static final FxMesh SPIKE = new FxMesh("obsidian_spike");
    private static final int WHITE = 0xFFFFFF, PALE = 0xE4D8FF, LILAC = 0xB49CF0, VIOLET = 0x7E5CD0, DEEP = 0x4E3696,
            SHEEN = 0x5C5878, GLASS = 0x2E2A40, DARK = 0x181622, HOT = 0xC070FF, LIGHT = 0x9050F0;
    private static final float PX = 1 / 16f;
    private static final double IMPACT_MS = 160, SPLIT_MS = 260, PULSE_MS = 400, HOLD_MS = 280, CRUMBLE_MS = 420;
    private static final int[] GLASS_RAMP = {PALE, SHEEN, GLASS, DARK}, VIOLET_RAMP = {PALE, HOT, VIOLET, DEEP};

    /** A pixel of crack on the ground: where, when the crack reached it, its side (lip direction). */
    private record Bit(double x, double y, double z, double reach, double nx, double nz, boolean branch) {}

    private record Spike(Vec3 base, float size, Vector3f u, Vector3f f, double delay, double crumble) {}

    private static final class Crack {
        final int caster;
        final double start;
        final Vec3 centre, impact;
        final double dx, dz, fx, fz;
        final List<Bit> bits = new ArrayList<>();
        final List<Spike> spikes = new ArrayList<>();
        double pulse = -1, end = -1, nextMote;
        boolean impacted, crumbled, burst;

        Crack(int caster, double start, Vec3 centre, Vec3 impact, double dx, double dz, double fx, double fz) {
            this.caster = caster;
            this.start = start;
            this.centre = centre;
            this.impact = impact;
            this.dx = dx;
            this.dz = dz;
            this.fx = fx;
            this.fz = fz;
            this.nextMote = start + SPLIT_MS;
        }
    }

    /** A loose pixel under gravity (negative rises). */
    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    private static final List<Crack> CRACKS = new ArrayList<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    private static long seed = 11;

    private ObsidianCrackFx() {}

    public static void clear() {
        CRACKS.clear();
        MOTES.clear();
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    private static double ground(ClientLevel level, @Nullable Entity actor, double x, double y, double z) {
        BlockHitResult hit = WeaponGroundContact.find(level, actor, new Vec3(x, y, z));
        return hit == null ? y : hit.getLocation().y;
    }

    // ---------------------------------------------------------------- events

    /** The crack began: {@code yaw} is the line's own direction (Minecraft yaw), {@code length} its span. */
    public static void start(ClientLevel level, int caster, Vec3 centre, float yaw, float length, double now) {
        double rad = Math.toRadians(yaw);
        double dx = -Math.sin(rad), dz = Math.cos(rad);
        // Ahead of the caster: the line runs across their look
        double fx = -dz, fz = dx;
        Entity from = level.getEntity(caster);
        if (from != null && (centre.x - from.getX()) * fx + (centre.z - from.getZ()) * fz < 0) {
            fx = -fx;
            fz = -fz;
        }
        Vec3 impact = new Vec3(centre.x - fx * 1.7, centre.y, centre.z - fz * 1.7);
        Crack c = new Crack(caster, now, centre, impact, dx, dz, fx, fz);
        CRACKS.removeIf(o -> o.caster == caster);
        CRACKS.add(c);
        Entity actor = from;
        double y0 = centre.y + 0.6;
        // The run from the impact to the line: one jagged line
        double jitter = 0;
        int n = (int) Math.round(1.7 / PX);
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            jitter = Math.max(-2.5, Math.min(2.5, jitter + (rnd() - 0.5) * 1.4));
            double x = impact.x + fx * 1.7 * f + dx * jitter * PX, z = impact.z + fz * 1.7 * f + dz * jitter * PX;
            c.bits.add(new Bit(x, ground(level, actor, x, y0, z), z, IMPACT_MS + (SPLIT_MS - IMPACT_MS) * f, dx, dz, false));
        }
        // Both ways along the line, branching now and then
        double half = length / 2;
        for (int side = -1; side <= 1; side += 2) {
            jitter = 0;
            int m = (int) Math.round(half / PX);
            int nextBranch = 6 + (int) (rnd() * 6);
            for (int i = 1; i <= m; i++) {
                double f = i / (double) m;
                jitter = Math.max(-3, Math.min(3, jitter + (rnd() - 0.5) * 1.5));
                double s = side * half * f;
                double x = centre.x + dx * s + fx * jitter * PX, z = centre.z + dz * s + fz * jitter * PX;
                double reach = SPLIT_MS + (PULSE_MS - 60 - SPLIT_MS) * f;
                c.bits.add(new Bit(x, ground(level, actor, x, y0, z), z, reach, fx, fz, false));
                if (i == nextBranch && i < m - 3) {
                    nextBranch = i + 7 + (int) (rnd() * 8);
                    int len = 3 + (int) (rnd() * 5);
                    double bs = rnd() < 0.5 ? 1 : -1, ang = 0.5 + rnd() * 0.5;
                    double bx = dx * side * Math.cos(ang) + fx * bs * Math.sin(ang), bz = dz * side * Math.cos(ang) + fz * bs * Math.sin(ang);
                    for (int j = 1; j <= len; j++) {
                        double px = x + bx * j * PX, pz = z + bz * j * PX;
                        c.bits.add(new Bit(px, ground(level, actor, px, y0, pz), pz, reach + 12 * j, -bz, bx, true));
                    }
                }
            }
        }
        // The spikes the pulse will raise: tallest in the middle
        int count = Math.max(5, (int) Math.round(length / 0.42));
        for (int i = 0; i < count; i++) {
            double s = -half + length * (i + 0.5) / count + (rnd() - 0.5) * 0.18;
            double off = (rnd() - 0.5) * 0.3;
            double x = centre.x + dx * s + fx * off, z = centre.z + dz * s + fz * off;
            double mid = 1 - Math.abs(s) / half;
            float size = (float) (0.45 + 0.78 * mid * mid + 0.15 * rnd());
            Vector3f u = new Vector3f((float) ((rnd() - 0.5) * 0.7), 1, (float) ((rnd() - 0.5) * 0.7)).normalize();
            double yawS = rnd() * Math.PI * 2;
            Vector3f f0 = new Vector3f((float) Math.cos(yawS), 0, (float) Math.sin(yawS));
            Vector3f f = new Vector3f(f0).sub(new Vector3f(u).mul(f0.dot(u))).normalize();
            c.spikes.add(new Spike(new Vec3(x, ground(level, actor, x, y0, z), z), size, u, f, Math.abs(s) / half * 70,
                    HOLD_MS + rnd() * 160));
        }
    }

    public static void pulse(int caster, double now) {
        for (Crack c : CRACKS) if (c.caster == caster && c.pulse < 0 && c.end < 0) c.pulse = now;
    }

    public static void cancel(int caster, double now) {
        for (Crack c : CRACKS) if (c.caster == caster && c.pulse < 0 && c.end < 0) c.end = now;
    }

    // ---------------------------------------------------------------- render

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    private static Vector3f rel(double x, double y, double z, Vec3 cam) {
        return new Vector3f((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z));
    }

    private static float near(Vector3f fromEye) {
        return (float) Math.max(0, Math.min(1, (fromEye.length() - 0.45) / 0.8));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static int lerp(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * f);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * f);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * f);
        return r << 16 | g << 8 | bl;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(right).cross(up);
        Vector3f flatR = new Vector3f(1, 0, 0), flatU = new Vector3f(0, 0, 1);
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), streak = new ArrayList<>(), pixels = new ArrayList<>(),
                meshes = new ArrayList<>();

        for (Iterator<Crack> it = CRACKS.iterator(); it.hasNext();) {
            Crack c = it.next();
            double t = now - c.start;
            double pt = c.pulse < 0 ? -1 : now - c.pulse;
            double et = c.end < 0 ? -1 : now - c.end;
            if (c.pulse < 0 && c.end < 0 && t > PULSE_MS + 900) c.end = now;
            if (pt > 1500 || et > 500) {
                it.remove();
                continue;
            }
            // The blade strikes the ground
            if (!c.impacted && t >= IMPACT_MS) {
                c.impacted = true;
                double gy = c.bits.isEmpty() ? c.impact.y : com.stardew.craft.port.PortJava.getFirst(c.bits).y();
                Vec3 at = new Vec3(c.impact.x, gy + 0.05, c.impact.z);
                level.playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.6f, 0.7f, false);
                level.playLocalSound(at.x, at.y, at.z, SoundEvents.DEEPSLATE_HIT, SoundSource.PLAYERS, 0.8f, 0.6f, false);
                for (int i = 0; i < 10; i++) {
                    double a = rnd() * Math.PI * 2, sp = 0.8 + rnd() * 1.4;
                    MOTES.add(new Mote(at, new Vec3(Math.cos(a) * sp, 1.6 + rnd() * 1.6, Math.sin(a) * sp), now, 400 + rnd() * 250, 10,
                            PX * (float) (1 + rnd() * 0.6), i % 3 == 0 ? VIOLET_RAMP : GLASS_RAMP));
                }
            }
            if (t >= IMPACT_MS && t < IMPACT_MS + 140) {
                double gy = c.bits.isEmpty() ? c.impact.y : com.stardew.craft.port.PortJava.getFirst(c.bits).y();
                Vector3f at = rel(c.impact.x, gy + 0.15, c.impact.z, cam);
                float q = (float) ((t - IMPACT_MS) / 140), nm = near(at);
                flash.add(() -> SoftFx.billboard(out[0], m0, at, right, up, 0.5f, 0, PALE, 0.7f * (1 - q) * nm));
                glow.add(() -> SoftFx.billboard(out[0], m0, at, right, up, 0.9f, 0, LIGHT, 0.4f * (1 - q) * nm));
            }
            // Fading: after the pulse the crack cools; cancelled it just goes
            double cool = pt < 0 ? 0 : clamp((pt - 200) / 1100);
            double gone = et >= 0 ? clamp(et / 500) : pt < 0 ? 0 : clamp((pt - 700) / 800);
            double charge = clamp((t - SPLIT_MS) / (PULSE_MS - SPLIT_MS));
            int idx = 0;
            for (Bit b : c.bits) {
                idx++;
                double age = t - b.reach();
                if (age < 0) continue;
                if (gone > 0 && (idx * 7 % 10) < gone * 10) continue;
                int core = age < 40 ? WHITE : age < 120 ? HOT : pt < 0 ? (charge > 0.7 && ((int) (now / 60) + idx) % 5 == 0 ? HOT : LILAC)
                        : lerp(lerp(LILAC, VIOLET, (float) Math.min(1, cool * 2)), DEEP, (float) Math.max(0, cool * 2 - 1));
                Vector3f at = rel(b.x(), b.y() + 0.03, b.z(), cam);
                pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, core));
                if (!b.branch() || idx % 2 == 0) {
                    // Lips of black glass either side
                    for (int s = -1; s <= 1; s += 2) {
                        int lip = (idx + s) % 6 == 0 ? SHEEN : DARK;
                        Vector3f l = rel(b.x() + b.nx() * s * PX, b.y() + 0.028, b.z() + b.nz() * s * PX, cam);
                        pixels.add(() -> PixelCanvas.square(buffers, m0, l, flatR, flatU, PX, lip));
                    }
                }
                if (idx % 8 == 0 && !b.branch()) {
                    // Violet light seeping up along the crack
                    float a = (float) ((0.14 + 0.18 * charge) * (pt < 0 ? 1 : 1 - cool) * (1 - gone) * Math.min(1, age / 120));
                    if (pt >= 0 && pt < 200) a += 0.25f * (float) (1 - pt / 200);
                    float aa = a;
                    Vector3f g = rel(b.x(), b.y() + 0.04, b.z(), cam);
                    glow.add(() -> SoftFx.quad(out[0], m0, g, new Vector3f(0.42f, 0, 0), new Vector3f(0, 0, 0.42f), LIGHT, aa));
                }
            }
            // Violet motes rising off the crack
            if (t >= SPLIT_MS && (pt < 0 || pt < 600) && et < 0 && now >= c.nextMote && !c.bits.isEmpty()) {
                c.nextMote = now + (pt < 0 ? 45 : 70);
                Bit b = c.bits.get((int) (rnd() * c.bits.size()));
                if (t >= b.reach()) MOTES.add(new Mote(new Vec3(b.x(), b.y() + 0.05, b.z()), new Vec3((rnd() - 0.5) * 0.2, 0.5 + rnd() * 0.5,
                        (rnd() - 0.5) * 0.2), now, 500 + rnd() * 400, -0.5, PX * 0.9f, VIOLET_RAMP));
            }
            // The spikes: peeking and trembling before the pulse, then bursting out
            if (et < 0) {
                for (Spike s : c.spikes) {
                    double rise, size, tremble = 0;
                    double st = pt < 0 ? -1 : pt - s.delay();
                    if (st < 0) {
                        double peek = clamp((t - (PULSE_MS - 110)) / 100);
                        if (peek <= 0) continue;
                        size = s.size() * 0.35;
                        rise = 0.18 * peek;
                        tremble = 0.012 * Math.sin(now / 17 + s.delay());
                    } else {
                        if (st > s.crumble() + CRUMBLE_MS) continue;
                        size = s.size();
                        double q = clamp(st / 70);
                        rise = 1 - Math.pow(1 - q, 3);
                    }
                    double cq = st < 0 ? 0 : clamp((st - s.crumble()) / CRUMBLE_MS);
                    float sz = (float) size;
                    Vector3f u = s.u(), f = s.f(), r = new Vector3f(u).cross(f).normalize();
                    float height = sz;
                    // Embedded a little; rises out of the ground; crumbling, it sinks and thins
                    Vec3 base = s.base().add(tremble, 0, 0);
                    float down = (float) ((1 - rise) * height + 0.12f * sz + cq * cq * 0.5 * height);
                    Vector3f origin = rel(base, cam).sub(new Vector3f(u).mul(down));
                    Matrix4f frame = FxMesh.frame(origin, r, u, f, sz);
                    float thin = (float) (1 - 0.6 * cq);
                    int tint = st >= 0 && st < 60 ? 0xFFFFFF : lerp(0xFFFFFF, 0x9088A8, (float) cq);
                    meshes.add(() -> SPIKE.part(out[0], m0, frame, "spike", null, null, thin, 1, thin, tint));
                    if (st >= 0 && st < 140) {
                        Vector3f b0 = rel(s.base(), cam), tip = new Vector3f(b0).add(new Vector3f(u).mul(height * (float) rise));
                        float a = (float) (0.55 * (1 - st / 140)) * near(b0);
                        streak.add(() -> SoftFx.streak(out[0], m0, b0, tip, view, 0.22f * sz, HOT, a));
                    }
                    if (cq > 0 && cq < 0.7 && rnd() < 0.35) {
                        for (int i = 0; i < 1; i++) {
                            Vec3 p = s.base().add(u.x * height * rnd(), u.y * height * rnd(), u.z * height * rnd());
                            MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 1.2, rnd() * 0.8, (rnd() - 0.5) * 1.2), now, 380 + rnd() * 260, 9,
                                    PX * (float) (1 + rnd() * 0.5), GLASS_RAMP));
                        }
                    }
                }
                if (pt >= 0 && !c.crumbled && pt >= HOLD_MS + 160) {
                    c.crumbled = true;
                    level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.AMETHYST_CLUSTER_FALL, SoundSource.PLAYERS, 0.7f,
                            0.7f, false);
                }
            }
            // The pulse: a wall of violet light along the line, glass bursting up
            if (pt >= 0 && pt < 300) {
                float wa = (float) (0.42 * (1 - pt / 300));
                double half = 3;
                for (int i = 0; i <= 10; i++) {
                    double s = -half + 2 * half * i / 10;
                    double x = c.centre.x + c.dx * s, z = c.centre.z + c.dz * s;
                    Bit near = c.bits.get(Math.min(c.bits.size() - 1, Math.max(0, c.bits.size() / 2)));
                    double gy = near.y();
                    for (Spike sp : c.spikes) if (Math.abs((sp.base().x - x) * c.dx + (sp.base().z - z) * c.dz) < 0.3) gy = sp.base().y;
                    Vector3f a = rel(x, gy, z, cam), b = rel(x, gy + 1.5 * (0.6 + 0.4 * (1 - Math.abs(s) / half)) * Math.min(1, pt / 60), z, cam);
                    float aa = wa * near(a);
                    streak.add(() -> SoftFx.streak(out[0], m0, a, b, view, 0.32f, LIGHT, aa));
                }
            }
            if (pt >= 0 && !c.burst) {
                c.burst = true;
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 0.9f, 0.7f,
                        false);
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 0.55f,
                        false);
                if (!c.spikes.isEmpty()) {
                    for (int i = 0; i < 18; i++) {
                        Spike s = c.spikes.get((int) (rnd() * c.spikes.size()));
                        MOTES.add(new Mote(s.base().add(0, 0.1, 0), new Vec3((rnd() - 0.5) * 2, 2.5 + rnd() * 2, (rnd() - 0.5) * 2), now,
                                450 + rnd() * 250, 10, PX * (float) (1 + rnd() * 0.6), i % 3 == 0 ? VIOLET_RAMP : GLASS_RAMP));
                    }
                }
            }
        }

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
        while (MOTES.size() > 500) com.stardew.craft.port.PortJava.removeFirst(MOTES);

        if (!meshes.isEmpty()) {
            out[0] = SPIKE.begin(buffers);
            meshes.forEach(Runnable::run);
            SPIKE.end(buffers);
        }
        batch(buffers, SoftFx.Sprite.GLOW, glow, out);
        batch(buffers, SoftFx.Sprite.STREAK, streak, out);
        batch(buffers, SoftFx.Sprite.FLASH, flash, out);
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }
}
