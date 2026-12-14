package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.CameraShakeState;
import com.stardew.craft.client.weapon.firstperson.DarkSwordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import com.stardew.craft.combat.skill.handler.DarkSwordBloodMoonSkillHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The dark sword's blood moon harvest, in the world. Presentation only: the server burns the
 * caster's blood every half second for four seconds, then strikes everything within its reach.
 *
 * <p><b>The summoning.</b> The blade is drawn across the palm and raised; blood runs up from its tip
 * in a stream to a point ahead and high, where a black disc opens. A diamond-ring flash breaks at its
 * limb and the eclipse bleeds into a blood moon ({@code blood_moon}): a cratered sphere whose face is
 * always turned to the viewer, blood running from it in three strands, a broken ring of jade shards
 * turning round it, a corona of pixel rays and crimson glow behind. Under the caster a sigil draws
 * itself round to the strike's reach: two rings, an inner ring, eight spokes and eight moon-phase
 * glyphs, from the thinnest crescent to the full moon.
 *
 * <p><b>The debt.</b> Every burn of the caster's blood: a heartbeat; the moon throbs and its corona
 * flares; blood is drawn up from the caster to the moon in a string of drops; the next glyph lights
 * and its phase fills in; the band between the rings fills round like a clock; a jade fang
 * ({@code blood_fang}) breaks out of the ground beside that glyph. Blood rains thinly from the moon
 * onto the sigil all the while.
 *
 * <p><b>The harvest.</b> With the eighth burn the moon falls into the caster as they wind up; at the
 * strike it opens into a crescent ({@code blood_scythe}) as wide as the reach that sweeps one and a
 * quarter turns round the caster at waist height, leaving a burning arc; a shock runs out over the
 * ground and through the frame; the fangs burst into jade splinters and blood geysers; blood thorns
 * ({@code dark_thorn}) stab out leaning away; the sigil flares and burns away from the rim inward;
 * mist and drying pools stay a moment. Cut short, the eclipse closes over the moon and it sinks; the
 * fangs sink back.
 */
public final class BloodMoonFx {
    private static final FxMesh FANG = new FxMesh("blood_fang"),
            THORN = new FxMesh("dark_thorn");
    private static final int PALE = 0xFFE2C4, HOT = 0xFF6A5A, CRIMSON = 0xC8182E, DEEP = 0x6E0A1C, BLACK = 0x2A0A14,
            JADE_W = 0xE4FBE8, JADE = 0x72C29E, JADE_D = 0x2E6E60;
    private static final float PX = 1 / 16f;
    private static final double BURN_MS = DarkSwordBloodMoonSkillHandler.BURN_INTERVAL_TICKS * 50.0,
            HANG = DarkSwordBloodMoonSkillHandler.ACTIVE_DURATION_TICKS * 50.0, IMPACT = HANG + 50, PLUNGE = 410,
            SWEEP = 300, END = IMPACT + 1900, SWEEP_Y = 0.4;
    private static final int BURNS = DarkSwordBloodMoonSkillHandler.ACTIVE_DURATION_TICKS / DarkSwordBloodMoonSkillHandler.BURN_INTERVAL_TICKS;
    private static final float RS = DarkSwordBloodMoonSkillHandler.BURST_RADIUS;
    private static final Vector3f FLAT_R = new Vector3f(1, 0, 0), FLAT_U = new Vector3f(0, 0, 1);
    private static final int[] BLOOD = {PALE, HOT, CRIMSON, DEEP}, DRIP = {HOT, CRIMSON, CRIMSON, DEEP}, SHARD = {JADE_W, JADE, JADE, JADE_D},
            MIST = {CRIMSON, DEEP, BLACK};

    private static final class State {
        final int caster;
        final double start, front;
        final long id;
        double end = -1, last, nextRain, nextDrip, nextMote;
        boolean cancelled, clip, impacted, shattered, rang;
        int heard;
        @Nullable Vec3 moon, centre;
        double gy;
        final List<Thorn> thorns = new ArrayList<>();

        State(int caster, double start, double front, long id) {
            this.caster = caster;
            this.start = start;
            this.front = front;
            this.id = id;
            this.last = start;
            this.nextRain = start + 900;
            this.nextDrip = start + 900;
            this.nextMote = start + 300;
        }
    }

