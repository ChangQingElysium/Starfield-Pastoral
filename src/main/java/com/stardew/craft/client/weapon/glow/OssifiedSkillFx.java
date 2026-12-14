package com.stardew.craft.client.weapon.glow;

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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The ossified blade's two skills, drawn from the server's events.
 *
 * <p><b>Mark.</b> Three notches are carved one after another in the air before the target, each a
 * stroke of bone white with a tan edge and a plum shadow, chips falling from the carving point. They
 * hang there, breathing a little and shedding dust, for as long as the server keeps the mark; they
 * flicker out at its end, and when the bonus blow spends the mark they split and fall.
 *
 * <p><b>Execution.</b> Around the marked target a broken ring of bone is scratched into the ground,
 * twelve tallies of three inside it; with the chop, a ring of curved ribs ({@code ossified_rib})
 * bursts out of the ground leaning in. Each server pulse snaps the ribs further inward, a ring of
 * dust rushing to the centre and a rose light at its heart; the cage closes tighter with every
 * pulse. When the server ends it the ribs crack, sink and crumble into dust.
 */
public final class OssifiedSkillFx {
    private static final FxMesh RIB = new FxMesh("ossified_rib");
    private static final int WHITE = 0xFFF4E6, IVORY = 0xF2DCC0, TAN = 0xE0B888, OCHRE = 0xC88A50, UMBER = 0x8A5A3A,
            DUST = 0xB89C80, PLUM = 0x5A2E48, DEEP = 0x3A1C30, ROSE = 0xFF9EC4, PALE_ROSE = 0xFFD0E0, ASH = 0xD8C8B4;
    private static final float PX = 1 / 16f, MP = 0.028f;
    private static final int[] BONE_RAMP = {WHITE, IVORY, TAN, OCHRE}, DUST_RAMP = {ASH, DUST, UMBER}, ROSE_RAMP = {PALE_ROSE, ROSE, PLUM};
    /** The chop lands this long after the circle starts; the first pulse is shown then. */
    private static final double CHOP_MS = 260, CARVE_MS = 90, RIB_RISE_MS = 160, CRUMBLE_MS = 520;
    private static final int RIBS = 16;

    private static final class Mark {
        final int target;
        final double start;
        double end, spent = -1, nextDust;

        Mark(int target, double start, double end) {
            this.target = target;
            this.start = start;
            this.end = end;
            this.nextDust = start + 400;
        }
    }

    private record Tick(double x, double y, double z, double at, int col) {}

    private record Rib(Vec3 base, double inX, double inZ, float size, double delay, double crumble) {}

    private static final class Circle {
        final int caster;
        final double start, limit;
        final Vec3 centre;
        final float radius;
        final List<Tick> ring = new ArrayList<>();
        final List<Rib> ribs = new ArrayList<>();
        final List<Double> pulses = new ArrayList<>();
        double end = -1, nextMote, face, gy;
        int pulsesSounded;
        boolean risen, crumbled;

        Circle(int caster, double start, Vec3 centre, float radius, double limit) {
            this.caster = caster;
            this.start = start;
            this.centre = centre;
            this.radius = radius;
            this.limit = limit;
            this.nextMote = start + CHOP_MS;
        }

        /** When the {@code i}th pulse is shown: never before the chop. */
        double shown(int i) {
            return Math.max(pulses.get(i), start + CHOP_MS);
        }
    }

    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    private static final Map<Integer, Mark> MARKS = new HashMap<>();
    private static final List<Circle> CIRCLES = new ArrayList<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    private static long seed = 29;

    private OssifiedSkillFx() {}

