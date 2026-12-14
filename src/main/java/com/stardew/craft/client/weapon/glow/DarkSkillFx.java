package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dark sword's blood, drawn from the server's states and lifesteal events.
 *
 * <p><b>Blood debt.</b> The price is paid at once: blood spurts from the caster's sword hand. While the
 * debt runs, drops fall from that hand now and then (in first person the blade itself carries it).
 *
 * <p><b>Lifesteal.</b> Only when the server actually heals: a string of blood drops lifts out of the
 * wound and arcs back into the caster's chest, each with a short fading tail.
 *
 * <p><b>Blood moon.</b> A small crimson moon rises from the blade and hangs ahead of the caster,
 * above eye height: a pixel disk with darker seas, a hot rim on its lit side and a shadowed limb. It
 * throbs with every burn of the caster's own blood, as drops fall and a thin ring runs out at the
 * caster's feet; crimson motes rise round them and a ring of blood darkens the ground. When it runs
 * its course the moon drops into the caster's feet and bursts: a crescent shock runs out across the
 * ground to the burst's reach and a ring of blood thorns ({@code dark_thorn}) stabs out of it leaning
 * outward, then melts back down. Cut short, the moon only dims and sinks.
 */
public final class DarkSkillFx {
    private static final FxMesh THORN = new FxMesh("dark_thorn");
    private static final int HOT = 0xFF6A6A, CRIMSON = 0xC0182C, DEEP = 0x6A0A1A, BLACK = 0x2A0A12, PALE = 0xFFD0D0,
            MINT = 0xCCF1D5, LIGHT = 0xD0182C;
    private static final float PX = 1 / 16f;
    private static final int[] BLOOD_RAMP = {HOT, CRIMSON, DEEP, BLACK}, DRIP_RAMP = {CRIMSON, CRIMSON, DEEP}, MOTE_RAMP = {PALE, HOT, CRIMSON, DEEP};
    private static final double RISE_MS = 420, BURN_MS = 500, DROP_MS = 160, THORN_HOLD = 420, MELT_MS = 480;
    private static final float BURST_RADIUS = 3.5f;

    private static final class State {
        final int caster;
        final boolean moon;
        final double start, limit;
        double end = -1, nextDrip, nextMote;
        int burns;
        boolean natural, burst, sounded;
        Vec3 dropAt;
        final List<Thorn> thorns = new ArrayList<>();

        State(int caster, boolean moon, double start, double limit) {
            this.caster = caster;
            this.moon = moon;
            this.start = start;
            this.limit = limit;
            this.nextDrip = start + 150;
            this.nextMote = start + 200;
        }
    }

    private record Thorn(Vec3 base, double outX, double outZ, float size, double delay) {}

    private record Thread(int caster, Vec3 from, double start, int salt) {}

    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    private static final Map<Long, State> STATES = new HashMap<>();
    private static final List<Thread> THREADS = new ArrayList<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    /** Burst rings on the ground: centre, start. */
    private static final List<double[]> RINGS = new ArrayList<>();
    private static long seed = 37;

    private DarkSkillFx() {}

