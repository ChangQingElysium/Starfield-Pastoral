package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.AMBER;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.CREAM;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.GOLD;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.IND;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.LIL;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.MAG;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.PINK;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VIO;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VOID;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VOID2;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.WHITE;
import static com.stardew.craft.client.weapon.glow.InfinityFx.cl;
import static com.stardew.craft.client.weapon.glow.InfinityFx.h;
import static com.stardew.craft.client.weapon.glow.InfinityFx.sm;

import com.stardew.craft.client.weapon.CameraShakeState;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Singularity evolve, v3 of the storyboard (see {@code infinity_blade_design.md}). Charge, 120–1000
 * ms: a small black hole (the collapse's own model) grows at the tip in three beats, squashing on
 * each; a pixel ring round the caster's feet notches in a step a beat while arcs spiral in, and
 * ground chips wind up into the tip. Release, 1000: the hole falls to a point, only its photon ring
 * left, and at 1033 throws out all it ate: disc scales, chips and a shock ring. Dash, 1000–1250:
 * the tip keeps a last grain of singularity and the ground it passes over tears open into an almond
 * slit. Cut, 1250: the blade's echo lands the cut for it (a wide gold-white crescent). Close: the
 * tear folds to a gold point; evolved, it keeps its middle three blocks for two seconds under a fall
 * of gold grains.
 *
 * <p>Times are the cast's clip time. Mirrors {@code infinity_evo.js} in
 * {@code build/work/weapon-vfx-craft/preview/}.
 */
public final class InfinityEvolveFx {
    private static final float START = 120, REL = 1000, BURST = 1033, D0 = 1000, D1 = 1250, SLASH = 1250, CLOSE = 1310,
            EVO_HOLD = 3250;
    private static final float[] BEATS = {120, 333, 666, 940};
    private static final float GR = 6.4f;
    private static final int NDB = 42;
    private static final List<InfinityEvolveFx> ACTIVE = new ArrayList<>();

    /**
     * Where a cast's view puts things, for the parts that follow the caster: a point at clip time
     * {@code t}, given in the caster's view as x right, y up, -z ahead, mapped to the world.
     */
    public interface View {
        /** The blade's tip (pushed out along the blade a little) at clip time {@code t}, or null. */
        @Nullable
        Vec3 tip(float t);

        /** A point of the caster's view, x right, y up, -z ahead. */
        Vec3 at(float x, float y, float z);
    }

    final int casterId;
    private final double start;
    private final boolean evolved, own;
    private final Vec3 eye0;
    private final Vector3f fr, ff;
    private final Quaternionf flat;
    private final double floorY;
    private final int[] gpal;
    private final InfinityFx.Ground ground = InfinityFx.Ground.obtain(GR);
    private double last = Double.NaN;

    private InfinityEvolveFx(int casterId, double start, Vec3 eye, float yaw, double floorY, boolean evolved, boolean own) {
        this.casterId = casterId;
        this.start = start;
        this.evolved = evolved;
        this.own = own;
        eye0 = eye;
        double a = Math.toRadians(yaw);
        ff = new Vector3f((float) -Math.sin(a), 0, (float) Math.cos(a));
        fr = new Vector3f(-ff.z, 0, ff.x);
        flat = new Quaternionf().rotationY((float) (Math.PI - a));
        this.floorY = floorY;
        gpal = InfinityFx.groundShades(BlockPos.containing(eye.x, floorY - 0.5, eye.z));
    }

    /** The cast began now ({@code start}, ms of game time) for {@code caster}. */
    public static void begin(Entity caster, double start, boolean evolved, boolean own) {
        ACTIVE.removeIf(fx -> {
            boolean same = fx.casterId == caster.getId();
            if (same) fx.close();
            return same;
        });
        if (ACTIVE.size() >= 4) ACTIVE.removeFirst().close();
        ACTIVE.add(new InfinityEvolveFx(caster.getId(), start, caster.getEyePosition(), caster.getYRot(), caster.getY(), evolved, own));
    }

    public static void clear() {
        ACTIVE.forEach(InfinityEvolveFx::close);
        ACTIVE.clear();
    }

    void close() {
        ground.release();
    }

    /**
     * Draws every cast. {@code clock} gives a cast's clip time now (the local player's swing, else
     * the wall clock since it began); {@code views} each caster's view.
     */
    public static void render(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, double now,
            BiFunction<Integer, Double, Float> clock, java.util.function.Function<Integer, View> views,
            List<GalaxyShockPost.Shock> shocks) {
        ACTIVE.removeIf(fx -> {
            float t = (float) (now - fx.start);
            boolean done = t > (fx.evolved ? EVO_HOLD + 600 : CLOSE + 700) || fx.eye0.distanceToSqr(eye) > 96 * 96;
            if (done) fx.close();
            return done;
        });
        for (InfinityEvolveFx fx : ACTIVE) {
            Float t = clock.apply(fx.casterId, fx.start);
            View view = views.apply(fx.casterId);
            if (t == null || view == null) continue;
            fx.draw(buffers, m, eye, right, up, now, t, view, shocks);
        }
    }

    private Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    /** A point of the cast's own frame (x right, y up, -z ahead from the eye at the cast), relative to the camera. */
    private Vector3f at0(double x, double y, double z, Vec3 eye) {
        return new Vector3f((float) (eye0.x - eye.x + fr.x * x - ff.x * z), (float) (eye0.y - eye.y + y),
                (float) (eye0.z - eye.z + fr.z * x - ff.z * z));
    }

    private void draw(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, double now, float t, View view,
            List<GalaxyShockPost.Shock> shocks) {
        float dt = Double.isNaN(last) ? 1000 : (float) (now - last);
        last = now;
        float endT = evolved ? EVO_HOLD + 400 : CLOSE + 520;
        if (t < START - 20 || t >= endT) return;
        float fy = (float) (floorY - eye.y);
        Vec3 holdW = view.tip(Math.min(t, 940));
        Vec3 tipW = view.tip(t);
        if (holdW == null) holdW = view.at(0.1f, -0.2f, -1.3f);
        if (tipW == null) tipW = holdW;
        Vector3f c = rel(holdW, eye);
        InfinityFx.Kit kit = new InfinityFx.Kit(m, right, up);
        InfinityFx.Basis b = new InfinityFx.Basis().at(c);
        List<Object[]> ev = new ArrayList<>();
        // ---- charge: the hole at the tip ----
        if (t < REL) {
            float g = beatScale(t), sq = beatSq(t);
            if (g > 0.003f) {
                Quaternionf q = InfinityFx.discFacing(c, 0.35f, 0);
                float gm = g * 0.42f;
                InfinityFx.spinning(buffers, m, c, q, gm * (1 + 0.12f * sq), gm * (1 - 0.3f * sq), gm * (1 + 0.12f * sq), t * 2.2f,
                        new float[] {1, 1, 1, 1}, new float[4], 1);
                Vector3f fr = new Vector3f(), fu = new Vector3f(), ff = new Vector3f();
                Quaternionf fq = InfinityFx.facing(c, fr, fu, ff);
                InfinityFx.lensVoxels(kit, c, fr, fu, ff, fq, gm, t * 2.2f, 0, 0, 1, 1);
                kit.glow(new Vector3f(c).fma(0.35f, b.D), 1.1f * g / 0.27f, PINK, 0.2f + 0.25f * sq);
                kit.glow(new Vector3f(c).fma(0.4f, b.D), 2 * g / 0.27f, VIO, 0.14f + 0.1f * sq);
                if (sq > 0.5f) kit.glow(b.front(c, 0.15f), 0.6f * g / 0.27f, WHITE, 0.5f * sq);
            }
            for (int i = 1; i < BEATS.length; i++) {
                float a = t - BEATS[i];
                if (a >= 0 && a < 260) ev.add(new Object[] {holdW, 0.9f, a, 0.18f, 0.006f, false});
            }
        }
        // ---- release: down to a point, then out ----
        if (t >= REL && t < BURST + 40) {
            float r = t < BURST ? 0.11f : 0.11f + 0.5f * (t - BURST) / 40;
            int n = (int) Math.ceil(r * 6.283 / 0.022);
            for (int i = 0; i < n; i++) {
                double th = (double) i / n * 6.283 + t / 60;
                if (h(i, Math.floor(t / 30)) < 0.1f) continue;
                kit.box(false, b.at(c, (float) (r * Math.cos(th)), (float) (r * Math.sin(th)), -0.05f), b.Q, 0.022f, 0.022f, 0.022f,
                        i % 5 != 0 ? CREAM : WHITE);
            }
            kit.box(false, c, b.Q, 0.05f, 0.05f, 0.05f, VOID);
            kit.glow(new Vector3f(c).fma(0.2f, b.D), 0.7f, WHITE, 0.6f);
        }
        Vector3f back = new Vector3f(ff).negate();
        if (t >= BURST) {
            float a = t - BURST;
            if (a < 420) {
                float u = a / 420;
                int[] cols = {WHITE, PINK, LIL, MAG, VIO};
                for (int i = 0; i < 64; i++) {
                    double th = i / 64.0 * 6.283 + h(i, 1) * 0.2, sp = 2.2 + 2.4 * h(i, 2);
                    double d = sp * (1 - Math.pow(1 - u, 2.2)) * 0.42 * (1 - 0.75 * Math.max(0, Math.sin(th))), y = (h(i, 3) - 0.5) * 0.25 * u;
                    Vector3f p = new Vector3f(c).fma((float) (d * Math.cos(th)), fr).fma((float) (d * Math.sin(th)), back)
                            .add(0, (float) (y + d * Math.sin(th) * 0.12), 0);
                    float s = 0.06f * (1 - u) + 0.004f;
                    kit.box(false, p, new Quaternionf(flat).rotateY((float) -th), s * 1.6f, s * 0.6f, s, cols[i % 5]);
                }
            }
            if (a < 700) {
                float u = a / 700;
                for (int i = 0; i < NDB; i++) {
                    double th = Math.PI * (1 + h(i, 6)), el = 0.2 + 0.6 * h(i, 7), sp = 3.5 + 3 * h(i, 8), tt = u * 0.7, d = sp * tt;
                    double y = c.y + Math.sin(el) * sp * tt - 5 * tt * tt;
                    if (y < fy) continue;
                    float s = (0.07f + 0.07f * h(i, 5)) * (1 - u * 0.6f);
                    Vector3f p = new Vector3f(c).fma((float) (Math.cos(th) * Math.cos(el) * d), fr)
                            .fma((float) (Math.sin(th) * Math.cos(el) * d), back);
                    p.y = (float) y;
                    kit.box(false, p, new Quaternionf().rotationY(a / 80 + i), s, s, s, gpal[i % 5]);
                }
            }
            if (a < 160) kit.glow(b.front(c, 0.2f), 2.1f * (1 - a / 160) + 0.4f, WHITE, 0.45f * (1 - a / 160));
            if (a < 300) kit.glow(c, 2.4f, PINK, 0.3f * (1 - a / 300));
            if (a < 320) ev.add(new Object[] {holdW, 3f, a, 0.7f, 0.045f, true});
        }
        // ---- chips wound up into the tip ----
        if (t < REL) {
            for (int i = 0; i < NDB; i++) {
                int beat = i % 3;
                float t0 = BEATS[beat] + h(i, 1) * 260, life = 520 + 200 * h(i, 4), u = (t - t0) / life;
                if (u < 0 || u >= 1) continue;
                double an = h(i, 2) * 6.283, r0 = 1.4 + 2.6 * h(i, 3);
                float lift = sm(u / 0.3f), sw = (float) Math.pow(u, 1.4);
                double r = r0 * (1 - sw), aa = an + sw * 4.2;
                Vector3f base = at0(Math.cos(aa) * r, fy + 0.05 + lift * 0.4 - (eye0.y - eye.y), Math.sin(aa) * r, eye);
                Vector3f p = base.lerp(c, sw * sw);
                float s = (0.07f + 0.07f * h(i, 5)) * (1 - 0.75f * sw) * (u > 0.92f ? (1 - u) / 0.08f : 1) + 0.003f, stt = 1 + 2.2f * sw * sw;
                kit.box(false, p, new Quaternionf(flat).rotateY((float) -aa), s * stt, s, s, gpal[i % 5]);
            }
        }
        // ---- the last grain at the tip, through the dash ----
        if (t >= BURST + 40 && t < SLASH + 60) {
            Vector3f tp = rel(tipW, eye);
            InfinityFx.Basis bt = new InfinityFx.Basis().at(tp);
            float k = t > SLASH ? 1 - (t - SLASH) / 60 : 1, r = 0.05f * k + 0.01f;
            for (int i = 0; i < 14; i++) {
                double th = i / 14.0 * 6.283 + t / 50;
                kit.box(false, bt.at(tp, (float) (r * Math.cos(th)), (float) (r * Math.sin(th)), -0.03f), bt.Q, 0.018f, 0.018f, 0.018f,
                        i % 3 != 0 ? GOLD : CREAM);
            }
            float s = 0.035f * k + 0.005f;
            kit.box(false, tp, bt.Q, s, s, s, VOID);
        }
        // ---- the cut: the blade's echo lands it ----
        {
            float a = t - SLASH + 60;
            if (a >= 0 && a < 480) {
                Vec3 scW = view.at(0, -0.32f, -1.9f);
                Vector3f sc = rel(scW, eye);
                InfinityFx.Basis bs = new InfinityFx.Basis().at(sc);
                double phi = 0.12, th0 = 4.4 / 2 / 3;
                float prog = cl(a / 60), close = a < 100 ? 0 : cl((a - 100) / 300) * 1.35f, hot = a < 160 ? 1 - cl((a - 100) / 60) * 0.6f : 0;
                InfinityFx.crescent(kit, bs, sc, phi, 4.4f, 3, 0.2f, prog, Math.min(close, 1.35f), hot, 5, 0.03f, InfinityFx.Tone.EVOLVE);
                if (a < 180) {
                    double th = a < 60 ? -th0 + 2 * th0 * prog : th0 + 0.2 * cl((a - 100) / 80);
                    float dis = cl((a - 100) / 80);
                    if (a < 100) for (int gh = 2; gh >= 1; gh--) InfinityFx.echo(kit, bs, sc, phi, 3, th - gh * 0.07, gh, 0, 5, 0.06f, InfinityFx.Tone.EVOLVE);
                    InfinityFx.echo(kit, bs, sc, phi, 3, th, 0, dis, 5, 0.06f, InfinityFx.Tone.EVOLVE);
                }
                if (a >= 60 && a < 200) kit.glow(new Vector3f(sc).fma(-0.2f, bs.D), 1.6f, GOLD, 0.45f * (1 - (a - 60) / 140));
                if (a >= 60 && a < 360) ev.add(new Object[] {scW, 1.4f, a - 60, 0.35f, 0.02f, false});
            }
        }
        // ---- the ground ring ----
        ground.clear();
        if (t < BURST) {
            float[] notch = {4, 3.65f, 3.3f, 2.95f};
            float R = notch[0];
            for (int i = 1; i < BEATS.length; i++) R += (notch[i] - notch[i - 1]) * sm((t - BEATS[i]) / 90);
            float sweep = cl((t - START) / 180);
            ground.ring(R, t - START < 160 ? WHITE : LIL, 1, sweep, 1.57, 0, VIO);
            double dr = R + 0.25;
            int nd = (int) Math.ceil(dr * 16 * 6.3);
            for (int i = 0; i < nd * sweep; i += 3) {
                double th = 1.57 + (double) i / nd * 6.283 + t / 1800;
                ground.put(dr * Math.cos(th), dr * Math.sin(th), IND, 0.8);
            }
            for (int j = 0; j < 40; j++) {
                int beat = j < 8 ? 0 : j < 20 ? 1 : 2;
                float tb = BEATS[beat] + (beat == 0 ? j * 26 : beat == 1 ? (j - 8) * 28 : (j - 20) * 14), u = (t - tb) / 640;
                if (u < 0 || u >= 1) continue;
                double r = 0.4 + (R - 0.4) * (1 - Math.pow(u, 1.4)), thc = h(j, 1) * 6.28 + 2.4 * Math.pow(u, 1.5);
                double span = (0.8 - 0.35 * u) * Math.min(1, (t - tb) / 90);
                int n = (int) Math.ceil(r * span * 16 * 1.5);
                for (int i = 0; i <= n; i++) {
                    double f = (double) i / Math.max(1, n), th = thc - span * f;
                    int col = f < 0.06 ? WHITE : u < 0.4f ? LIL : u < 0.75f ? PINK : GOLD;
                    ground.put(r * Math.cos(th), r * Math.sin(th), col, (1 - f * 0.7) * (u > 0.9f ? (1 - u) * 10 : 1));
                }
            }
        } else if (t < BURST + 520) {
            float u = (t - BURST) / 520;
            ground.ring(2.95 + 3.2 * (1 - Math.pow(1 - u, 2.4)), u < 0.2f ? WHITE : CREAM, 1, 1, 0, cl((u - 0.35f) / 0.65f), GOLD);
        }
        // ---- the tear along the dash ----
        if (t >= D0) tear(kit, t, fy, eye);
        ground.draw(buffers, m, new Vector3f((float) (eye0.x - eye.x), fy + 0.015f, (float) (eye0.z - eye.z)));
        kit.flush(buffers);
        for (Object[] e : ev) {
            Vec3 p = (Vec3) e[0];
            float r = (float) e[1], age = (float) e[2], s = (float) e[3], shake = (float) e[4];
            boolean big = (boolean) e[5];
            if (s >= 0.3f) shocks.add(new GalaxyShockPost.Shock(p, age, Math.min(2.4f, r * 0.5f + s)));
            if (age < dt && own) CameraShakeState.kick(shake * 2, big ? 5 : 2, 0);
        }
    }

    private void tear(InfinityFx.Kit kit, float t, float fy, Vec3 eye) {
        float p = 0.0625f, zs = -0.5f, zf = -5.6f, front = zs + (zf - zs) * cl((t - D0) / (D1 - D0)), w0 = 0.3f;
        float a0 = zs, a1 = front;
        float mid = (zs + zf) / 2;
        if (t > CLOSE) {
            if (!evolved || t > EVO_HOLD) {
                float u = sm((t - (evolved ? EVO_HOLD : CLOSE)) / 360);
                a0 = zs + (mid - zs) * u;
                a1 = zf + (mid - zf) * u;
            } else {
                float u = sm((t - CLOSE) / 220);
                a0 = zs + (mid + 1.5f - zs) * u;
                a1 = zf + (mid - 1.5f - zf) * u;
            }
        }
        float y0 = (float) (floorY - eye0.y);
        float len = a0 - a1;
        int rows = (int) Math.floor(len / p);
        for (int r = 0; r <= rows; r++) {
            float z = a0 - r * p, u = rows != 0 ? (float) r / rows : 0.5f;
            float w = w0 * (float) Math.pow(Math.max(0, Math.sin(Math.PI * u)), 0.6);
            int nw = Math.round(w / p);
            if (nw < 1) {
                kit.box(false, at0(0, y0 + 0.016, z, eye), flat, p, 0.012f, p, h(r, Math.floor(t / 50)) < 0.3f ? GOLD : WHITE);
                continue;
            }
            for (int x = -nw + 1; x < nw; x++) {
                boolean star = h(r * 31 + x + 1000, 7) > 0.93f;
                kit.box(false, at0(x * p, y0 + 0.006, z, eye), flat, p, 0.012f, p,
                        star ? (h(r + x, Math.floor(t / 70)) < 0.5f ? WHITE : LIL) : (Math.abs(x) > nw - 3 ? VOID2 : VOID));
            }
            for (int sg = -1; sg <= 1; sg += 2) {
                kit.box(false, at0(sg * nw * p, y0 + 0.016, z, eye), flat, p, 0.014f, p, WHITE);
                kit.box(false, at0(sg * (nw + 1) * p, y0 + 0.02, z, eye), flat, p, 0.016f, p, GOLD);
                if (nw > 1) {
                    float lift = 0.03f + 0.04f * h(r, sg + 3);
                    kit.box(false, at0(sg * (nw + 2.4) * p, y0 + lift, z, eye), new Quaternionf(flat).rotateZ(-sg * 0.5f),
                            p * 1.6f, p * 0.8f, p * 1.1f, gpal[(r + (sg > 0 ? 1 : 3)) % 5]);
                }
            }
        }
        if (evolved && t > CLOSE && t < EVO_HOLD + 200) {
            for (int i = 0; i < 26; i++) {
                double v = ((t - CLOSE) / 700.0 + h(i, 1)) % 1, z = a1 + (a0 - a1) * h(i, 2), x = (h(i, 3) - 0.5) * 0.3 * (1 - v);
                kit.box(false, at0(x, y0 + 0.05 + 1.3 * (1 - v), z, eye), flat, 0.035f, 0.035f, 0.035f, i % 3 != 0 ? GOLD : CREAM);
            }
        }
        float shut = evolved ? EVO_HOLD : CLOSE;
        if (t >= shut + 300 && t < shut + 480) {
            float a = t - shut - 300;
            kit.glow(at0(0, y0 + 0.15, mid, eye), 1.2f * (1 - a / 180), GOLD, 0.6f * (1 - a / 180));
            kit.box(false, at0(0, y0 + 0.05, mid, eye), flat, 0.06f, 0.06f, 0.06f, WHITE);
        }
    }

    /** The tip hole's scale: three steps with a little overshoot. */
    private static float beatScale(float t) {
        float[] S = {0.12f, 0.17f, 0.22f, 0.27f};
        float s = 0;
        for (int i = 0; i < BEATS.length; i++) {
            double u = (t - BEATS[i]) / 140;
            if (u < 0) break;
            double c = 2.2, e = u >= 1 ? 1 : 1 + (c + 1) * Math.pow(u - 1, 3) + c * Math.pow(u - 1, 2);
            float prev = i != 0 ? S[i - 1] : 0;
            s = (float) (prev + (S[i] - prev) * e);
        }
        return s;
    }

    private static float beatSq(float t) {
        float q = 0;
        for (float b : BEATS) {
            float a = t - b;
            if (a >= 0 && a < 160) q = Math.max(q, a < 40 ? 1 : (float) Math.exp(-(a - 40) / 45));
        }
        return q;
    }
}
