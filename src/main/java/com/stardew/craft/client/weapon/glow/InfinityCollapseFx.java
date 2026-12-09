package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.AMBER;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.CREAM;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.GOLD;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.IND;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.LIL;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.MAG;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.PINK;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VIO;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.WHITE;
import static com.stardew.craft.client.weapon.glow.InfinityFx.cl;
import static com.stardew.craft.client.weapon.glow.InfinityFx.h;
import static com.stardew.craft.client.weapon.glow.InfinityFx.sm;

import com.stardew.craft.client.weapon.CameraShakeState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Eternal collapse, v5 (see {@code infinity_blade_design.md}): 3D first. The lead is a large black
 * hole hung above and ahead of the centre, always in view: the Blockbench model (a solid black
 * horizon, four thick segmented accretion rings at their own Kepler speeds, fragments) with a photon
 * ring and lensed arcs built of cubes that face the eye; light only supports.
 *
 * <p>Rise: a white point, the four rings spiral in from outside (outer first), the horizon pops and
 * the photon ring snaps on. Pull: three streams of cubes spiral up from the ground round the target
 * into the disc, heating as they rise; ground grit is dragged to their roots. Strikes: each of the
 * server's strikes is a solid crescent across the hole, a hit-stop squashing the hole, then the
 * crescent peels apart cube by cube and spirals into the disc, feeding it: the disc burns hotter and
 * the photon ring thickens. Normal end: the rings fold in outer first, the horizon shrinks to a
 * point and bursts. With the finale (16 stacks): freeze, the rings slam into the horizon, one long
 * cut across everything, a pause, then jets of cubes along the disc's axis, a ring of cubes bursting
 * over the ground, and an ∞ of cubes that breaks and falls.
 *
 * <p>Timed from the server's cast so the cuts land on its strikes. Mirrors {@code infinity_v5.js}
 * and {@code infinity_hero.js} in {@code build/work/weapon-vfx-craft/preview/}.
 */
public final class InfinityCollapseFx {
    public static final float DUR = 3500;
    private static final float HIT = 40;
    private static final float F_FREEZE = 40, F_SLAM = 180, F_CUT = 320, F_HOLD = 390, F_RELEASE = 480, F_END = 1400;
    private static final float N_SHRINK = 60, N_CORE = 300, N_POP = 440, N_END = 900;
    /** Above the centre, and at least this far ahead of the caster so it is in view. */
    private static final float UP = 3.4f, AHEAD = 6, RG = 4.2f;
    private static final int[] HEAT = {0x2E1466, 0x4C1C96, 0x6E30AC, 0x8C44C4, 0xB844B4, 0xE05EC4, 0xFF86D4, 0xFFB48C, 0xFFD27A,
            0xFFF4E0, 0xFFFFFF};
    private static final List<InfinityCollapseFx> ACTIVE = new ArrayList<>();

    final int casterId;
    final double start;
    private final Vec3 hole, ground;
    private final double floorY;
    /** The disc's turn, fixed at the cast from the caster's eye: nearly edge-on, opened a little. */
    private final Quaternionf tilt;
    private final Vector3f dX, dY, dZ;
    private final float[] times;
    private boolean fin;
    private final boolean own;
    private double last = Double.NaN;

    private InfinityCollapseFx(int casterId, double start, Vec3 center, Vec3 eye, float yaw, int stacks, boolean own) {
        this.casterId = casterId;
        this.start = start;
        this.own = own;
        ground = center;
        floorY = center.y;
        double hx = center.x - eye.x, hz = center.z - eye.z, hd = Math.hypot(hx, hz);
        double fx, fz;
        if (hd > 0.5) {
            fx = hx / hd;
            fz = hz / hd;
        } else {
            double a = Math.toRadians(yaw);
            fx = -Math.sin(a);
            fz = Math.cos(a);
        }
        double ahead = Math.max(0, AHEAD - hd);
        hole = new Vec3(center.x + fx * ahead, center.y + UP, center.z + fz * ahead);
        double tx = eye.x - hole.x, ty = eye.y - hole.y, tz = eye.z - hole.z, L = Math.max(1.0E-3, Math.hypot(tx, tz));
        float dx = (float) (tx / L), dz = (float) (tz / L), el = (float) Math.atan2(ty, L);
        tilt = new Quaternionf().rotationAxis(-(el + 0.06f), new Vector3f(dz, 0, -dx).normalize());
        dX = tilt.transform(new Vector3f(1, 0, 0));
        dY = tilt.transform(new Vector3f(0, 1, 0));
        dZ = tilt.transform(new Vector3f(0, 0, 1));
        times = strikes(stacks);
        fin = stacks >= 16;
    }