    public static void clear() {
        STATES.clear();
        THREADS.clear();
        MOTES.clear();
        RINGS.clear();
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    private static long key(int caster, boolean moon) {
        return (long) caster << 1 | (moon ? 1 : 0);
    }

    private static double ground(ClientLevel level, @Nullable Entity actor, double x, double y, double z) {
        BlockHitResult hit = WeaponGroundContact.find(level, actor, new Vec3(x, y, z));
        return hit == null ? y : hit.getLocation().y;
    }

    /** Where the caster's sword hand is, roughly. */
    private static Vec3 hand(Entity e, float partial) {
        double yaw = Math.toRadians((e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()));
        Vec3 p = e.getPosition(partial);
        return p.add(-Math.cos(yaw) * 0.38 - Math.sin(yaw) * 0.25, e.getBbHeight() * 0.48, -Math.sin(yaw) * 0.38 + Math.cos(yaw) * 0.25);
    }

    // ---------------------------------------------------------------- events

    /** The server started or ended a debt ({@code moon} false) or a blood moon. */
    public static void state(ClientLevel level, int caster, boolean moon, boolean active, int durationTicks, double now) {
        long k = key(caster, moon);
        State s = STATES.get(k);
        if (active) {
            if (s != null && s.end < 0 && now - s.start < 100) return;
            s = new State(caster, moon, now, now + durationTicks * 50.0 + 400);
            STATES.put(k, s);
            Entity e = level.getEntity(caster);
            if (e != null && !moon) {
                // The price: blood from the sword hand
                Vec3 h = hand(e, 1);
                for (int i = 0; i < 12; i++) {
                    MOTES.add(new Mote(h, new Vec3((rnd() - 0.5) * 1.6, 0.8 + rnd() * 1.4, (rnd() - 0.5) * 1.6), now, 420 + rnd() * 260, 9,
                            PX * (float) (0.9 + rnd() * 0.6), BLOOD_RAMP));
                }
                level.playLocalSound(h.x, h.y, h.z, SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 0.4f, 0.7f, false);
            }
            if (moon && e != null) level.playLocalSound(e.getX(), e.getY() + 1, e.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS,
                    0.5f, 0.6f, false);
        } else if (s != null && s.end < 0) {
            s.end = now;
            s.natural = now >= s.limit - 400 - 200;
        }
    }

    /** The server healed the caster from {@code from}. */
    public static void recovery(int caster, Vec3 from, double now) {
        THREADS.add(new Thread(caster, from, now, (int) (rnd() * 1000)));
        while (THREADS.size() > 24) com.stardew.craft.port.PortJava.removeFirst(THREADS);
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

    /** The moon's pixel at (i, j) of a disk {@code r} pixels across the middle; -1 outside. */
    private static int moonPixel(int i, int j, int r, float throb) {
        double d = Math.hypot(i + 0.5, j + 0.5);
        if (d > r) return -1;
        // Lit from the upper right: a hot rim there, a shadowed limb opposite
        double lx = (i + 0.5) / r, ly = (j + 0.5) / r;
        double lit = lx * 0.6 + ly * 0.6;
        boolean rim = d > r - 1.2;
        if (rim && lit > 0.25) return throb > 0.5 ? PALE : HOT;
        if (lit < -0.55 && d > r * 0.55) return BLACK;
        // Seas: darker patches
        float sea = h32(Math.floorDiv(i + 40, 3), Math.floorDiv(j + 40, 3), 7);
        if (sea < 0.3f && d < r - 1.5) return lit < 0 ? BLACK : DEEP;
        if (lit > 0.35) return throb > 0.7 ? HOT : CRIMSON;
        return lit < -0.2 ? DEEP : CRIMSON;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(right).cross(up);
        Vector3f flatR = new Vector3f(1, 0, 0), flatU = new Vector3f(0, 0, 1);
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), streak = new ArrayList<>(), pixels = new ArrayList<>(),
                meshes = new ArrayList<>();

        // ------------------------------------------------ debt and moon
        for (Iterator<State> it = STATES.values().iterator(); it.hasNext();) {
            State s = it.next();
            Entity e = level.getEntity(s.caster);
            if (s.end < 0 && now > s.limit) {
                s.end = now;
                s.natural = s.moon;
            }
            double t = now - s.start, et = s.end < 0 ? -1 : now - s.end;
            boolean burstDone = !s.natural || et > DROP_MS + THORN_HOLD + MELT_MS + 300;
            if (e == null || (et > 600 && burstDone)) {
                it.remove();
                continue;
            }
            Vec3 feet = e.getPosition(partial);
            double gy = ground(level, e, feet.x, feet.y + 0.6, feet.z);
            if (!s.moon) {
                // Drops from the sword hand while the debt runs
                if (et < 0 && now >= s.nextDrip) {
                    s.nextDrip = now + 140 + rnd() * 160;
                    Vec3 h = hand(e, partial);
                    MOTES.add(new Mote(h, new Vec3((rnd() - 0.5) * 0.15, -0.2, (rnd() - 0.5) * 0.15), now, 520, 9, PX * 0.9f, DRIP_RAMP));
                }
                continue;
            }
            // The moon: where it hangs, ahead of the caster above eye height
            Vec3 look = e.getViewVector(partial);
            double fl = Math.hypot(look.x, look.z);
            double fx = fl < 1e-3 ? 0 : look.x / fl, fz = fl < 1e-3 ? 1 : look.z / fl;
            Vec3 eye = e.getEyePosition(partial);
            // In first person a target pressed against the player would hide a moon 2.5 blocks out:
            // the local player's moon hangs nearer, up and to the left, and shrinks to keep its size on screen
            var mcI = net.minecraft.client.Minecraft.getInstance();
            boolean fp = e == mcI.player && mcI.options.getCameraType().isFirstPerson();
            double hd = fp ? 1.3 : 2.5;
            Vec3 hang = fp ? eye.add(fx * hd + fz * 0.5, 0.36, fz * hd - fx * 0.5) : eye.add(fx * hd, 0.62, fz * hd);
            Vec3 from = hand(e, partial).add(fx * 0.6, 0.5, fz * 0.6);
            double rise = 1 - Math.pow(1 - clamp((t - 220) / RISE_MS), 3);
            Vec3 at = from.add(hang.subtract(from).scale(rise));
            double fade = 1;
            if (et >= 0) {
                if (s.natural) {
                    double q = clamp(et / DROP_MS);
                    at = at.add(new Vec3(feet.x, gy + 0.2, feet.z).subtract(at).scale(q * q));
                    fade = 1 - clamp((et - DROP_MS) / 60);
                } else {
                    fade = 1 - clamp(et / 500);
                    at = at.add(0, -0.6 * (1 - fade), 0);
                }
            }
            // Burns: every half second of the moon
            int burns = et < 0 ? (int) Math.floor(Math.max(0, t - 200) / BURN_MS) : s.burns;
            double bt = et < 0 ? (t - 200) - burns * BURN_MS : 1000;
            if (burns > s.burns) {
                s.burns = burns;
                level.playLocalSound(feet.x, feet.y + 1, feet.z, SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 0.25f, 0.5f, false);
                Vec3 h = feet.add(0, e.getBbHeight() * 0.55, 0);
                for (int i = 0; i < 6; i++) {
                    MOTES.add(new Mote(h.add((rnd() - 0.5) * 0.4, 0, (rnd() - 0.5) * 0.4), new Vec3((rnd() - 0.5) * 0.8, 0.4 + rnd() * 0.6,
                            (rnd() - 0.5) * 0.8), now, 500 + rnd() * 200, 8, PX * (float) (0.9 + rnd() * 0.4), BLOOD_RAMP));
                }
            }
            float throb = (float) (bt < 160 ? 1 - bt / 160 : 0);
            if (rise > 0.02 && fade > 0) {
                Vector3f c = rel(at, cam);
                float nm = near(c);
                int r = 7;
                float mp = (float) (0.055 * (hd / 2.5) * (0.6 + 0.4 * rise) * (1 + 0.08 * throb));
                for (int j = -r; j < r; j++) {
                    for (int i = -r; i < r; i++) {
                        int col = moonPixel(i, j, r, throb);
                        if (col < 0) continue;
                        if (fade < 1 && h32(i + 20, j + 20, 13) > fade) continue;
                        int cc = col;
                        Vector3f p = new Vector3f(c).add(new Vector3f(right).mul((i + 0.5f) * mp)).add(new Vector3f(up).mul((j + 0.5f) * mp));
                        pixels.add(() -> PixelCanvas.square(buffers, m0, p, right, up, mp, cc));
                    }
                }
                float ga = (float) ((0.26 + 0.3 * throb) * fade * rise) * nm;
                glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, (float) (0.95 * hd / 2.5), 0, LIGHT, ga));
                if (t < 220 + RISE_MS) {
                    float sa = (float) (0.4 * (1 - rise)) * nm;
                    Vector3f a0 = rel(from, cam);
                    streak.add(() -> SoftFx.streak(out[0], m0, a0, c, view, 0.12f, HOT, sa));
                }
                if (throb > 0) {
                    float fa = 0.35f * throb * nm;
                    flash.add(() -> SoftFx.billboard(out[0], m0, c, right, up, (float) (0.5 * hd / 2.5), 0, PALE, fa));
                }
            }
            // On the ground under the caster: a dark ring, and a thin ring running out on each burn
            if (et < 0 && t > 200) {
                double ring = clamp((t - 200) / 300);
                int n = 40;
                for (int i = 0; i < n; i++) {
                    if ((i * 7) % 5 == 0) continue;
                    double a = Math.PI * 2 * i / n + now / 4000, rr = 0.95 + 0.05 * Math.sin(i * 1.7);
                    if (i / (double) n > ring) continue;
                    int col = i % 3 == 0 ? DEEP : BLACK;
                    Vector3f p = rel(feet.x + Math.cos(a) * rr, gy + 0.03, feet.z + Math.sin(a) * rr, cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, p, flatR, flatU, PX, col));
                }
                if (bt < 300) {
                    double q = bt / 300, rr = 0.4 + 1.1 * q;
                    for (int i = 0; i < 32; i++) {
                        if ((i + burns) % 4 == 0) continue;
                        double a = Math.PI * 2 * i / 32;
                        int col = q < 0.4 ? HOT : CRIMSON;
                        Vector3f p = rel(feet.x + Math.cos(a) * rr, gy + 0.035, feet.z + Math.sin(a) * rr, cam);
                        pixels.add(() -> PixelCanvas.square(buffers, m0, p, flatR, flatU, PX, col));
                    }
                }
                if (now >= s.nextMote) {
                    s.nextMote = now + 60;
                    double a = rnd() * Math.PI * 2, rr = 0.3 + rnd() * 0.7;
                    MOTES.add(new Mote(new Vec3(feet.x + Math.cos(a) * rr, gy + 0.1, feet.z + Math.sin(a) * rr), new Vec3(0, 0.5 + rnd() * 0.5, 0),
                            now, 700 + rnd() * 400, -0.3, PX * 0.9f, MOTE_RAMP));
                }
            }
            // The burst
            if (s.natural && et >= DROP_MS && !s.burst) {
                s.burst = true;
                s.dropAt = new Vec3(feet.x, gy, feet.z);
                RINGS.add(new double[] {feet.x, gy, feet.z, now});
                level.playLocalSound(feet.x, gy, feet.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.35f, 1.6f, false);
                level.playLocalSound(feet.x, gy, feet.z, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.PLAYERS, 0.9f, 0.5f, false);
                int n = 14;
                for (int i = 0; i < n; i++) {
                    double a = Math.PI * 2 * (i + rnd() * 0.4) / n, rr = 1.8 + rnd() * 1.5;
                    double x = feet.x + Math.cos(a) * rr, z = feet.z + Math.sin(a) * rr;
                    s.thorns.add(new Thorn(new Vec3(x, ground(level, e, x, gy + 0.6, z), z), Math.cos(a), Math.sin(a),
                            (float) (0.9 + 0.5 * rnd() + 0.3 * (1 - (rr - 1.8) / 1.5)), (rr - 1.8) / 1.5 * 90));
                }
                for (int i = 0; i < 24; i++) {
                    double a = rnd() * Math.PI * 2, sp = 1.5 + rnd() * 2.5;
                    MOTES.add(new Mote(s.dropAt.add(0, 0.1, 0), new Vec3(Math.cos(a) * sp, 1.6 + rnd() * 2, Math.sin(a) * sp), now, 500 + rnd() * 300,
                            9, PX * (float) (1 + rnd() * 0.6), BLOOD_RAMP));
                }
            }
            if (s.burst) {
                double bt2 = et - DROP_MS;
                if (bt2 < 140) {
                    Vector3f c = rel(s.dropAt.add(0, 0.4, 0), cam);
                    float q = (float) (bt2 / 140), nm = near(c);
                    flash.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.9f, 0, PALE, 0.6f * (1 - q) * nm));
                    glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 1.8f, 0, LIGHT, 0.4f * (1 - q) * nm));
                }
                for (Thorn th : s.thorns) {
                    double tt = bt2 - th.delay();
                    if (tt < 0) continue;
                    double rs = 1 - Math.pow(1 - clamp(tt / 80), 3);
                    double mq = clamp((tt - THORN_HOLD) / MELT_MS);
                    if (mq >= 1) continue;
                    double l = Math.toRadians(24 + 8 * mq);
                    Vector3f o = new Vector3f((float) th.outX(), 0, (float) th.outZ());
                    Vector3f u = new Vector3f(0, (float) Math.cos(l), 0).add(new Vector3f(o).mul((float) Math.sin(l)));
                    Vector3f f = new Vector3f(0, (float) -Math.sin(l), 0).add(new Vector3f(o).mul((float) Math.cos(l)));
                    Vector3f rr = new Vector3f(u).cross(f).normalize();
                    float sz = th.size(), height = sz * 0.95f;
                    float down = (float) ((1 - rs) * height + 0.1f * sz + mq * mq * 0.9 * height);
                    Vector3f origin = rel(th.base(), cam).sub(new Vector3f(u).mul(down));
                    Matrix4f frame = FxMesh.frame(origin, rr, u, f, sz);
                    float fat = (float) (1 + 0.25 * mq);
                    int tint = tt < 50 ? 0xFFFFFF : lerp(0xFFFFFF, 0x905060, (float) mq);
                    meshes.add(() -> THORN.part(out[0], m0, frame, "thorn", null, null, fat, (float) (1 - 0.3 * mq), fat, tint));
                    if (tt < 130) {
                        Vector3f b0 = rel(th.base(), cam), tip = new Vector3f(b0).add(new Vector3f(u).mul(height * (float) rs));
                        float a = (float) (0.5 * (1 - tt / 130)) * near(b0);
                        streak.add(() -> SoftFx.streak(out[0], m0, b0, tip, view, 0.18f * sz, HOT, a));
                    }
                    if (mq > 0 && mq < 0.8 && rnd() < 0.25) {
                        MOTES.add(new Mote(th.base().add(0, 0.05 + rnd() * height * 0.5, 0), new Vec3((rnd() - 0.5) * 0.4, 0, (rnd() - 0.5) * 0.4),
                                now, 400, 6, PX, DRIP_RAMP));
                    }
                }
            }
        }

        // ------------------------------------------------ burst rings: a crescent shock across the ground
        for (Iterator<double[]> it = RINGS.iterator(); it.hasNext();) {
            double[] r = it.next();
            double t = now - r[3];
            if (t > 700) {
                it.remove();
                continue;
            }
            double q = clamp(t / 260), rr = 0.4 + (BURST_RADIUS - 0.4) * (1 - Math.pow(1 - q, 2));
            int n = 96;
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                // Thick on one side, thin on the other: a crescent
                double w = 0.5 + 0.5 * Math.cos(a - 0.8);
                if (t > 260 && (i * 7 % 10) < (t - 260) / 44) continue;
                for (int k = 0; k <= (int) (w * 3); k++) {
                    double rk = rr - k * PX;
                    int col = k == 0 ? (t < 120 ? PALE : HOT) : k == 1 ? CRIMSON : DEEP;
                    Vector3f p = rel(r[0] + Math.cos(a) * rk, r[1] + 0.04, r[2] + Math.sin(a) * rk, cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, p, flatR, flatU, PX, col));
                }
            }
            if (t < 300) {
                float a = (float) (0.2 * (1 - t / 300));
                Vector3f g = rel(r[0], r[1] + 0.05, r[2], cam);
                float rad = (float) rr;
                glow.add(() -> SoftFx.quad(out[0], m0, g, new Vector3f(rad, 0, 0), new Vector3f(0, 0, rad), LIGHT, a));
            }
        }

        // ------------------------------------------------ lifesteal threads
        for (Iterator<Thread> it = THREADS.iterator(); it.hasNext();) {
            Thread th = it.next();
            double t = now - th.start();
            Entity e = level.getEntity(th.caster());
            if (e == null || t > 700) {
                it.remove();
                continue;
            }
            Vec3 to = e.getPosition(partial).add(0, e.getBbHeight() * 0.6, 0), from = th.from();
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == e && mc.options.getCameraType().isFirstPerson()) {
                // In our own eyes: into the blade, just ahead and below
                Vec3 lk = e.getViewVector(partial);
                to = e.getEyePosition(partial).add(lk.scale(1.3)).add(0, -0.5, 0);
            }
            Vec3 mid = from.add(to).scale(0.5).add(0, 0.6 + 0.3 * h32(th.salt(), 1, 5), 0);
            for (int i = 0; i < 6; i++) {
                double q = (t - 50 * i) / 380;
                if (q < 0 || q > 1) continue;
                for (int j = 0; j < 3; j++) {
                    double qq = Math.max(0, q - j * 0.05), a = 1 - qq;
                    Vec3 p = from.scale(a * a).add(mid.scale(2 * a * qq)).add(to.scale(qq * qq));
                    Vector3f v = rel(p, cam);
                    float nm = near(v);
                    if (nm <= 0) continue;
                    int col = j == 0 ? (q < 0.8 ? HOT : PALE) : j == 1 ? CRIMSON : DEEP;
                    float sz = PX * (j == 0 ? 1.1f : 0.8f) * (0.3f + 0.7f * nm);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, v, right, up, sz, col));
                    if (j == 0 && i % 2 == 0) glow.add(() -> SoftFx.billboard(out[0], m0, v, right, up, 0.12f, 0, LIGHT, 0.3f * nm));
                }
            }
            if (t > 380 && t < 560) {
                Vector3f c = rel(to, cam);
                float q = (float) ((t - 380) / 180), nm = near(c);
                glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.35f, 0, LIGHT, 0.3f * (1 - q) * nm));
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
            out[0] = THORN.begin(buffers);
            meshes.forEach(Runnable::run);
            THORN.end(buffers);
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