    public static void clear() {
        MARKS.clear();
        CIRCLES.clear();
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

    /** The server marked (or re-marked) {@code target} for {@code durationTicks}; 0 clears it. */
    public static void mark(int target, int durationTicks, double now) {
        if (durationTicks <= 0) {
            Mark m = MARKS.get(target);
            if (m != null) m.end = Math.min(m.end, now);
            return;
        }
        Mark old = MARKS.get(target);
        if (old != null && old.spent < 0 && now < old.end) old.end = now + durationTicks * 50.0;
        else MARKS.put(target, new Mark(target, now, now + durationTicks * 50.0));
    }

    /** The bonus blow spent the mark on {@code target}. */
    public static void spend(int target, double now) {
        Mark m = MARKS.get(target);
        if (m != null && m.spent < 0) m.spent = now;
    }

    public static void circle(ClientLevel level, int caster, Vec3 centre, float radius, int durationTicks, double now) {
        CIRCLES.removeIf(c -> c.caster == caster);
        Circle c = new Circle(caster, now, centre, radius, now + durationTicks * 50.0 + 800);
        CIRCLES.add(c);
        Entity actor = level.getEntity(caster);
        double y0 = centre.y + 0.6;
        // Facing the caster the scratching begins, and runs round both ways
        double face = actor == null ? 0 : Math.atan2(actor.getZ() - centre.z, actor.getX() - centre.x);
        c.face = face;
        c.gy = ground(level, actor, centre.x, y0, centre.z);
        int n = (int) Math.round(Math.PI * 2 * radius / PX);
        for (int i = 0; i < n; i++) {
            double f = i / (double) n, a = face + Math.PI * 2 * f;
            double around = Math.min(f, 1 - f) * 2;
            // Broken: gaps every so often, the line wavering a pixel in and out
            int seg = i / 9;
            if ((seg * 7 + 3) % 11 == 0 || (i % 9 == 0 && rnd() < 0.5)) continue;
            double r = radius + ((seg * 5 % 3) - 1) * PX * 0.8;
            double x = centre.x + Math.cos(a) * r, z = centre.z + Math.sin(a) * r;
            double at = 200 + 220 * around;
            int col = i % 13 == 0 ? TAN : (i * 7 % 5 == 0 ? IVORY : WHITE);
            double gy = ground(level, actor, x, y0, z);
            c.ring.add(new Tick(x, gy, z, at, col));
            // Plum shadow just inside the line
            double xi = centre.x + Math.cos(a) * (r - PX), zi = centre.z + Math.sin(a) * (r - PX);
            c.ring.add(new Tick(xi, gy, zi, at + 20, i % 4 == 0 ? DEEP : PLUM));
        }
        // Twelve tallies of three inside the ring
        for (int k = 0; k < 12; k++) {
            double a = face + Math.PI * 2 * k / 12 + Math.PI / 12;
            double tx = -Math.sin(a), tz = Math.cos(a);
            for (int j = -1; j <= 1; j++) {
                for (int s = 0; s < 6; s++) {
                    double r = radius - 0.35 - s * PX;
                    double x = centre.x + Math.cos(a) * r + tx * j * 3 * PX, z = centre.z + Math.sin(a) * r + tz * j * 3 * PX;
                    c.ring.add(new Tick(x, ground(level, actor, x, y0, z), z, 330 + k * 12 + (j + 1) * 25 + s * 6, s == 0 ? TAN : IVORY));
                }
            }
        }
        // The ribs: around the ring, leaning in
        for (int i = 0; i < RIBS; i++) {
            double a = face + Math.PI * 2 * (i + 0.5) / RIBS + (rnd() - 0.5) * 0.08;
            double r = radius + 0.05;
            double x = centre.x + Math.cos(a) * r, z = centre.z + Math.sin(a) * r;
            double around = Math.min(i + 0.5, RIBS - i - 0.5) / (RIBS / 2.0);
            c.ribs.add(new Rib(new Vec3(x, ground(level, actor, x, y0, z), z), -Math.cos(a), -Math.sin(a), (float) (2.1 + rnd() * 0.5),
                    around * 90, rnd() * 180));
        }
    }

    public static void pulse(int caster, double now) {
        for (Circle c : CIRCLES) if (c.caster == caster && c.end < 0) c.pulses.add(now);
    }

    public static void end(int caster, double now) {
        for (Circle c : CIRCLES) if (c.caster == caster && c.end < 0) c.end = now;
    }

    /** How much later than now a pulse's hit should show, so it lands with the shown pulse. */
    public static double pulseLag(int caster, double now) {
        for (Circle c : CIRCLES) if (c.caster == caster) return Math.max(0, c.start + CHOP_MS - now);
        return 0;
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

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(right).cross(up);
        Vector3f flatR = new Vector3f(1, 0, 0), flatU = new Vector3f(0, 0, 1);
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), streak = new ArrayList<>(), pixels = new ArrayList<>(),
                meshes = new ArrayList<>();

        // ------------------------------------------------ marks
        for (Iterator<Mark> it = MARKS.values().iterator(); it.hasNext();) {
            Mark mk = it.next();
            Entity e = level.getEntity(mk.target);
            double t = now - mk.start;
            if (e == null || !e.isAlive() || now > mk.end + 200 || (mk.spent >= 0 && now > mk.spent + 400)) {
                it.remove();
                continue;
            }
            // Before the target, toward the camera
            Vec3 c = e.getPosition((float) ((now / 50) % 1)).add(0, e.getBbHeight() * 0.62, 0);
            Vec3 toCam = cam.subtract(c);
            double dl = Math.sqrt(toCam.x * toCam.x + toCam.z * toCam.z);
            if (dl > 0.01) c = c.add(toCam.x / dl * (e.getBbWidth() * 0.6 + 0.08), 0, toCam.z / dl * (e.getBbWidth() * 0.6 + 0.08));
            c = c.add(0, Math.sin(now / 260 + mk.target) * 0.025, 0);
            Vector3f at = rel(c, cam);
            float nm = near(at);
            if (nm <= 0) continue;
            double st = mk.spent < 0 ? -1 : now - mk.spent;
            double tail = clamp((mk.end - now) / 500);
            for (int i = 0; i < 3; i++) {
                double tt = t - 110 * i;
                if (tt < 0) continue;
                double reach = clamp(tt / CARVE_MS);
                float ox = (i - 1) * 5;
                int len = 11;
                for (int s = 0; s <= len * reach; s++) {
                    // Bottom pixels go first as it fades
                    if (tail < 1 && s < len * (1 - tail) && ((int) (now / 40) + s) % 3 != 0) continue;
                    float fx = ox - 3 + 6f * s / len, fy = 5.5f - 11f * s / len;
                    float sp = 0;
                    if (st >= 0) {
                        if (st > 260) continue;
                        // Split at the middle and fall apart
                        sp = (float) (st / 260 * 4);
                        fx += s < len / 2 ? -sp : sp;
                        fy -= sp * sp * 0.6f;
                    }
                    boolean end = s == 0 || s == len;
                    boolean head = reach < 1 && s >= (int) (len * reach) - 1;
                    int core = head || tt < CARVE_MS + 60 ? WHITE : st >= 0 ? (st < 80 ? WHITE : IVORY) : (s % 4 == 1 ? IVORY : WHITE);
                    float px = fx, py = fy;
                    Vector3f p = new Vector3f(at).add(new Vector3f(right).mul(px * MP)).add(new Vector3f(up).mul(py * MP));
                    pixels.add(() -> PixelCanvas.square(buffers, m0, p, right, up, MP, core));
                    if (!end) {
                        Vector3f l = new Vector3f(p).add(new Vector3f(right).mul(-MP));
                        Vector3f sh = new Vector3f(p).add(new Vector3f(right).mul(MP)).add(new Vector3f(up).mul(-MP * 0.5f));
                        int lc = s % 3 == 0 ? OCHRE : TAN, sc = s % 5 == 0 ? DEEP : PLUM;
                        pixels.add(() -> PixelCanvas.square(buffers, m0, l, right, up, MP, lc));
                        pixels.add(() -> PixelCanvas.square(buffers, m0, sh, right, up, MP, sc));
                    }
                }
                // The carving point: a flash and chips
                if (reach < 1) {
                    float s = (float) (len * reach);
                    Vector3f tip = new Vector3f(at).add(new Vector3f(right).mul((ox - 3 + 6 * s / len) * MP))
                            .add(new Vector3f(up).mul((5.5f - 11 * s / len) * MP));
                    flash.add(() -> SoftFx.billboard(out[0], m0, tip, right, up, 0.12f, 0, PALE_ROSE, 0.6f * nm));
                    if (rnd() < 0.6) {
                        Vec3 w = cam.add(tip.x, tip.y, tip.z);
                        MOTES.add(new Mote(w, new Vec3((rnd() - 0.5) * 0.6, 0.4 + rnd() * 0.6, (rnd() - 0.5) * 0.6), now, 380 + rnd() * 200, 6,
                                PX * 0.8f, BONE_RAMP));
                    }
                }
            }
            // Soft rose behind the notches; a flare while carving
            float ga = (float) ((t < 400 ? 0.3 : 0.14 + 0.04 * Math.sin(now / 260)) * tail) * nm;
            if (st >= 0) ga *= (float) clamp(1 - st / 300);
            float gg = ga;
            glow.add(() -> SoftFx.billboard(out[0], m0, at, right, up, 0.42f, 0, 0xE07898, gg));
            if (st >= 0 && st < 120) {
                float fa = (float) (0.6 * (1 - st / 120)) * nm;
                flash.add(() -> SoftFx.billboard(out[0], m0, at, right, up, 0.35f, 0, WHITE, fa));
            }
            if (st >= 0 && st < 30) {
                for (int i = 0; i < 12; i++) {
                    Vec3 w = c.add((rnd() - 0.5) * 0.5, (rnd() - 0.5) * 0.5, (rnd() - 0.5) * 0.3);
                    MOTES.add(new Mote(w, new Vec3((rnd() - 0.5) * 1.6, rnd() * 1.2, (rnd() - 0.5) * 1.6), now, 420 + rnd() * 240, 9,
                            PX * (float) (0.9 + rnd() * 0.5), i % 4 == 0 ? ROSE_RAMP : BONE_RAMP));
                }
            }
            // Dust shed now and then
            if (st < 0 && t > 400 && now >= mk.nextDust) {
                mk.nextDust = now + 160 + rnd() * 200;
                Vec3 w = c.add((rnd() - 0.5) * 0.3, -0.1 - rnd() * 0.2, (rnd() - 0.5) * 0.3);
                MOTES.add(new Mote(w, new Vec3((rnd() - 0.5) * 0.15, -0.15, (rnd() - 0.5) * 0.15), now, 700 + rnd() * 400, 0.3,
                        PX * 0.8f, DUST_RAMP));
            }
        }

        // ------------------------------------------------ execution circles
        for (Iterator<Circle> it = CIRCLES.iterator(); it.hasNext();) {
            Circle c = it.next();
            double t = now - c.start;
            if (c.end < 0 && now > c.limit) c.end = now;
            double et = c.end < 0 ? -1 : now - c.end;
            if (et > CRUMBLE_MS + 500) {
                it.remove();
                continue;
            }
            double gone = et < 0 ? 0 : clamp(et / (CRUMBLE_MS + 300));
            // How many pulses are shown, and how far the latest has snapped
            int shown = 0;
            double lastPt = -1;
            for (int i = 0; i < c.pulses.size(); i++) {
                double s = c.shown(i);
                if (now >= s) {
                    shown++;
                    lastPt = now - s;
                }
            }
            while (c.pulsesSounded < shown) {
                c.pulsesSounded++;
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 0.9f,
                        0.55f + 0.08f * c.pulsesSounded, false);
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 0.35f,
                        0.5f, false);
                // Dust kicked up at every rib
                for (Rib r : c.ribs) {
                    MOTES.add(new Mote(r.base().add(0, 0.05, 0), new Vec3(r.inX() * (0.6 + rnd()), 0.6 + rnd() * 0.8,
                            r.inZ() * (0.6 + rnd())), now, 500 + rnd() * 300, 3, PX * (float) (1 + rnd() * 0.6), DUST_RAMP));
                }
            }
            // The ring scratched in
            int idx = 0;
            for (Tick k : c.ring) {
                idx++;
                double age = t - k.at();
                if (age < 0) continue;
                if (gone > 0 && (idx * 7 % 10) < gone * 10) continue;
                int col = age < 50 ? WHITE : k.col();
                if (lastPt >= 0 && lastPt < 120 && idx % 3 == 0) col = PALE_ROSE;
                int cc = col;
                Vector3f p = rel(k.x(), k.y() + 0.03, k.z(), cam);
                pixels.add(() -> PixelCanvas.square(buffers, m0, p, flatR, flatU, PX, cc));
            }
            // The scratch point running round
            if (t >= 200 && t < 420) {
                for (int s = -1; s <= 1; s += 2) {
                    double a = c.face + s * Math.PI * (t - 200) / 220;
                    Vector3f p = rel(c.centre.x + Math.cos(a) * c.radius, c.gy + 0.1, c.centre.z + Math.sin(a) * c.radius, cam);
                    float nm = near(p);
                    flash.add(() -> SoftFx.billboard(out[0], m0, p, right, up, 0.18f, 0, PALE_ROSE, 0.55f * nm));
                }
            }
            // A faint rose over the floor of the circle, brighter on each pulse
            if (t >= 200) {
                float a = (float) (0.06 * clamp((t - 200) / 300) * (1 - gone));
                if (lastPt >= 0 && lastPt < 400) a += (float) (0.16 * (1 - lastPt / 400));
                float aa = a;
                Vector3f g = rel(c.centre.x, c.gy + 0.05, c.centre.z, cam);
                float rr = c.radius * 0.9f;
                glow.add(() -> SoftFx.quad(out[0], m0, g, new Vector3f(rr, 0, 0), new Vector3f(0, 0, rr), 0xE07898, aa));
            }
            // Each pulse: dust rushing in to the centre, a rose light there
            if (lastPt >= 0 && lastPt < 320 && et < 0) {
                double q = lastPt / 320, rr = c.radius * (1 - 0.85 * (1 - Math.pow(1 - q, 2)));
                int n = 72;
                for (int i = 0; i < n; i++) {
                    if ((i * 5 + shown) % 4 == 0) continue;
                    double a = Math.PI * 2 * i / n + q * 0.4;
                    double x = c.centre.x + Math.cos(a) * rr, z = c.centre.z + Math.sin(a) * rr;
                    int col = q < 0.3 ? ASH : q < 0.7 ? DUST : UMBER;
                    Vector3f p = rel(x, c.gy + 0.06 + 0.1 * Math.sin(q * Math.PI), z, cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, p, right, up, PX * 1.2f, col));
                }
                Vector3f g = rel(c.centre.x, c.gy + 0.6, c.centre.z, cam);
                float nm = near(g), fa = (float) (q > 0.6 ? 0.5 * (1 - (q - 0.6) / 0.4) : 0.5 * q / 0.6) * nm;
                flash.add(() -> SoftFx.billboard(out[0], m0, g, right, up, 0.6f, 0, PALE_ROSE, fa));
                glow.add(() -> SoftFx.billboard(out[0], m0, g, right, up, 1.3f, 0, 0xE07898, fa * 0.6f));
            }
            // The ribs
            double lean = Math.toRadians(10 + 13 * Math.max(0, shown - 1));
            if (lastPt >= 0 && lastPt < 140 && shown > 1) {
                double q = lastPt / 140, ov = Math.sin(q * Math.PI) * 0.25;
                lean = Math.toRadians(10 + 13 * (shown - 2) + 13 * (Math.min(1, q * 1.6) + ov));
            }
            boolean anyCrumble = false;
            for (Rib r : c.ribs) {
                double rt = t - CHOP_MS - r.delay();
                if (rt < 0) continue;
                double rise = 1 - Math.pow(1 - clamp(rt / RIB_RISE_MS), 3);
                double ct = et < 0 ? -1 : et - r.crumble() * 0.5;
                double cq = ct < 0 ? 0 : clamp(ct / CRUMBLE_MS);
                if (cq >= 1) continue;
                if (cq > 0) anyCrumble = true;
                double l = lean * rise + (rise < 1 ? Math.toRadians(-8) * (1 - rise) : 0) - cq * Math.toRadians(14);
                Vector3f in = new Vector3f((float) r.inX(), 0, (float) r.inZ());
                Vector3f u = new Vector3f(0, (float) Math.cos(l), 0).add(new Vector3f(in).mul((float) Math.sin(l)));
                Vector3f f = new Vector3f(0, (float) -Math.sin(l), 0).add(new Vector3f(in).mul((float) Math.cos(l)));
                Vector3f rr = new Vector3f(u).cross(f).normalize();
                float sz = r.size(), height = sz * 0.75f;
                float down = (float) ((1 - rise) * height + 0.1f * sz + cq * cq * 0.6 * height);
                Vector3f origin = rel(r.base(), cam).sub(new Vector3f(u).mul(down));
                Matrix4f frame = FxMesh.frame(origin, rr, u, f, sz);
                float thin = (float) (1 - 0.55 * cq);
                int tint = rt < 60 ? 0xFFFFFF : lastPt >= 0 && lastPt < 90 && et < 0 ? 0xFFF0F4 : lerp(0xFFFFFF, 0xA89080, (float) cq);
                meshes.add(() -> RIB.part(out[0], m0, frame, "rib", null, null, thin, 1, thin, tint));
                if (rt < 120 || (lastPt >= 0 && lastPt < 110 && et < 0)) {
                    double sq = rt < 120 ? 1 - rt / 120 : 1 - lastPt / 110;
                    Vector3f b0 = rel(r.base(), cam), tip = new Vector3f(b0).add(new Vector3f(u).mul(height * (float) rise));
                    float a = (float) (0.4 * sq) * near(b0);
                    streak.add(() -> SoftFx.streak(out[0], m0, b0, tip, view, 0.16f * sz, 0xFFC0D8, a));
                }
                if (rt >= 0 && rt < 50 && rnd() < 0.5) {
                    MOTES.add(new Mote(r.base().add(0, 0.05, 0), new Vec3((rnd() - 0.5) * 1.2, 1.2 + rnd() * 1.2, (rnd() - 0.5) * 1.2), now,
                            380 + rnd() * 220, 9, PX * (float) (1 + rnd() * 0.5), BONE_RAMP));
                }
                if (cq > 0 && cq < 0.75 && rnd() < 0.3) {
                    Vec3 p = r.base().add(u.x * height * rnd(), u.y * height * rnd(), u.z * height * rnd());
                    MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 0.8, rnd() * 0.4, (rnd() - 0.5) * 0.8), now, 420 + rnd() * 300, 7,
                            PX * (float) (1 + rnd() * 0.5), rnd() < 0.5 ? BONE_RAMP : DUST_RAMP));
                }
            }
            if (!c.risen && t >= CHOP_MS) {
                c.risen = true;
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.BONE_BLOCK_PLACE, SoundSource.PLAYERS, 1f, 0.6f, false);
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.SKELETON_STEP, SoundSource.PLAYERS, 0.8f, 0.5f, false);
            }
            if (anyCrumble && !c.crumbled) {
                c.crumbled = true;
                level.playLocalSound(c.centre.x, c.centre.y, c.centre.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 0.8f, 0.8f, false);
            }
            // Ash rising off the floor
            if (t >= CHOP_MS && et < 0 && now >= c.nextMote) {
                c.nextMote = now + 70;
                double a = rnd() * Math.PI * 2, r = Math.sqrt(rnd()) * c.radius * 0.95;
                Vec3 p = new Vec3(c.centre.x + Math.cos(a) * r, c.gy + 0.05, c.centre.z + Math.sin(a) * r);
                MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 0.1, 0.35 + rnd() * 0.35, (rnd() - 0.5) * 0.1), now, 700 + rnd() * 500, -0.2,
                        PX * 0.9f, rnd() < 0.3 ? ROSE_RAMP : DUST_RAMP));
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
            out[0] = RIB.begin(buffers);
            meshes.forEach(Runnable::run);
            RIB.end(buffers);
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