    /**
     * The collapse began: {@code center} is the server's centre on the ground, {@code start} its cast
     * in ms of game time, {@code eye} and {@code yaw} the caster's, {@code stacks} the stacks it ate
     * (as far as this client knows).
     */
    public static void begin(int casterId, double start, Vec3 center, Vec3 eye, float yaw, int stacks, boolean own) {
        for (InfinityCollapseFx fx : ACTIVE) if (fx.casterId == casterId && Math.abs(fx.start - start) < 120) return;
        if (ACTIVE.size() >= 4) ACTIVE.removeFirst();
        ACTIVE.add(new InfinityCollapseFx(casterId, start, center, eye, yaw, stacks, own));
    }

    /** The server's finale strike landed: whatever this client guessed, the collapse ends with the finale. */
    public static void finale(int casterId) {
        for (InfinityCollapseFx fx : ACTIVE) if (fx.casterId == casterId) fx.fin = true;
    }

    public static void clear() {
        ACTIVE.clear();
    }

    /** The server's strike times in ms from the cast, as {@code EternalCollapseExecutionState} schedules them. */
    static float[] strikes(int stacks) {
        int n = 6 + Math.min(4, Math.max(0, stacks) / 5);
        float[] out = new float[n];
        int now, rem = n, next = Math.max(4, 70 / n), i = 0;
        while (rem > 0) {
            now = next;
            out[i++] = now * 50;
            rem--;
            if (rem > 0) next = now + Math.max(4, (70 - now) / rem);
        }
        return out;
    }

    // ---------------------------------------------------------------- the timeline

    private static float eo(float x) {
        return 1 - (float) Math.pow(1 - cl(x), 3);
    }

    private static float ei(float x) {
        return (float) Math.pow(cl(x), 3);
    }

    /** The hole's state at {@code kk}. */
    private static final class State {
        float kz, sq, coreS, photon, heat, pop;
        int ring;
        final float[] ringS = new float[4], spin = new float[4];
    }

    private static State state(float kk, float[] times, boolean fin) {
        State s = new State();
        float kz = kk, sq = 0;
        int landed = 0;
        for (float t : times) {
            float a = kk - t;
            kz -= Math.max(0, Math.min(a, HIT));
            if (a >= 0) landed++;
            if (a >= 0 && a < 200) sq = Math.max(sq, a < HIT ? 1 : (float) Math.exp(-(a - HIT) / 50));
        }
        float pop;
        if (kk < 300) pop = 0;
        else if (kk < 460) {
            double u = (kk - 300) / 160.0, c = 2.2;
            pop = (float) (1 + (c + 1) * Math.pow(u - 1, 3) + c * Math.pow(u - 1, 2));
        } else pop = 1;
        for (int i = 0; i < 4; i++) {
            float u = (kk - (200 + (3 - i) * 55)) / 340;
            if (u < 0) continue;
            s.ringS[i] = 1 + 1.7f * (1 - eo(u));
            s.spin[i] = -3 * (1 - eo(u));
        }
        float coreS = pop, photon = kk >= 460 ? 1 : 0, e = kk - DUR;
        float heat = Math.min(1, landed / (float) Math.max(1, times.length)) * 0.75f;
        if (!fin) {
            for (int i = 0; i < 4; i++) {
                float u = (e - N_SHRINK - (3 - i) * 50) / 200;
                if (u > 0) {
                    s.ringS[i] *= 1 - ei(u);
                    s.spin[i] -= 7 * ei(u);
                }
            }
            if (e > N_CORE) {
                float u = (e - N_CORE) / (N_POP - N_CORE);
                coreS *= 1 - ei(u);
                kz += 600 * u * u;
            }
            if (e >= N_POP) {
                coreS = 0;
                photon = 0;
            }
        } else {
            if (e > F_FREEZE) kz -= Math.min(e, F_RELEASE) - F_FREEZE;
            if (e > F_SLAM) {
                float u = (e - F_SLAM) / (F_CUT - F_SLAM);
                for (int i = 0; i < 4; i++) {
                    s.ringS[i] *= 1 - ei(u * 1.15f - i * 0.05f);
                    s.spin[i] -= 9 * ei(u);
                }
                coreS *= 1 + 0.22f * sm(u);
            }
            if (e > F_CUT && e < F_RELEASE) sq = Math.max(sq, e < F_HOLD ? 0.4f : 1);
            if (e >= F_RELEASE) {
                coreS = 0;
                photon = 0;
            }
        }
        s.kz = kz;
        s.sq = sq;
        s.coreS = coreS;
        s.photon = photon;
        s.heat = heat;
        s.pop = pop;
        s.ring = heat > 0.5f ? 2 : heat > 0.2f ? 1 : 0;
        return s;
    }