    private record Thorn(Vec3 base, double outX, double outZ, float size, double delay) {}

    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp, boolean flat) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    private static final List<GalaxyShockPost.Shock> SHOCKS = new ArrayList<>();
    private static final List<double[]> SHOCK_AT = new ArrayList<>();
    private static long seed = 71, ids;

    private BloodMoonFx() {}

    public static void clear() {
        STATES.clear();
        MOTES.clear();
        SHOCK_AT.clear();
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    // ---------------------------------------------------------------- events

    /** The server started or ended a blood moon. */
    public static void state(ClientLevel level, int caster, boolean active, double now) {
        State s = STATES.get(caster);
        if (active) {
            if (s != null && !s.cancelled && now - s.start < HANG + 200) return;
            Entity e = level.getEntity(caster);
            double yaw = e == null ? 0 : Math.toRadians(e.getYRot());
            // Facing (-sin yaw, cos yaw): the angle a with direction (sin a, cos a)
            double front = Math.atan2(-Math.sin(yaw), Math.cos(yaw));
            STATES.put(caster, new State(caster, now, front, ++ids));
            if (e != null) {
                play(level, e.position().add(0, 1, 0), SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.7f, 0.55f);
                play(level, e.position().add(0, 1, 0), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, 0.5f, 0.6f);
            }
        } else if (s != null && s.end < 0 && now - s.start < HANG - 300) {
            s.end = now;
            s.cancelled = true;
            Entity e = level.getEntity(caster);
            if (e != null) play(level, e.position().add(0, 2, 0), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.6f, 0.6f);
        }
    }

    /** The frame's shocks, for the post pass: the harvest's strikes, without the pale wash. */
    public static List<GalaxyShockPost.Shock> shocks(double now) {
        List<GalaxyShockPost.Shock> out = new ArrayList<>();
        for (Iterator<double[]> it = SHOCK_AT.iterator(); it.hasNext();) {
            double[] s = it.next();
            float age = (float) (now - s[3]) + 90;
            if (age > 420) {
                it.remove();
                continue;
            }
            if (age >= 90) out.add(new GalaxyShockPost.Shock(new Vec3(s[0], s[1], s[2]), age, 1.25f));
        }
        return out;
    }

    // ---------------------------------------------------------------- helpers

    private static void play(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    private static double ground(ClientLevel level, @Nullable Entity actor, double x, double y, double z) {
        BlockHitResult hit = WeaponGroundContact.find(level, actor, new Vec3(x, y, z));
        return hit == null ? y - 0.6 : hit.getLocation().y;
    }

    private static Vec3 hand(Entity e, float partial) {
        double yaw = Math.toRadians((e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()));
        Vec3 p = e.getPosition(partial);
        return p.add(-Math.cos(yaw) * 0.38 - Math.sin(yaw) * 0.25, e.getBbHeight() * 0.48, -Math.sin(yaw) * 0.38 + Math.cos(yaw) * 0.25);
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    private static float near(Vector3f fromEye) {
        return (float) Math.max(0, Math.min(1, (fromEye.length() - 0.45) / 0.8));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double easeOut(double x) {
        x = clamp(x);
        return 1 - Math.pow(1 - x, 3);
    }

    private static double easeBack(double x) {
        x = clamp(x);
        double c = 1.9;
        return 1 + (c + 1) * Math.pow(x - 1, 3) + c * Math.pow(x - 1, 2);
    }

    private static int lerp(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * f);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * f);
        int c = Math.round((a & 255) + ((b & 255) - (a & 255)) * f);
        return r << 16 | g << 8 | c;
    }

    /** Where moon seal k (1..8) lies: clockwise from the caster's front, seen from above. */
    private static Vec3 seal(State s, int k) {
        return dir(s.front - k * Math.PI * 2 / BURNS);
    }

    /** The moon sprite's drip tips, as fractions of its size right of and below its middle (原画/moon.py DRIPS2). */
    private static final double[][] DRIP_TIPS = {{(9 - 19.5) / 40, 23.0 / 40}, {(15 - 19.5) / 40, 35.0 / 40},
            {(23 - 19.5) / 40, 30.0 / 40}, {(30 - 19.5) / 40, 22.0 / 40}};

    /**
     * Draws a pixel sprite as a billboard: centred on grid point (cx, cy), turned by {@code turn}, only the pixels within
     * {@code reach} grid pixels of the centre; {@code shift} maps palette letters to brighter ones in pairs; colours
     * multiplied by {@code tint}.
     */
    private static void sprite(List<Runnable> into, MultiBufferSource buffers, Matrix4f m0, @Nullable BloodMoonArt.Sprite sp,
            Vector3f centre, Vector3f r, Vector3f u, float ps, float cx, float cy, float turn, float reach, @Nullable String shift,
            int tint) {
        if (sp == null) return;
        float c = (float) Math.cos(turn), sn = (float) Math.sin(turn);
        Vector3f R = new Vector3f(r).mul(c).add(new Vector3f(u).mul(sn)), U = new Vector3f(u).mul(c).sub(new Vector3f(r).mul(sn));
        Vector3f C = new Vector3f(centre);
        float reach2 = reach * reach;
        into.add(() -> {
            Vector3f p = new Vector3f();
            for (int i = 0; i < sp.ch.length; i++) {
                float dx = sp.x[i] - cx, dy = cy - sp.y[i];
                if (dx * dx + dy * dy > reach2) continue;
                char ch = sp.ch[i];
                if (shift != null) {
                    int k = shift.indexOf(ch);
                    if (k >= 0 && k % 2 == 0) ch = shift.charAt(k + 1);
                }
                int col = mul(BloodMoonArt.rgb(ch), tint);
                p.set(C).add(R.x * dx * ps + U.x * dy * ps, R.y * dx * ps + U.y * dy * ps, R.z * dx * ps + U.z * dy * ps);
                PixelCanvas.square(buffers, m0, p, R, U, ps, col);
            }
        });
    }

    private static int mul(int a, int b) {
        if (b == 0xFFFFFF) return a;
        return ((a >> 16 & 255) * (b >> 16 & 255) / 255) << 16 | ((a >> 8 & 255) * (b >> 8 & 255) / 255) << 8 | (a & 255) * (b & 255) / 255;
    }

    private static Vec3 dir(double a) {
        return new Vec3(Math.sin(a), 0, Math.cos(a));
    }

    // ---------------------------------------------------------------- render

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(right).cross(up);
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), streak = new ArrayList<>(), spikes = new ArrayList<>(),
                star = new ArrayList<>(), smoke = new ArrayList<>(), pixels = new ArrayList<>(), moons = new ArrayList<>(),
                scythes = new ArrayList<>(), fangs = new ArrayList<>(), thorns = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();

        for (Iterator<State> it = STATES.values().iterator(); it.hasNext();) {
            State s = it.next();
            double t = now - s.start, dt = Math.max(0, now - s.last);
            s.last = now;
            double ct = s.cancelled ? now - s.end : -1;
            Entity e = level.getEntity(s.caster);
            if (t > END || (s.cancelled && ct > 800) || (e == null && !s.impacted)) {
                it.remove();
                continue;
            }
            boolean fp = e != null && e == mc.player && mc.options.getCameraType().isFirstPerson();
            // Where things are: the sigil round the caster's feet until the harvest, then where it struck
            if (!s.impacted && e != null) {
                Vec3 feet = e.getPosition(partial);
                s.gy = ground(level, e, feet.x, feet.y + 0.6, feet.z);
                s.centre = new Vec3(feet.x, s.gy, feet.z);
            }
            Vec3 c = s.centre;
            if (c == null) continue;
            double fx = Math.sin(s.front), fz = Math.cos(s.front);
            Vec3 eye = e != null ? e.getEyePosition(partial) : c.add(0, 1.6, 0);
            Vec3 look = e != null ? e.getViewVector(partial) : new Vec3(fx, 0, fz);
            double ll = Math.hypot(look.x, look.z);
            double lx = ll < 1e-3 ? fx : look.x / ll, lz = ll < 1e-3 ? fz : look.z / ll;
            float moonSize = fp ? 2.9f : 2.6f;
            Vec3 hangAt = fp ? eye.add(lx * 8.5 + lz * 3.4, 2.8, lz * 8.5 - lx * 3.4) : eye.add(lx * 4.5, 1.3, lz * 4.5);
            if (s.moon == null) s.moon = hangAt;
            else s.moon = s.moon.add(hangAt.subtract(s.moon).scale(Math.min(1, dt / 140)));
            Vec3 tip = e == null ? c.add(0, 2.2, 0) : fp ? eye.add(lx * 0.95 - lz * 0.22, 0.55, lz * 0.95 + lx * 0.22) : hand(e, partial).add(0, 1.1, 0);
            Vec3 chest = e == null ? c.add(0, 1.2, 0) : fp ? eye.add(lx * 0.7, -0.55, lz * 0.7) : c.add(0, 1.2, 0);
            int burns = s.cancelled ? (int) Math.min(BURNS, Math.floor((s.end - s.start) / BURN_MS)) : (int) Math.min(BURNS, Math.floor(t / BURN_MS));
            double sinceBurn = t - burns * BURN_MS;
            float throb = burns > 0 && sinceBurn < 180 && !s.cancelled ? (float) (1 - sinceBurn / 180) : 0;

            // Heartbeats, each burn once
            while (s.heard < burns && !s.cancelled) {
                s.heard++;
                if (e != null) {
                    play(level, chest, SoundEvents.WARDEN_HEARTBEAT, 1.0f, 0.75f + 0.05f * s.heard);
                    play(level, s.moon, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.25f, 0.5f + 0.06f * s.heard);
                    Vec3 fb = c.add(seal(s, s.heard).scale(RS + 0.25));
                    play(level, fb, SoundEvents.AMETHYST_BLOCK_BREAK, 0.6f, 0.6f);
                    for (int i = 0; i < 8; i++) {
                        double a = rnd() * Math.PI * 2, sp = 0.6 + rnd() * 1.2;
                        MOTES.add(new Mote(fb.add(0, 0.1, 0), new Vec3(Math.cos(a) * sp, 2 + rnd() * 2, Math.sin(a) * sp), now, 380 + rnd() * 200,
                                14, PX * 0.9f, i % 2 == 0 ? SHARD : DRIP, false));
                    }
                }
            }

            // ------------------------------------------------ the moon
            double plungeT = t - (IMPACT - PLUNGE);
            if (!s.cancelled && !s.clip && plungeT >= 0) {
                s.clip = true;
                if (e != null) {
                    ThirdPersonBlade.skill(s.caster, "dark_sword", DarkSwordHands.HARVEST);
                    if (e == mc.player) DarkSwordHands.skill(DarkSwordHands.HARVEST);
                    play(level, s.moon, SoundEvents.WITHER_SHOOT, 0.35f, 0.5f);
                    play(level, s.moon, SoundEvents.TRIDENT_RIPTIDE_3, 0.6f, 0.6f);
                }
            }
            if (t >= 450 && t < IMPACT && !(s.cancelled && ct > 600)) {
                double grow = easeBack((t - 450) / 300);
                double size = moonSize * (0.25 + 0.75 * grow) * (1 + 0.08 * throb);
                Vec3 at = s.moon;
                double spin = 0;
                int tint;
                if (t < 620) tint = BLACK;
                else tint = lerp(0x501020, 0xFFFFFF, (float) ((t - 620) / 380));
                float corona = (float) clamp((t - 600) / 400);
                if (plungeT >= 0 && !s.cancelled) {
                    double q = Math.pow(clamp(plungeT / PLUNGE), 2.2);
                    at = s.moon.add(c.add(lx * 2.2, 0.7, lz * 2.2).subtract(s.moon).scale(q));
                    size *= 1 - (fp ? 0.8 : 0.5) * q;
                    spin = q * 5;
                    corona *= (float) (1 - 0.6 * q);
                    // the fall's trail
                    Vector3f a0 = rel(at, cam), a1 = rel(at.add(s.moon.subtract(at).scale(0.3)), cam);
                    float k = (float) (0.5 * clamp(plungeT / 120)) * near(a0);
                    float w = (float) size * 0.7f;
                    streak.add(() -> SoftFx.streak(out[0], m0, a1, a0, view, w, CRIMSON, k));
                    if (rnd() < 0.7) {
                        Vec3 p = at.add((rnd() - 0.5) * size * 0.6, (rnd() - 0.5) * size * 0.6, (rnd() - 0.5) * size * 0.6);
                        MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 0.6, 0.6, (rnd() - 0.5) * 0.6), now, 300 + rnd() * 200, 4, PX * 1.1f, BLOOD, false));
                    }
                }
                if (s.cancelled) {
                    double q = clamp(ct / 600);
                    tint = lerp(tint, BLACK, (float) Math.min(1, q * 2));
                    at = at.add(0, -1.2 * q * q, 0);
                    size *= 1 - 0.5 * q;
                    corona *= (float) (1 - q);
                }
                Vector3f mv = rel(at, cam);
                float nv = near(mv);
                if (nv > 0) {
                    Vector3f f = new Vector3f(mv).negate().normalize();
                    Vector3f u0 = new Vector3f(0, 1, 0);
                    Vector3f r = new Vector3f(u0).cross(f);
                    if (r.lengthSquared() < 1e-5f) r.set(1, 0, 0);
                    r.normalize();
                    Vector3f u = new Vector3f(f).cross(r).normalize();
                    Matrix4f frame = FxMesh.frame(mv, r, u, f, (float) size);
                    float sz = (float) size;
                    if (BloodMoonArt.ready()) {
                        // The hand-drawn moon (原画/moon.py, corona.py): an eclipse first, a thin ring of light round it and
                        // the diamond at its edge; then the blood moon shows through, its corona growing out and turning
                        float ps = sz / 40f;
                        float turn = (float) (Math.sin(t / 900) * 0.05 + spin);
                        boolean dark = t < 620 && !s.cancelled;
                        int mt = tint;
                        Vector3f back = new Vector3f(mv).add(new Vector3f(f).mul(-0.04f * sz));
                        Vector3f front = new Vector3f(mv).add(new Vector3f(f).mul(0.04f * sz));
                        if (dark) {
                            sprite(pixels, buffers, m0, BloodMoonArt.eclipse, mv, r, u, ps, 19.5f, 19.5f, turn, 99, null, 0xFFFFFF);
                            sprite(pixels, buffers, m0, BloodMoonArt.coronaThin, back, r, u, ps, 43.5f, 43.5f, turn, 99, null, 0xFFFFFF);
                        } else {
                            sprite(pixels, buffers, m0, BloodMoonArt.moon, mv, r, u, ps, 19.5f, 19.5f, turn, 99, null, mt);
                            if (corona > 0) {
                                float reach = 22 + 32 * corona;
                                boolean hot = throb > 0.35f;
                                float ct2 = (float) (t / 4000 + spin);
                                float cs = ps * (1 + 0.06f * throb);
                                sprite(pixels, buffers, m0, BloodMoonArt.corona, back, r, u, cs, 43.5f, 43.5f, ct2, reach,
                                        hot ? "bkBbdB" : null, mt);
                            }
                        }
                        // the diamond ring as the eclipse breaks
                        if (t >= 590 && t < 800) {
                            float k = (float) (1 - (t - 590) / 210);
                            Vector3f limb = new Vector3f(front).add(new Vector3f(r).mul(15.5f * ps)).add(new Vector3f(u).mul(15.5f * ps));
                            sprite(pixels, buffers, m0, BloodMoonArt.diamond, limb, r, u, ps * (0.8f + 0.6f * k), 4, 4, 0, 99, null, 0xFFFFFF);
                            flash.add(() -> SoftFx.billboard(out[0], m0, limb, right, up, 0.35f * sz, 0, PALE, 0.7f * k));
                            star.add(() -> SoftFx.billboard(out[0], m0, limb, right, up, 0.8f * sz, (float) (t / 300), PALE, 0.5f * k));
                        }
                    }
                    // light behind it, only to carry the pixels
                    if (corona > 0) {
                        float flare = throb;
                        float g1 = (0.2f + 0.12f * flare) * corona, g2 = (0.1f + 0.15f * flare) * corona;
                        Vector3f gb = new Vector3f(mv).add(new Vector3f(f).mul(-0.3f * sz));
                        glow.add(() -> SoftFx.billboard(out[0], m0, gb, right, up, 1.9f * sz, 0, CRIMSON, g1));
                        glow.add(() -> SoftFx.billboard(out[0], m0, gb, right, up, 1.1f * sz, 0, HOT, g2));
                    }
                }
                if (t >= 590 && !s.rang && !s.cancelled) {
                    s.rang = true;
                    play(level, at, SoundEvents.BELL_RESONATE, 0.7f, 0.55f);
                    play(level, at, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 0.5f, 0.5f);
                }
                // Drips from the moon, falling
                if (t > 900 && plungeT < 0 && !s.cancelled && now >= s.nextDrip) {
                    s.nextDrip = now + 220 + rnd() * 260;
                    double[] dt0 = DRIP_TIPS[(int) (rnd() * DRIP_TIPS.length)];
                    Vec3 rgt = new Vec3(-lz, 0, lx);
                    Vec3 p = at.add(rgt.scale(dt0[0] * size)).add(0, -dt0[1] * size, 0);
                    MOTES.add(new Mote(p, new Vec3(0, -0.4, 0), now, 900, 14, PX * 1.2f, DRIP, false));
                }
            }

            // ------------------------------------------------ the blood beam at the summoning
            if (t >= 360 && t < 1050 && !s.cancelled) {
                float k = (float) (Math.min(1, (t - 360) / 120) * clamp((1050 - t) / 250));
                Vec3 m = s.moon;
                Vector3f a0 = rel(tip, cam), a1 = rel(m, cam);
                float kn = k * near(a0);
                streak.add(() -> SoftFx.streak(out[0], m0, a0, a1, view, 0.18f, CRIMSON, 0.35f * kn));
                streak.add(() -> SoftFx.streak(out[0], m0, a0, a1, view, 0.06f, PALE, 0.25f * kn));
                int drops = 16;
                for (int i = 0; i < drops; i++) {
                    double fr = ((t - 360) / 380 + i / (double) drops) % 1;
                    if (t - 360 < i * 380.0 / drops) continue;
                    Vec3 p = tip.add(m.subtract(tip).scale(fr)).add(Math.sin(fr * 9 + i) * 0.05, 0, Math.cos(fr * 9 + i) * 0.05);
                    Vector3f pv = rel(p, cam);
                    float nn = near(pv);
                    if (nn <= 0) continue;
                    int col = i % 3 == 0 ? PALE : i % 3 == 1 ? HOT : CRIMSON;
                    float ps = PX * (1.3f - 0.4f * (float) fr) * nn;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, pv, right, up, ps, col));
                }
            }

            // ------------------------------------------------ the tethers: blood drawn up on each burn
            if (!s.cancelled && burns > 0 && sinceBurn < 460 && t < IMPACT - PLUNGE) {
                Vec3 m = s.moon.add(0, -0.4 * moonSize, 0);
                float k = (float) (1 - sinceBurn / 460);
                Vector3f a0 = rel(chest, cam), a1 = rel(m, cam);
                float kn = k * Math.max(0.3f, near(a0));
                streak.add(() -> SoftFx.streak(out[0], m0, a0, a1, view, 0.1f, CRIMSON, 0.3f * kn));
                for (int i = 0; i < 9; i++) {
                    double fr = clamp((sinceBurn - i * 22) / 300);
                    if (fr <= 0 || fr >= 1) continue;
                    Vec3 p = chest.add(m.subtract(chest).scale(fr)).add(0, Math.sin(fr * Math.PI) * 0.35, 0);
                    Vector3f pv = rel(p, cam);
                    float nn = near(pv);
                    if (nn <= 0) continue;
                    int col = i == 0 ? PALE : i < 4 ? HOT : CRIMSON;
                    float ps = PX * 1.3f * nn;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, pv, right, up, ps, col));
                }
            }

            // ------------------------------------------------ the sigil
            double ti = t - IMPACT;
            float fade = s.cancelled ? (float) (1 - clamp(ct / 600)) : 1;
            double drawn = clamp((t - 250) / 850);
            double burnAway = s.impacted ? clamp((ti - 90) / 750) : 0;
            boolean flare = s.impacted && ti < 90;
            if (fade > 0 && drawn > 0 && burnAway < 1) {
                double gy = c.y + 0.06;
                double fill = s.cancelled ? burns / (double) BURNS : clamp(t / HANG);
                // The hand-drawn sigil (原画/sigil.py): seen from above with the caster's front up, drawn round clockwise,
                // the rune band filling like a clock, each moon seal lighting on its burn
                if (BloodMoonArt.ready()) {
                    BloodMoonArt.Sigil g = BloodMoonArt.sigil;
                    float gs = RS / g.outer * fade;
                    Vec3 fw = dir(s.front), rw = dir(s.front - Math.PI / 2);
                    Vector3f F = new Vector3f((float) fw.x, 0, (float) fw.z), Rt = new Vector3f((float) rw.x, 0, (float) rw.z);
                    Vector3f o0 = rel(new Vec3(c.x, gy + 0.02, c.z), cam);
                    float step = RS / g.outer;
                    boolean hot = throb > 0.3f, impacted = s.impacted;
                    pixels.add(() -> {
                        Vector3f pos = new Vector3f(), T = new Vector3f(), O = new Vector3f();
                        for (int i = 0; i < g.part.length; i++) {
                            float tu = g.turn[i];
                            if (tu > drawn) continue;
                            double rf = g.radius[i] / g.outer;
                            if (rf > 1 - burnAway) continue;
                            char part = g.part[i], ch;
                            int k = g.seal[i];
                            if (flare) ch = "OrLWXG".indexOf(part) >= 0 ? '1' : 'k';
                            else switch (part) {
                                case 'O' -> ch = hot ? 'k' : 'b';
                                case 'o', 'V' -> ch = 'd';
                                case 'I' -> ch = tu <= fill ? 'B' : 'd';
                                case 'R' -> ch = tu <= fill ? 'b' : 'd';
                                case 'r' -> ch = tu <= fill ? (fill - tu < 0.015 ? 'w' : 'k') : 'B';
                                case 'S' -> {
                                    int sk = Math.round(tu * BURNS);
                                    ch = (sk == 0 ? BURNS : sk) <= burns ? 'k' : 'd';
                                }
                                case 'T' -> ch = 'B';
                                case 'X' -> ch = hot ? 'w' : 'k';
                                default -> {
                                    boolean on = k <= burns;
                                    double since = t - k * BURN_MS;
                                    if (!on) {
                                        if (part != 'G') continue;
                                        ch = 'B';
                                    } else if (since < 120) ch = part == 'U' ? 'd' : 'w';
                                    else ch = switch (part) {
                                        case 'G' -> 'b';
                                        case 'L' -> 'k';
                                        case 'M' -> 'b';
                                        case 'U' -> '8';
                                        default -> 'w';
                                    };
                                }
                            }
                            int col = BloodMoonArt.rgb(ch);
                            if (!flare && drawn < 1 && tu > drawn - 0.025) col = HOT;
                            if (impacted && rf > 1 - burnAway - 0.08) col = BLACK;
                            float ca = g.ca[i], sa = g.sa[i];
                            pos.set(o0).add(Rt.x * g.x[i] * step + F.x * g.y[i] * step, 0, Rt.z * g.x[i] * step + F.z * g.y[i] * step);
                            T.set(Rt.x * ca - F.x * sa, 0, Rt.z * ca - F.z * sa);
                            O.set(Rt.x * sa + F.x * ca, 0, Rt.z * sa + F.z * ca);
                            PixelCanvas.square(buffers, m0, pos, T, O, gs, col);
                        }
                    });
                }
                // a soft glow under each seal as it lights
                for (int k = 1; k <= Math.min(burns, BURNS) && !s.impacted; k++) {
                    double since = t - k * BURN_MS;
                    Vector3f gp = rel(c.add(seal(s, k).scale(2.375)).add(0, 0.05, 0), cam);
                    float ga = (float) ((since < 200 ? 0.45 * (1 - since / 200) : 0) + 0.12) * fade;
                    glow.add(() -> SoftFx.billboard(out[0], m0, gp, FLAT_R, FLAT_U, 0.9f, 0, CRIMSON, ga));
                }
                // the sigil's own dull glow, rising with the debt
                Vector3f cp = rel(c.add(0, 0.05, 0), cam);
                float ga = (float) ((0.06 + 0.1 * fill) * drawn * (1 - burnAway)) * fade + (flare ? 0.3f : 0);
                glow.add(() -> SoftFx.billboard(out[0], m0, cp, FLAT_R, FLAT_U, RS * 2.3f, 0, CRIMSON, ga));
                // a thin ring runs out on each burn
                if (!s.cancelled && burns > 0 && sinceBurn < 320 && !s.impacted) {
                    double rr = 1.0 + (RS - 1.0) * easeOut(sinceBurn / 320);
                    int n = (int) (rr * Math.PI * 2 / 0.1);
                    int col = sinceBurn < 120 ? HOT : CRIMSON;
                    for (int i = 0; i < n; i += 2) {
                        double a = i / (double) n * Math.PI * 2;
                        Vector3f p = rel(new Vec3(c.x + Math.sin(a) * rr, gy + 0.03, c.z + Math.cos(a) * rr), cam);
                        pixels.add(() -> PixelCanvas.square(buffers, m0, p, FLAT_R, FLAT_U, 0.07f, col));
                    }
                }
            }

            // ------------------------------------------------ the fangs
            for (int k = 1; k <= Math.min(burns, BURNS); k++) {
                double since = t - k * BURN_MS;
                if (s.impacted && ti > 120) break;
                Vec3 d = seal(s, k);
                Vec3 base = new Vec3(c.x + d.x * (RS + 0.3), c.y, c.z + d.z * (RS + 0.3));
                double rise = easeBack(since / 140);
                if (s.cancelled) rise *= 1 - clamp(ct / 500);
                if (rise <= 0.01) continue;
                double lean = Math.toRadians(10 + 6 * h32(k, 1, (int) s.id));
                Vector3f o = new Vector3f((float) d.x, 0, (float) d.z);
                Vector3f u = new Vector3f(0, (float) Math.cos(lean), 0).add(new Vector3f(o).mul((float) Math.sin(lean)));
                Vector3f f = new Vector3f(0, (float) -Math.sin(lean), 0).add(new Vector3f(o).mul((float) Math.cos(lean)));
                Vector3f rr = new Vector3f(u).cross(f).normalize();
                float sz = 1.45f + 0.25f * (float) h32(k, 2, (int) s.id);
                Vector3f origin = rel(base, cam).sub(new Vector3f(u).mul((float) ((1 - rise) * 0.75 * sz + 0.08)));
                Matrix4f frame = FxMesh.frame(origin, rr, u, f, sz);
                float glowUp = s.impacted ? (float) clamp(ti / 120) : 0;
                int tint = since < 90 ? 0xFFF0F0 : glowUp > 0 ? lerp(0xFFFFFF, 0xFFB0A0, glowUp) : 0xFFFFFF;
                Quaternionf twist = new Quaternionf().rotateY((float) (h32(k, 3, (int) s.id) * Math.PI));
                fangs.add(() -> FANG.part(out[0], m0, frame, "fang", new Vector3f(), twist, 1, 1, 1, tint));
                Vector3f top = new Vector3f(origin).add(new Vector3f(u).mul(0.7f * sz));
                float ga = (float) (0.16 + 0.3 * glowUp + (since < 160 ? 0.35 * (1 - since / 160) : 0)) * near(top);
                glow.add(() -> SoftFx.billboard(out[0], m0, top, right, up, 0.9f, 0, CRIMSON, ga));
                if (since >= 0 && since < 40) {
                    for (int i = 0; i < 3; i++) MOTES.add(new Mote(base.add(0, 0.05, 0), new Vec3((rnd() - 0.5) * 1.5, 1.5 + rnd(), (rnd() - 0.5) * 1.5),
                            now, 400, 12, PX * 0.9f, MIST, false));
                }
            }

            // ------------------------------------------------ the rain, and motes round the caster
            if (!s.cancelled && t > 900 && t < IMPACT - PLUNGE + 100) {
                while (s.nextRain < now) {
                    s.nextRain += 45 + rnd() * 50;
                    double a = rnd() * Math.PI * 2, rr = Math.sqrt(rnd()) * RS;
                    double h = 3.0 + rnd() * 1.5;
                    double gyR = c.y + 0.07;
                    double life = Math.sqrt(2 * h / 26) * 1000;
                    MOTES.add(new Mote(new Vec3(c.x + Math.sin(a) * rr, gyR + h, c.z + Math.cos(a) * rr), new Vec3(0, -2, 0), now - 0, life, 22,
                            PX * 1.0f, DRIP, false));
                    // where it lands: a splat lying flat, timed to the fall
                    MOTES.add(new Mote(new Vec3(c.x + Math.sin(a) * rr, gyR + 0.01, c.z + Math.cos(a) * rr), Vec3.ZERO, now + life, 500, 0,
                            PX * 1.6f, new int[] {HOT, CRIMSON, DEEP, BLACK}, true));
                }
                if (now >= s.nextMote) {
                    s.nextMote = now + 70;
                    double a = rnd() * Math.PI * 2, rr = 0.4 + rnd() * 1.2;
                    MOTES.add(new Mote(new Vec3(c.x + Math.sin(a) * rr, c.y + 0.1, c.z + Math.cos(a) * rr), new Vec3(0, 1.0 + rnd() * 0.8, 0),
                            now, 700 + rnd() * 400, -0.5, PX * 0.8f, BLOOD, false));
                }
            }

            // ------------------------------------------------ the harvest
            if (!s.cancelled && ti >= 0) {
                if (!s.impacted) {
                    s.impacted = true;
                    SHOCK_AT.add(new double[] {c.x, c.y + 0.9, c.z, now});
                    Vec3 cc = c.add(0, 1, 0);
                    play(level, cc, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.55f);
                    play(level, cc, SoundEvents.GENERIC_EXPLODE, 0.55f, 0.55f);
                    play(level, cc, SoundEvents.WARDEN_SONIC_BOOM, 0.35f, 0.7f);
                    if (mc.player != null && mc.player.position().distanceTo(c) < 16) CameraShakeState.kick(0.12f, 4, 0.2f);
                    // thorns round the sigil, leaning out
                    for (int i = 0; i < 18; i++) {
                        double a = s.front + (i + 0.5 * rnd()) / 18 * Math.PI * 2;
                        double rr = 1.9 + rnd() * 1.5;
                        double x = c.x + Math.sin(a) * rr, z = c.z + Math.cos(a) * rr;
                        s.thorns.add(new Thorn(new Vec3(x, ground(level, e, x, c.y + 0.6, z), z), Math.sin(a), Math.cos(a),
                                (float) (0.9 + 0.6 * rnd() + 0.4 * (rr - 1.9) / 1.5), 120 + (rr - 1.9) / 1.5 * 110));
                    }
                }
                // The crescent sweeps one and a quarter turns from the caster's right, through the front
                if (ti < SWEEP + 180) {
                    double rightA = s.front - Math.PI / 2;
                    double p = easeOut(ti / SWEEP);
                    double total = Math.PI * 2.5;
                    double phi = rightA + total * p;
                    float dim = (float) clamp((ti - SWEEP) / 180);
                    Vector3f at = rel(c.add(0, SWEEP_Y, 0), cam);
                    Vector3f fv = new Vector3f((float) Math.sin(phi), 0, (float) Math.cos(phi));
                    Vector3f uv = new Vector3f(0, 1, 0);
                    Vector3f rv = new Vector3f(uv).cross(fv).normalize();
                    float grow = 1 + 0.08f * dim;
                    int tint = lerp(0xFFFFFF, 0x6A2030, dim);
                    if (dim < 1 && BloodMoonArt.ready()) {
                        // the hand-drawn crescent (原画/scythe.py), flat, its edge outward and its long tip leading
                        BloodMoonArt.Scythe g = BloodMoonArt.scythe;
                        float ps = RS / 56f * grow;
                        Vec3 base = c.add(0, SWEEP_Y, 0);
                        Vector3f o0 = rel(base, cam);
                        scythes.add(() -> {
                            Vector3f pos = new Vector3f(), T = new Vector3f(), O = new Vector3f();
                            for (int i = 0; i < g.ch.length; i++) {
                                double a = phi + g.s[i] / 56.0;
                                float sa = (float) Math.sin(a), ca = (float) Math.cos(a);
                                float rr = g.r[i] * ps;
                                pos.set(o0).add(sa * rr, 0, ca * rr);
                                O.set(sa, 0, ca);
                                T.set(ca, 0, -sa);
                                PixelCanvas.square(buffers, m0, pos, T, O, ps, mul(BloodMoonArt.rgb(g.ch[i]), tint));
                            }
                        });
                    }
                    Vec3 edge = c.add(Math.sin(phi) * RS, SWEEP_Y, Math.cos(phi) * RS);
                    Vector3f ev = rel(edge, cam);
                    float ga = (float) (0.5 * (1 - dim)) * near(ev);
                    glow.add(() -> SoftFx.billboard(out[0], m0, ev, right, up, 1.6f, 0, CRIMSON, ga));
                    flash.add(() -> SoftFx.billboard(out[0], m0, ev, right, up, 0.6f, 0, PALE, ga * 0.6f));
                    // blood thrown off the edge as it goes
                    if (dim < 1) {
                        for (int i = 0; i < 3; i++) {
                            double a = phi - rnd() * 0.5;
                            Vec3 pp = c.add(Math.sin(a) * (RS - rnd() * 0.6), SWEEP_Y, Math.cos(a) * (RS - rnd() * 0.6));
                            MOTES.add(new Mote(pp, new Vec3(Math.sin(a) * 2.5, 1 + rnd() * 1.5, Math.cos(a) * 2.5), now, 450 + rnd() * 250, 14,
                                    PX * (rnd() < 0.3 ? 1.5f : 1f), BLOOD, false));
                        }
                    }
                }
                // The burning arc it leaves, at waist height
                if (ti < SWEEP + 520) {
                    double total = Math.PI * 2.5, rightA = s.front - Math.PI / 2;
                    double reached = easeOut(ti / SWEEP);
                    for (double rr = RS - 0.55; rr <= RS + 0.01; rr += 0.11) {
                        int n = (int) (total * rr / 0.1);
                        for (int i = 0; i < n; i++) {
                            double fr = i / (double) n;
                            if (fr > reached) break;
                            double swept = SWEEP * (1 - Math.cbrt(1 - fr));
                            double age = ti - swept;
                            if (age > 520) continue;
                            double a = rightA + total * fr;
                            double edgeK = (rr - (RS - 0.55)) / 0.55;
                            int col = age < 60 ? PALE : age < 160 ? (edgeK > 0.7 ? HOT : CRIMSON) : age < 340 ? CRIMSON : DEEP;
                            if (age > 260 && h32(i, (int) (rr * 50), 13) < (age - 260) / 260) continue;
                            Vector3f p = rel(new Vec3(c.x + Math.sin(a) * rr, c.y + SWEEP_Y - age / 520 * 0.2, c.z + Math.cos(a) * rr), cam);
                            float ps = 0.09f * near(p);
                            final int fc = col;
                            pixels.add(() -> PixelCanvas.square(buffers, m0, p, FLAT_R, FLAT_U, ps, fc));
                        }
                    }
                }
                // A shock runs out over the ground
                if (ti < 460) {
                    double rr = 0.6 + (RS + 1.3) * easeOut(ti / 460);
                    int n = (int) (rr * Math.PI * 2 / 0.09);
                    for (int row = 0; row < 3; row++) {
                        double r2 = rr - row * 0.1;
                        for (int i = 0; i < n; i++) {
                            if (row == 2 && i % 2 == 1) continue;
                            double a = i / (double) n * Math.PI * 2;
                            Vector3f p = rel(new Vec3(c.x + Math.sin(a) * r2, c.y + 0.1, c.z + Math.cos(a) * r2), cam);
                            int col = ti < 140 ? (row == 0 ? PALE : HOT) : row == 0 ? HOT : row == 1 ? CRIMSON : DEEP;
                            pixels.add(() -> PixelCanvas.square(buffers, m0, p, FLAT_R, FLAT_U, 0.09f, col));
                        }
                    }
                }
                // The fangs burst: jade splinters, blood geysers, a pillar of light each
                if (!s.shattered && ti >= 120) {
                    s.shattered = true;
                    for (int k = 1; k <= BURNS; k++) {
                        Vec3 d = seal(s, k);
                        Vec3 base = new Vec3(c.x + d.x * (RS + 0.3), c.y, c.z + d.z * (RS + 0.3));
                        for (int i = 0; i < 10; i++) {
                            MOTES.add(new Mote(base.add(0, 0.3 + rnd() * 0.7, 0), new Vec3(d.x * (1 + rnd() * 2.5) + (rnd() - 0.5), 1.5 + rnd() * 2.5,
                                    d.z * (1 + rnd() * 2.5) + (rnd() - 0.5)), now, 500 + rnd() * 300, 16, PX * (rnd() < 0.4 ? 1.6f : 1.1f), SHARD, false));
                        }
                        for (int i = 0; i < 14; i++) {
                            MOTES.add(new Mote(base.add(0, 0.1, 0), new Vec3((rnd() - 0.5) * 0.9, 5 + rnd() * 3.5, (rnd() - 0.5) * 0.9), now + i * 12,
                                    700 + rnd() * 300, 18, PX * (1.1f + 0.5f * (float) rnd()), BLOOD, false));
                        }
                        for (int i = 0; i < 2; i++) {
                            MOTES.add(new Mote(base.add((rnd() - 0.5) * 0.4, 0.4, (rnd() - 0.5) * 0.4), new Vec3(0, 0.25, 0), now + 100,
                                    900 + rnd() * 400, -0.1, 0.9f, MIST, true));
                        }
                    }
                    Vec3 cc = c.add(0, 1, 0);
                    play(level, cc, SoundEvents.GLASS_BREAK, 0.9f, 0.6f);
                    play(level, cc, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.0f, 0.5f);
                    play(level, cc, SoundEvents.HONEY_BLOCK_BREAK, 0.8f, 0.5f);
                }
                if (ti >= 120 && ti < 460) {
                    float k = (float) (1 - (ti - 120) / 340);
                    for (int i = 1; i <= BURNS; i++) {
                        Vec3 d = seal(s, i);
                        Vec3 base = new Vec3(c.x + d.x * (RS + 0.3), c.y, c.z + d.z * (RS + 0.3));
                        Vector3f b0 = rel(base, cam), b1 = rel(base.add(0, 2.6 * Math.min(1, (ti - 120) / 80), 0), cam);
                        float kn = k * near(b0);
                        streak.add(() -> SoftFx.streak(out[0], m0, b0, b1, view, 0.45f, CRIMSON, 0.45f * kn));
                        streak.add(() -> SoftFx.streak(out[0], m0, b0, b1, view, 0.12f, PALE, 0.35f * kn));
                    }
                }
                // Pools where the fangs stood, drying
                if (ti >= 140 && ti < 1700) {
                    float dry = (float) clamp((ti - 140) / 1500);
                    for (int k = 1; k <= BURNS; k++) {
                        Vec3 d = seal(s, k);
                        for (int i = 0; i < 14; i++) {
                            double a = h32(i, k, 21) * Math.PI * 2, rr = 0.35 * Math.sqrt(h32(i, k, 22)) * Math.min(1, (ti - 140) / 200);
                            if (h32(i, k, 23) < dry * 0.8) continue;
                            Vector3f p = rel(new Vec3(c.x + d.x * (RS + 0.3) + Math.sin(a) * rr, c.y + 0.07, c.z + d.z * (RS + 0.3) + Math.cos(a) * rr), cam);
                            int col = lerp(i % 3 == 0 ? HOT : CRIMSON, BLACK, dry);
                            pixels.add(() -> PixelCanvas.square(buffers, m0, p, FLAT_R, FLAT_U, 0.1f, col));
                        }
                    }
                }
                // The thorns
                for (Thorn th : s.thorns) {
                    double tt = ti - th.delay();
                    if (tt < 0) continue;
                    double rs = 1 - Math.pow(1 - clamp(tt / 80), 3);
                    double mq = clamp((tt - 520) / 480);
                    if (mq >= 1) continue;
                    double l = Math.toRadians(26 + 8 * mq);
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
                    thorns.add(() -> THORN.part(out[0], m0, frame, "thorn", null, null, fat, (float) (1 - 0.3 * mq), fat, tint));
                    if (tt < 140) {
                        Vector3f b0 = rel(th.base(), cam), tp = new Vector3f(b0).add(new Vector3f(u).mul(height * (float) rs));
                        float a = (float) (0.45 * (1 - tt / 140)) * near(b0);
                        streak.add(() -> SoftFx.streak(out[0], m0, b0, tp, view, 0.3f, HOT, a));
                    }
                }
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
            if (t < 0) continue;
            Vector3f at = rel(mo.pos(now), cam);
            float nn = near(at);
            if (nn <= 0) continue;
            int[] ramp = mo.ramp();
            int col = ramp[Math.min(ramp.length - 1, (int) (t / mo.life() * ramp.length))];
            if (mo.flat() && mo.size() > 0.5f) {
                float a = (float) (0.22 * (1 - t / mo.life())) * nn, sz = mo.size() * (float) (0.6 + 0.6 * t / mo.life());
                smoke.add(() -> SoftFx.billboard(out[0], m0, at, right, up, sz, (float) (mo.born() % 6), col, a));
                continue;
            }
            float ps = mo.size() * (0.3f + 0.7f * nn);
            if (mo.flat()) pixels.add(() -> PixelCanvas.square(buffers, m0, at, FLAT_R, FLAT_U, ps, col));
            else pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, ps, col));
        }
        while (MOTES.size() > 1600) com.stardew.craft.port.PortJava.removeFirst(MOTES);

        mesh(buffers, FANG, fangs, out);
        mesh(buffers, THORN, thorns, out);
        pixels.addAll(scythes);
        batch(buffers, SoftFx.Sprite.SMOKE, smoke, out);
        batch(buffers, SoftFx.Sprite.GLOW, glow, out);
        batch(buffers, SoftFx.Sprite.SPIKES, spikes, out);
        batch(buffers, SoftFx.Sprite.STREAK, streak, out);
        batch(buffers, SoftFx.Sprite.STAR, star, out);
        batch(buffers, SoftFx.Sprite.FLASH, flash, out);
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
    }

    private static void mesh(MultiBufferSource.BufferSource buffers, FxMesh mesh, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = mesh.begin(buffers);
        draws.forEach(Runnable::run);
        mesh.end(buffers);
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }
}