    // ---------------------------------------------------------------- drawing

    /** Draws every collapse; adds the screen shocks of the moment to {@code shocks}. */
    public static void render(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, double now,
            List<GalaxyShockPost.Shock> shocks) {
        ACTIVE.removeIf(fx -> now - fx.start > DUR + F_END + 200 || fx.hole.distanceToSqr(eye) > 128 * 128);
        for (InfinityCollapseFx fx : ACTIVE) fx.draw(buffers, m, eye, right, up, now, shocks);
    }

    /** The holes now drawn, with their horizons' scale, for the lens: centre and horizon radius in blocks. */
    public static List<float[]> lenses(double now) {
        List<float[]> out = new ArrayList<>();
        for (InfinityCollapseFx fx : ACTIVE) {
            float kk = (float) (now - fx.start);
            if (kk < 300) continue;
            State st = state(kk, fx.times, fx.fin);
            if (st.coreS <= 0.01f) continue;
            out.add(new float[] {(float) fx.hole.x, (float) fx.hole.y, (float) fx.hole.z, InfinityFx.RH / 16 * st.coreS,
                    cl(st.pop)});
        }
        return out;
    }

    private Quaternionf spinQ(int i, float t, float k) {
        return new Quaternionf().rotationXYZ(h(i, 1) * 6 + t * 0.004f * k, h(i, 2) * 6 + t * 0.006f * k, h(i, 3) * 6);
    }

    private void draw(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, double now,
            List<GalaxyShockPost.Shock> shocks) {
        float kk = (float) (now - start), prev = Double.isNaN(last) ? (kk < 250 ? -1 : kk - 1) : (float) (last - start);
        float dt = Double.isNaN(last) ? 1000 : (float) (now - last);
        last = now;
        if (kk < 0) return;
        sounds(prev, kk);
        State st = state(kk, times, fin);
        float e = kk - DUR;
        Vector3f c = new Vector3f((float) (hole.x - eye.x), (float) (hole.y - eye.y), (float) (hole.z - eye.z));
        Vector3f gc = new Vector3f((float) (ground.x - eye.x), (float) (ground.y - eye.y), (float) (ground.z - eye.z));
        float fy = (float) (floorY - eye.y);
        Vector3f R = new Vector3f(), U = new Vector3f(), Fw = new Vector3f();
        Quaternionf q0 = InfinityFx.facing(c, R, U, Fw);
        InfinityFx.Kit kit = new InfinityFx.Kit(m, right, up);
        List<float[]> ev = new ArrayList<>();

        // ---- the hole ----
        boolean shown = kk >= 200 && kk < DUR + (fin ? F_RELEASE : N_POP) + 20;
        if (shown) {
            float sq = st.sq;
            InfinityFx.spinning(buffers, m, c, tilt, 1 + 0.1f * sq, 1 - 0.25f * sq, 1 + 0.1f * sq, st.kz, st.ringS, st.spin, st.coreS);
            float arcK = Math.min(1, (st.ringS[0] + st.ringS[1] + st.ringS[2]) / 3) * st.photon;
            if (st.photon > 0) InfinityFx.lensVoxels(kit, c, R, U, Fw, q0, 1, st.kz, st.heat, st.ring, arcK, st.coreS);
            float k = Math.min(1, st.coreS + arcK);
            Vector3f back = new Vector3f(Fw).mul(-1.4f);
            kit.glow(new Vector3f(c).add(back), 12, VIO, 0.3f * k);
            kit.glow(new Vector3f(c).add(back), 6, MAG, 0.28f * k);
            kit.glow(new Vector3f(c).fma(0.5f, back), 3.4f, CREAM, (0.3f + 0.5f * sq) * k);
            kit.glow(new Vector3f(c).fma(1.7f, R).fma(-0.3f, Fw), 2.6f, GOLD, (0.38f + 0.3f * st.heat) * k);
            kit.glow(new Vector3f(c).fma(-1.9f, R).fma(-0.3f, Fw), 2.4f, VIO, 0.25f * k);
        }

        // ---- rise ----
        if (kk < 320) {
            float k = sm(kk / 80) * (1 - sm((kk - 260) / 60));
            float s = Math.floor(kk / 50) % 2 == 0 ? 0.06f : 0.1f;
            kit.box(false, c, q0, s, s, 0.06f, WHITE);
            kit.glow(c, 0.8f + 1.2f * k, WHITE, 0.5f * k);
            kit.glow(c, 2.2f * k + 0.01f, PINK, 0.25f * k);
        }
        if (kk >= 200 && kk < 560) {
            float k = 1 - cl((kk - 200) / 360);
            kit.glow(new Vector3f(c).fma(-0.8f, Fw), 5 * k + 0.5f, VIO, 0.25f * k);
        }
        if (kk >= 460 && kk < 760) {
            float a = kk - 460;
            kit.glow(new Vector3f(c).fma(0.3f, Fw), 3.4f * Math.max(0, 1 - a / 300) + 0.6f, WHITE, 0.6f * Math.max(0, 1 - a / 300));
            if (a < 300) ev.add(new float[] {a, 2.4f, 0.018f, 0});
        }

        // ---- pull: three streams of cubes and the grit ----
        float flowEnd = DUR + (fin ? F_FREEZE : N_SHRINK), T = 1500;
        if (kk >= 420) {
            boolean frozen = fin && e > F_FREEZE && e < F_RELEASE;
            for (int s = 0; s < 3; s++) {
                double a0 = s * 2.094 + (frozen ? (DUR + F_FREEZE) : kk) * 0.00025;
                Vector3f base = new Vector3f(gc.x + RG * (float) Math.cos(a0), fy, gc.z + RG * (float) Math.sin(a0));
                if (kk < flowEnd) {
                    for (int j = 0; j < 5; j++) {
                        float ph = (kk / 260 + j / 5f + s * 0.3f) % 1, sz = 0.07f * (1 - ph) + 0.02f;
                        kit.box(false, new Vector3f(base.x + (h(j, s) - 0.5f) * 0.3f, fy + 0.06f + 0.35f * ph, base.z + (h(j, s + 5) - 0.5f) * 0.3f),
                                spinQ(j + s * 9, kk, 1), sz, sz, sz, ph < 0.4f ? LIL : IND);
                    }
                    kit.glow(new Vector3f(base.x, fy + 0.25f, base.z), 1.3f, MAG, 0.22f);
                }
                for (int i = 0; i < 54; i++) {
                    float birth = kk - ((kk / T + i / 54f + s * 0.11f) % 1) * T;
                    if (birth < 420 || birth > flowEnd) continue;
                    float u = (kk - birth) / T;
                    if (frozen) u = (DUR + F_FREEZE - birth) / T;
                    float e0 = fin ? F_SLAM : N_SHRINK;
                    if (e > e0) u += ei((e - e0) / (fin ? 140 : 260)) * (1 - u) + (e - e0) / 400;
                    if (u < 0 || u >= 1) continue;
                    float w = sm(u);
                    float ax = gc.x + (c.x - gc.x) * w, az = gc.z + (c.z - gc.z) * w, y = fy + 0.12f + (c.y - fy) * (float) Math.pow(u, 1.25);
                    float r = RG * (1 - u) + 3.3f * u;
                    double a = a0 + 2.8 * Math.pow(u, 1.15);
                    Vector3f p = new Vector3f(ax + r * (float) Math.cos(a), y, az + r * (float) Math.sin(a));
                    float sz = 0.22f * (1 - 0.5f * u) + 0.04f;
                    int col = HEAT[Math.min(10, Math.round(u * 9 + st.heat * 2))];
                    kit.box(false, p, spinQ(i + s * 40, kk, 1), sz, sz, sz, col);
                    if (i % 2 == 0) {
                        Vector3f tg = new Vector3f((float) -Math.sin(a), 0, (float) Math.cos(a)).mul(-0.2f);
                        float s2 = sz * 0.45f;
                        kit.box(false, new Vector3f(p).add(tg), spinQ(i + s * 40 + 7, kk, 1), s2, s2, s2, HEAT[Math.min(10, Math.round(u * 9) + 1)]);
                    }
                }
            }
            if (kk < flowEnd) {
                for (int i = 0; i < 34; i++) {
                    float u = (kk / 1900 + h(i, 1)) % 1;
                    double a0 = (i % 3) * 2.094 + kk * 0.00025, ang = a0 + (h(i, 2) - 0.5) * 1.6 * (1 - u);
                    float r = 7.2f - (7.2f - RG) * (float) Math.pow(u, 1.4), sz = 0.05f + 0.04f * h(i, 3);
                    kit.box(false, new Vector3f(gc.x + r * (float) Math.cos(ang), fy + 0.04f, gc.z + r * (float) Math.sin(ang)),
                            spinQ(i, kk, 0.5f), sz * 1.6f, sz, sz, u < 0.5f ? IND : u < 0.85f ? VIO : LIL);
                }
            }
        }

        // ---- strikes: a solid crescent, the hit-stop, then it peels into the disc ----
        for (int i = 0; i < times.length; i++) {
            float a = kk - times[i] + 70;
            if (a < 0 || a > 520) continue;
            float prog = cl(a / 70), hot = a < 70 + HIT + 40 ? 1 : 0, peel = a < 110 ? -1 : a - 110;
            double phi = (i % 2 != 0 ? Math.PI + 0.42 : -0.42) + (h(i, 7) - 0.5) * 0.5;
            Vector3f cc = new Vector3f(c).fma(0.7f, Fw);
            crescent(kit, cc, c, R, U, q0, phi, 6, 4.2f, 0.34f, 0.06f, prog, hot, peel, i, false);
            if (a >= 70 && a < 230) {
                float k = 1 - (a - 70) / 160;
                kit.glow(cc, 2.2f * k + 0.4f, WHITE, 0.5f * k);
                kit.glow(cc, 4 * k + 0.01f, GOLD, 0.25f * k);
            }
            if (a >= 70 && a < 370) ev.add(new float[] {a - 70, 2, 0.02f, 0});
        }

        // ---- the finale ----
        if (fin && e >= F_SLAM - 40) {
            if (e >= F_SLAM && e < F_CUT + 80) {
                float u = cl((e - F_SLAM) / (F_CUT - F_SLAM));
                kit.glow(c, 2.6f * (1 - u * 0.4f) * st.coreS + 0.3f, WHITE, 0.25f + 0.45f * u);
                kit.glow(new Vector3f(c).fma(-0.6f, Fw), 5 * u + 0.01f, PINK, 0.3f * u);
            }
            if (e >= F_CUT) {
                float a = e - F_CUT, prog = cl(a / (F_HOLD - F_CUT));
                Vector3f cc = new Vector3f(c).fma(0.9f, Fw);
                crescent(kit, cc, c, R, U, q0, -0.36, 13, 9.5f, 0.4f, 0.085f, prog, 1, e < F_RELEASE ? -1 : e - F_RELEASE, 99, true);
                if (e >= F_HOLD && e < F_RELEASE + 220)
                    kit.glow(cc, 3.4f, CREAM, 0.55f * (e < F_RELEASE ? 1 : 1 - (e - F_RELEASE) / 220));
                if (e >= F_HOLD && e < F_HOLD + 300) ev.add(new float[] {e - F_HOLD, 3, 0.035f, 0});
            }
            if (e >= F_RELEASE && e < F_RELEASE + 700) {
                float a = e - F_RELEASE, u = a / 700, w = 0.55f * (float) Math.pow(1 - u, 0.8) + 0.05f;
                float down = Math.max(0.3f, (c.y - fy) / Math.max(0.3f, dY.y)), upL = 15 * eo(a / 80), dn = down * eo(a / 40);
                Quaternionf qj = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), dY);
                int[] sheath = {CREAM, GOLD, PINK, GOLD};
                for (int dir = 1; dir >= -1; dir -= 2) {
                    float Ln = dir > 0 ? upL : dn;
                    if (Ln <= 0.01f) continue;
                    int seg = Math.max(1, (int) Math.ceil(Ln / (w * 1.2f)));
                    for (int k = 0; k < seg; k++)
                        kit.box(false, new Vector3f(c).fma(dir * (k + 0.5f) * Ln / seg, dY), qj, w, Ln / seg * 1.02f, w, WHITE);
                    int ns = (int) Math.ceil(Ln * 5);
                    for (int k = 0; k < ns; k++) {
                        if (h(k, dir + 8) < u * 0.8f) continue;
                        float v = (a / 240 + (float) k / ns) % 1, rr = w * 0.85f + 0.05f;
                        double th = k * 2.4 + a / 90;
                        Vector3f p = new Vector3f(c).fma(dir * v * Ln, dY).fma(rr * (float) Math.cos(th), dX).fma(rr * (float) Math.sin(th), dZ);
                        kit.box(false, p, qj, 0.09f, 0.28f, 0.09f, sheath[k % 4]);
                    }
                }
                for (int j = 0; j < 4; j++)
                    kit.glow(new Vector3f(c).fma(1 + j * 2.6f, dY), 2.6f * (1 - u * 0.6f), j % 2 != 0 ? PINK : WHITE, 0.4f * (1 - u));
                Vector3f hp = new Vector3f(c).fma(-down, dY);
                hp.y = fy;
                kit.glow(new Vector3f(hp.x, fy + 0.3f, hp.z), 4.2f * (1 - u * 0.5f), WHITE, 0.55f * (1 - u));
                float rr = 0.4f + 5.5f * (1 - (float) Math.pow(1 - u, 2.4));
                int nr = (int) Math.ceil(rr * 6.28 / 0.16);
                for (int k = 0; k < nr; k++) {
                    if (h(k, 11) < u * 0.9f) continue;
                    double th = (double) k / nr * 6.283;
                    kit.box(false, new Vector3f(hp.x + rr * (float) Math.cos(th), fy + 0.05f, hp.z + rr * (float) Math.sin(th)), spinQ(k, 0, 1),
                            0.14f, 0.1f, 0.14f, u < 0.2f ? WHITE : u < 0.5f ? CREAM : GOLD);
                }
                if (a < 520) {
                    int[] cols = {CREAM, GOLD, LIL, PINK};
                    for (int k = 0; k < 40; k++) {
                        double th = k / 40.0 * 6.283 + h(k, 2) * 0.2;
                        float sp = 2 + 3 * h(k, 3), tt = a / 1000;
                        Vector3f p = new Vector3f(hp.x + (float) Math.cos(th) * sp * tt * 1.6f, fy + 0.1f + sp * 1.4f * tt - 6 * tt * tt,
                                hp.z + (float) Math.sin(th) * sp * tt * 1.6f);
                        if (p.y < fy) continue;
                        float sz = 0.12f * (1 - a / 520) + 0.03f;
                        kit.box(false, p, spinQ(k, a, 1), sz, sz, sz, cols[k % 4]);
                    }
                }
                if (a < 300) ev.add(new float[] {a, 4.5f, 0.07f, 1});
            }
            if (e >= F_RELEASE && e < F_END) {
                float a = e - F_RELEASE, draw = cl(a / 120), A = 2.1f * (0.25f + 0.75f * eo(a / 170)), p = 0.085f;
                int n0 = 150;
                for (int i = 0; i < n0; i++) {
                    double t = (double) i / n0 * 6.2832, ord = 1 - Math.abs(Math.sin(t));
                    if (ord > draw) continue;
                    double sn = Math.sin(t), cs = Math.cos(t), d = 1 + sn * sn;
                    float lx = (float) (A * cs / d), ly = (float) (A * sn * cs / d);
                    float brk = cl((a - 300 - h(i, 5) * 380) / 460);
                    if (brk >= 1) continue;
                    float fall = brk * brk;
                    Vector3f pp = new Vector3f(c).fma(lx * (1 + 0.2f * brk), R).fma(ly * (1 + 0.2f * brk) - 1.6f * fall, U).fma(0.4f, Fw);
                    int col = brk > 0.5f ? (i % 2 != 0 ? LIL : PINK) : a < 60 ? PINK
                            : (a < 170 || ((int) Math.floor(a / 50) + i) % 9 == 0) ? WHITE : i % 3 != 0 ? GOLD : CREAM;
                    float s = p * (1 - brk * 0.6f);
                    kit.box(true, pp, brk > 0 ? spinQ(i, a * brk, 1) : q0, s, s, s * 1.6f, col);
                    if (brk < 0.15f) kit.box(true, new Vector3f(pp).fma(-p, U).fma(-0.05f, Fw), q0, s, s, s * 1.6f, AMBER);
                }
                if (a < 260) kit.glow(new Vector3f(c).fma(0.3f, Fw), 4.4f, GOLD, 0.35f * (1 - a / 260));
            }
        }

        // ---- the normal end ----
        if (!fin && e >= N_SHRINK) {
            if (e < N_POP) kit.glow(c, 2.4f * st.coreS + 0.4f, WHITE, 0.25f + 0.35f * (1 - st.coreS));
            if (e >= N_POP && e < N_POP + 360) {
                float a = e - N_POP;
                for (int k = 0; k < 18; k++) {
                    double th = k / 18.0 * 6.283 + h(k, 3) * 0.3;
                    float d = 1.6f * eo(a / 360), s = 0.09f * (1 - a / 360) + 0.02f;
                    kit.box(false, new Vector3f(c).fma((float) Math.cos(th) * d, R).fma((float) Math.sin(th) * d, U), spinQ(k, a, 1), s, s, s,
                            k % 3 != 0 ? GOLD : WHITE);
                }
                kit.glow(c, 2.6f * (1 - a / 360) + 0.3f, WHITE, 0.6f * (1 - a / 360));
                if (a < 300) ev.add(new float[] {a, 2.2f, 0.016f, 0});
            }
        }
        kit.flush(buffers);

        // ---- the screen: shock waves and shakes ----
        double dist = Math.sqrt(hole.distanceToSqr(eye));
        for (float[] x : ev) {
            float age = x[0], r = x[1], shake = x[2];
            boolean big = x[3] > 0;
            shocks.add(new GalaxyShockPost.Shock(hole, age, r / 1.5f));
            if (age < dt && shake > 0 && dist < 28)
                CameraShakeState.kick(shake * 2 * (float) Math.max(0, 1 - dist / 28) * (own ? 1 : 0.6f), big ? 6 : 3, 0);
        }
    }

    /**
     * A solid crescent of cubes across the hole, on top of everything: centred on {@code cc} in the
     * plane of {@code r} and {@code u}, tipped {@code phi}; {@code prog} how far it has swept; from
     * {@code peel} ms on it comes apart cube by cube, each spiralling into the disc (or, {@code out},
     * flung out and falling).
     */
    private void crescent(InfinityFx.Kit kit, Vector3f cc, Vector3f c, Vector3f r, Vector3f u, Quaternionf q0, double phi, float len,
            float rc, float wmax, float p, float prog, float hot, float peel, int seed, boolean out) {
        double th0 = len / 2 / rc, cp = Math.cos(phi), sp = Math.sin(phi);
        Quaternionf qq = new Quaternionf(q0).rotateZ((float) phi);
        int steps = (int) Math.ceil(len / p), j = 0;
        for (int k = 0; k <= steps; k++) {
            double s = -1 + 2.0 * k / steps;
            if (s > -1 + 2 * prog) break;
            double th = s * th0, ax = rc * Math.sin(th), ay = rc * Math.cos(th) - rc, w = wmax * Math.pow(Math.max(0, 1 - s * s), 0.8);
            int nw = Math.max(1, (int) Math.round(w / p));
            for (int row = -nw; row <= nw; row++, j++) {
                double ly = ay + row * p * (1 - 0.4 * Math.abs(s));
                float x = (float) (ax * cp - ly * sp), y = (float) (ax * sp + ly * cp);
                boolean edge = Math.abs(row) == nw;
                int col = edge ? WHITE : hot > 0.5f ? (Math.abs(row) < nw * 0.5 ? CREAM : GOLD)
                        : Math.abs(row) < nw * 0.4 ? GOLD : s < -0.5 ? MAG : AMBER;
                Vector3f p0 = new Vector3f(cc).fma(x, r).fma(y, u);
                if (peel < 0) {
                    kit.box(true, p0, qq, p, p, p * 2, col);
                    continue;
                }
                float d = (j % 97) / 97f * 110 + h(j, seed) * 40, uu = (peel - d) / 280;
                if (uu < 0) {
                    kit.box(true, p0, qq, p, p, p * 2, col);
                    continue;
                }
                if (uu >= 1) continue;
                if (out) {
                    Vector3f v = new Vector3f(p0).sub(cc).normalize().add(0, 0.6f, 0).mul((2.5f + 2 * h(j, 4)) * uu);
                    Vector3f pp = new Vector3f(p0).add(v);
                    pp.y -= 4 * uu * uu;
                    float sz = p * (1 - uu * 0.5f);
                    kit.box(false, pp, spinQ(j, peel, 1), sz, sz, sz, uu < 0.3f ? WHITE : uu < 0.6f ? GOLD : PINK);
                    continue;
                }
                // Into the disc: in its plane, the radius drawn to 2–3.4 blocks, 2.2 more radians round, height to nothing.
                Vector3f rel = new Vector3f(p0).sub(c);
                float yy = rel.dot(dY), xx = rel.dot(dX), zz = rel.dot(dZ), rs = (float) Math.hypot(xx, zz), bs = (float) Math.atan2(zz, xx),
                        ee = eo(uu);
                float rr = rs + (2 + 1.4f * h(j, 5) - rs) * ee, bb = bs + 2.2f * ee, y1 = yy * (1 - ee);
                Vector3f pp = new Vector3f(c).fma(rr * (float) Math.cos(bb), dX).fma(rr * (float) Math.sin(bb), dZ).fma(y1, dY);
                float sz = p * (1 - 0.45f * uu);
                kit.box(false, pp, spinQ(j, peel, 1), sz * 1.4f, sz, sz, uu < 0.25f ? WHITE : uu < 0.55f ? GOLD : uu < 0.8f ? PINK : MAG);
            }
        }
    }

    // ---------------------------------------------------------------- sounds

    /** Plays what the timeline passed between {@code a} and {@code b} (ms from the cast), at the hole. */
    private void sounds(float a, float b) {
        var level = Minecraft.getInstance().level;
        if (level == null || b <= a) return;
        float e0 = a - DUR, e1 = b - DUR;
        if (cross(a, b, 0)) {
            play(SoundEvents.BEACON_ACTIVATE, 0.8f, 0.55f);
            play(SoundEvents.WARDEN_SONIC_CHARGE, 0.55f, 1.1f);
        }
        if (cross(a, b, 460)) {
            play(SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.9f, 0.6f);
            play(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.5f);
        }
        for (float t = 900; t < DUR - 200; t += 1600) if (cross(a, b, t)) play(SoundEvents.BEACON_AMBIENT, 0.7f, 0.5f);
        for (int i = 0; i < times.length; i++) {
            if (cross(a, b, times[i])) {
                play(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.55f);
                play(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 0.9f + i * 0.06f);
            }
            if (cross(a, b, times[i] + 110)) play(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.35f, 1.4f);
        }
        if (!fin) {
            if (cross(e0, e1, N_SHRINK)) play(SoundEvents.BEACON_DEACTIVATE, 0.8f, 0.6f);
            if (cross(e0, e1, N_POP)) play(SoundEvents.AMETHYST_BLOCK_BREAK, 0.8f, 0.5f);
        } else {
            if (cross(e0, e1, F_SLAM)) play(SoundEvents.BEACON_DEACTIVATE, 1, 0.5f);
            if (cross(e0, e1, F_CUT)) {
                play(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.5f);
                play(SoundEvents.TRIDENT_RIPTIDE_3, 0.8f, 0.8f);
            }
            if (cross(e0, e1, F_RELEASE)) {
                play(SoundEvents.WARDEN_SONIC_BOOM, 1, 0.7f);
                play(SoundEvents.GENERIC_EXPLODE, 0.7f, 0.6f);
                play(SoundEvents.RESPAWN_ANCHOR_DEPLETE, 0.8f, 0.6f);
            }
            if (cross(e0, e1, F_RELEASE + 300)) play(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 0.8f);
        }
    }

    private static boolean cross(float a, float b, float t) {
        return a < t && b >= t;
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        var level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(hole.x, hole.y, hole.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    private void play(Holder<SoundEvent> sound, float volume, float pitch) {
        play(sound.value(), volume, pitch);
    }
}
