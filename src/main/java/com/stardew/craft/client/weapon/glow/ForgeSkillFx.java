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
import net.minecraft.client.Minecraft;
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
 * The tempered broadsword's skills, drawn in the world. One motif: iron off the forge.
 *
 * <p><b>Quench.</b> Where the quench cut lands, a seam opens in the target and heats while the
 * server holds the blast back: dark red, then red, orange, yellow and white, growing branches and
 * spitting sparks, a crackle quickening. The blast itself is a burst of sparks and steam
 * ({@link ForgeHitBurst}); here a ring of steam puffs swells and rises round the target, and the
 * seam's last pixels fly.
 *
 * <p><b>Billets.</b> Each billet the server throws is drawn as a forged bar ({@code forge_billet}):
 * white-hot in the middle, its hammered ends black, lying along its flight and rolling slowly. A
 * trail of heat follows it, pixels cooling from yellow to red to iron, embers dripping off and a
 * thread of scale smoke; where it goes out a few sparks scatter.
 *
 * <p><b>Fire ring.</b> Where a billet bursts, a ring of flame tongues runs out along the real ground
 * to the server's radius, then dies down at the edge. It leaves a scorched ring with embers in it
 * that cools and fades.
 */
public final class ForgeSkillFx {
    private static final FxMesh BILLET = new FxMesh("forge_billet");
    private static final int WHITE = 0xFFF6D8, YELLOW = 0xFFD45A, ORANGE = 0xFF9A2E, DEEP = 0xE0601A, RED = 0xB8301A,
            DARK = 0x6E1C14, SCALE = 0x3A2A24, IRON = 0x1E1614, STEAM = 0xF4F0EA, STEAM2 = 0xC8C2BC, STEAM3 = 0x8E8884,
            LIGHT = 0xFF7A20;
    private static final float PX = 1 / 16f, SP = PX * 1.35f;
    private static final int[] SPARK = {WHITE, YELLOW, ORANGE, RED}, EMBER = {YELLOW, ORANGE, RED, DARK},
            SMOKE = {SCALE, SCALE, 0x2A2220}, PUFF = {STEAM, STEAM2, STEAM3};
    private static final int RING_SEG = 56, RING_SLICES = 8;

    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    /** A heat seam on a quenched target. */
    private static final class Seam {
        final int target, salt;
        final double start, length;
        double end = -1, nextCrackle, nextSpark;
        final List<int[]> px = new ArrayList<>();
        final List<Float> order = new ArrayList<>();

        Seam(int target, double start, double length, int salt) {
            this.target = target;
            this.start = start;
            this.length = length;
            this.salt = salt;
            this.nextCrackle = start + 120;
            this.nextSpark = start + 80;
            // A zigzag down and across, with two short branches off it
            double ang = -0.75 - 0.4 * h32(salt, 1, 3);
            double dx = Math.cos(ang), dy = Math.sin(ang), nx = -dy, ny = dx;
            int steps = 14;
            for (int i = 0; i <= steps; i++) {
                double s = i - steps / 2.0, side = ((i * 3 + salt) % 4 < 2 ? 0.6 : -0.6) * (Math.abs(s) > 1 ? 1 : 0);
                add((int) Math.round(dx * s + nx * side), (int) Math.round(dy * s + ny * side), (float) (Math.abs(s) / (steps / 2.0)));
            }
            for (int b = 0; b < 2; b++) {
                double s0 = (b == 0 ? -3.5 : 4), ba = ang + (b == 0 ? 0.9 : -1.0);
                double bx = Math.cos(ba), by = Math.sin(ba);
                for (int j = 1; j <= 3; j++) {
                    add((int) Math.round(dx * s0 + bx * j), (int) Math.round(dy * s0 + by * j), 0.55f + 0.15f * j);
                }
            }
        }

        private void add(int x, int y, float o) {
            for (int[] p : px) if (p[0] == x && p[1] == y) return;
            px.add(new int[] {x, y});
            order.add(o);
        }
    }

    /** A billet in flight, followed for its trail. */
    private static final class Billet {
        final int id;
        final List<Vec3> trail = new ArrayList<>();
        final double born;
        double seen, nextEmber;
        Vec3 last, dir = new Vec3(0, 0, 1);

        Billet(int id, double now) {
            this.id = id;
            this.born = now;
            this.seen = now;
            this.nextEmber = now;
        }
    }

    /** A fire ring running out along the ground. */
    private static final class Ring {
        final long id;
        final Vec3 c;
        final float radius;
        final double start, grow;
        double end = -1;
        final Vec3[][] floor = new Vec3[RING_SLICES + 1][RING_SEG];

        Ring(long id, Vec3 c, float radius, double start, double grow) {
            this.id = id;
            this.c = c;
            this.radius = radius;
            this.start = start;
            this.grow = grow;
        }
    }

    private static final List<Mote> MOTES = new ArrayList<>();
    private static final Map<Integer, Seam> SEAMS = new HashMap<>();
    private static final Map<Integer, Billet> BILLETS = new HashMap<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    /** Steam rings round a blast: x, y, z, start. */
    private static final List<double[]> STEAMS = new ArrayList<>();
    private static long seed = 53;

    private ForgeSkillFx() {}

    public static void clear() {
        MOTES.clear();
        SEAMS.clear();
        BILLETS.clear();
        RINGS.clear();
        STEAMS.clear();
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    // ---------------------------------------------------------------- events

    /** The quench cut landed on {@code target}; the blast follows in {@code durationTicks}. */
    public static void heat(ClientLevel level, int target, int durationTicks, double now) {
        Seam s = SEAMS.get(target);
        if (s != null && s.end < 0 && now - s.start < 200) return;
        SEAMS.put(target, new Seam(target, now, durationTicks * 50.0, (int) (rnd() * 1000)));
        Entity e = level.getEntity(target);
        if (e != null) level.playLocalSound(e.getX(), e.getY() + 1, e.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.35f, 1.3f, false);
    }

    /** The server dropped the heat (blast fired, or the quench was cancelled). */
    public static void heatEnd(int target, double now) {
        Seam s = SEAMS.get(target);
        if (s != null && s.end < 0) s.end = now;
    }

    /** The blast went off at {@code at}: steam and the seam's last pixels. */
    public static void blast(ClientLevel level, int target, Vec3 at, double now) {
        Seam s = SEAMS.get(target);
        if (s != null) s.end = Math.min(s.end < 0 ? now : s.end, now);
        STEAMS.add(new double[] {at.x, at.y, at.z, now});
        while (STEAMS.size() > 12) com.stardew.craft.port.PortJava.removeFirst(STEAMS);
        for (int i = 0; i < 16; i++) {
            double a = rnd() * Math.PI * 2, sp = 2 + rnd() * 3;
            MOTES.add(new Mote(at, new Vec3(Math.cos(a) * sp, 1 + rnd() * 3, Math.sin(a) * sp), now, 300 + rnd() * 300, 14,
                    PX * (float) (0.9 + rnd() * 0.5), SPARK));
        }
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7f, 0.9f, false);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.25f, 0.6f, false);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.25f, 1.5f, false);
    }

    /** Sparks flung off the blade as the billets leave it. */
    public static void fling(ClientLevel level, Entity caster, double now) {
        Vec3 look = caster.getViewVector(1);
        Vec3 h = caster.getEyePosition(1).add(look.scale(0.9)).add(0, -0.35, 0);
        for (int i = 0; i < 12; i++) {
            Vec3 v = look.scale(3 + rnd() * 4).add((rnd() - 0.5) * 2, rnd() * 2, (rnd() - 0.5) * 2);
            MOTES.add(new Mote(h, v, now, 260 + rnd() * 220, 12, PX * (float) (0.8 + rnd() * 0.5), SPARK));
        }
        level.playLocalSound(h.x, h.y, h.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.45f, 0.8f, false);
        level.playLocalSound(h.x, h.y, h.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.25f, 1.4f, false);
    }

    /** A billet entity is on screen this frame (from its renderer). */
    public static void billet(Entity e, double now) {
        Billet b = BILLETS.computeIfAbsent(e.getId(), id -> new Billet(id, now));
        b.seen = now;
    }

    /** The server started ({@code active}) or ended a fire ring. */
    public static void ring(ClientLevel level, long id, boolean active, Vec3 c, float radius, int durationTicks, double now) {
        if (!active) {
            for (Ring r : RINGS) if (r.id == id && r.end < 0) r.end = Math.max(now, r.start + r.grow);
            return;
        }
        for (Ring r : RINGS) if (r.id == id) return;
        Ring r = new Ring(id, c, radius, now, durationTicks * 50.0);
        Entity actor = Minecraft.getInstance().player;
        for (int k = 0; k <= RING_SLICES; k++) {
            double rad = Math.max(0.25, radius * k / (double) RING_SLICES);
            for (int a = 0; a < RING_SEG; a++) {
                double ang = a * Math.PI * 2 / RING_SEG;
                BlockHitResult hit = WeaponGroundContact.find(level, actor, new Vec3(c.x + Math.cos(ang) * rad, c.y, c.z + Math.sin(ang) * rad));
                if (hit != null) r.floor[k][a] = hit.getLocation().add(0, 0.03, 0);
            }
        }
        RINGS.add(r);
        while (RINGS.size() > 16) com.stardew.craft.port.PortJava.removeFirst(RINGS);
        level.playLocalSound(c.x, c.y, c.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.4f, 0.7f, false);
        level.playLocalSound(c.x, c.y, c.z, SoundEvents.FIRE_AMBIENT, SoundSource.PLAYERS, 0.8f, 1.2f, false);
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

    /** A heat colour, 1 white-hot to 0 dark red. */
    private static int glowCol(double h) {
        return h > 0.86 ? WHITE : h > 0.66 ? YELLOW : h > 0.46 ? ORANGE : h > 0.26 ? RED : DARK;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(right).cross(up);
        Vector3f flatR = new Vector3f(1, 0, 0), flatU = new Vector3f(0, 0, 1), worldUp = new Vector3f(0, 1, 0);
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), streak = new ArrayList<>(), pixels = new ArrayList<>(), meshes = new ArrayList<>();

        // ------------------------------------------------ heat seams
        for (Iterator<Seam> it = SEAMS.values().iterator(); it.hasNext();) {
            Seam s = it.next();
            Entity e = level.getEntity(s.target);
            double t = now - s.start;
            if (e == null || !e.isAlive() || t > s.length + 1500 || (s.end >= 0 && now - s.end > 220)) {
                it.remove();
                continue;
            }
            double q = clamp(t / s.length), gone = s.end < 0 ? 0 : clamp((now - s.end) / 220);
            Vec3 mid = e.getPosition(partial).add(0, e.getBbHeight() * 0.58, 0);
            Vec3 toCam = cam.subtract(mid);
            double dl = toCam.length();
            if (dl < 1e-3) continue;
            Vec3 c = mid.add(toCam.scale(Math.min(dl - 0.3, e.getBbWidth() * 0.62) / dl));
            Vector3f cc = rel(c, cam);
            float nm = near(cc);
            // Crackle, quickening, and sparks spat off it
            if (s.end < 0 && now >= s.nextCrackle) {
                s.nextCrackle = now + 260 - 170 * q;
                level.playLocalSound(c.x, c.y, c.z, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.PLAYERS, (float) (0.4 + 0.5 * q),
                        (float) (0.9 + 0.5 * q), false);
            }
            if (s.end < 0 && now >= s.nextSpark) {
                s.nextSpark = now + 150 - 110 * q;
                int[] p = s.px.get((int) (rnd() * s.px.size()));
                Vec3 at = c.add(new Vec3(right.x, right.y, right.z).scale(p[0] * SP)).add(new Vec3(up.x, up.y, up.z).scale(p[1] * SP));
                MOTES.add(new Mote(at, new Vec3((rnd() - 0.5) * 2.4, 1 + rnd() * 2, (rnd() - 0.5) * 2.4), now, 220 + rnd() * 200, 12,
                        PX * 0.9f, SPARK));
                if (q < 0.6 && rnd() < 0.5) MOTES.add(new Mote(at, new Vec3((rnd() - 0.5) * 0.3, 0.6 + rnd() * 0.4, (rnd() - 0.5) * 0.3), now,
                        500 + rnd() * 300, -0.4, PX * 1.2f, SMOKE));
            }
            for (int i = 0; i < s.px.size(); i++) {
                float o = s.order.get(i);
                // Grows out from the middle as it heats; the hottest stays at the middle
                if (o > 0.35 + 0.8 * q) continue;
                if (gone > 0 && h32(i, 3, s.salt) < gone) continue;
                int[] p = s.px.get(i);
                double hv = q * 1.05 - o * 0.35 + 0.08 * Math.sin(now / 45 + i * 1.7);
                int col = gone > 0 ? WHITE : glowCol(hv);
                Vector3f v = new Vector3f(cc).add(new Vector3f(right).mul(p[0] * SP)).add(new Vector3f(up).mul(p[1] * SP));
                pixels.add(() -> PixelCanvas.square(buffers, m0, v, right, up, SP, col));
                // A dark lip under the hot line once it is past red
                if (q > 0.3 && o < 0.6) {
                    Vector3f lip = new Vector3f(v).sub(new Vector3f(up).mul(SP));
                    int lc = q > 0.7 ? RED : DARK;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, lip, right, up, SP, lc));
                }
            }
            float ga = (float) ((0.1 + 0.38 * q) * (1 - gone)) * nm, gr = (float) (0.35 + 0.45 * q);
            glow.add(() -> SoftFx.billboard(out[0], m0, cc, right, up, gr, 0, LIGHT, ga));
        }

        // ------------------------------------------------ steam round a blast
        for (Iterator<double[]> it = STEAMS.iterator(); it.hasNext();) {
            double[] st = it.next();
            double t = now - st[3];
            if (t > 1300) {
                it.remove();
                continue;
            }
            int n = 10;
            for (int i = 0; i < n; i++) {
                double tt = t - 40 * h32(i, (int) st[3], 5);
                if (tt < 0) continue;
                double f = clamp(tt / 1200), a = Math.PI * 2 * (i + 0.4 * h32(i, 1, (int) st[3])) / n;
                double rr = 0.25 + 0.5 * (1 - Math.pow(1 - f, 2)), yy = -0.2 + 2.0 * f + 0.3 * h32(i, 2, 9);
                Vec3 pc = new Vec3(st[0] + Math.cos(a) * rr, st[1] + yy, st[2] + Math.sin(a) * rr);
                Vector3f v = rel(pc, cam);
                float nm = (float) clamp((v.length() - 1.0) / 1.2);
                if (nm <= 0) continue;
                int rad = (int) (1 + f * 2.2);
                int col = f < 0.3 ? STEAM : f < 0.65 ? STEAM2 : STEAM3;
                for (int dy = -rad; dy <= rad; dy++) {
                    for (int dx = -rad; dx <= rad; dx++) {
                        if (dx * dx + dy * dy * 1.3 > rad * rad + 0.5) continue;
                        if (f > 0.5 && h32(dx + 11 * i, dy, (int) (f * 7)) < (f - 0.5) * 1.6) continue;
                        int cc = dx * dx + dy * dy * 1.3 > (rad - 1) * (rad - 1) + 0.5 && col != STEAM3 ? (col == STEAM ? STEAM2 : STEAM3) : col;
                        Vector3f p = new Vector3f(v).add(new Vector3f(right).mul(dx * PX * 0.8f)).add(new Vector3f(up).mul(dy * PX * 0.8f));
                        float sz = PX * 0.8f;
                        pixels.add(() -> PixelCanvas.square(buffers, m0, p, right, up, sz, cc));
                    }
                }
            }
        }

        // ------------------------------------------------ billets in flight
        for (Iterator<Billet> it = BILLETS.values().iterator(); it.hasNext();) {
            Billet b = it.next();
            Entity e = level.getEntity(b.id);
            if (e == null || e.isRemoved() || now - b.seen > 150) {
                // Gone out: a scatter of sparks where it was
                if (b.last != null) {
                    for (int i = 0; i < 8; i++) {
                        MOTES.add(new Mote(b.last, new Vec3((rnd() - 0.5) * 3, 1 + rnd() * 2.5, (rnd() - 0.5) * 3), now, 260 + rnd() * 240, 12,
                                PX, SPARK));
                    }
                }
                it.remove();
                continue;
            }
            Vec3 p = e.getPosition(partial);
            if (b.last != null && p.distanceToSqr(b.last) > 1e-4) b.dir = p.subtract(b.last).normalize();
            if (b.last == null || p.distanceToSqr(b.last) > 0.0025) {
                b.trail.add(p);
                while (b.trail.size() > 14) com.stardew.craft.port.PortJava.removeFirst(b.trail);
            }
            b.last = p;
            Vector3f c = rel(p, cam);
            float nm = near(c);
            // The bar along its flight, rolling slowly
            Vector3f u = new Vector3f((float) b.dir.x, (float) b.dir.y, (float) b.dir.z);
            Vector3f side = Math.abs(u.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(u).cross(worldUp).normalize();
            Vector3f f0 = new Vector3f(side).cross(u).normalize();
            double roll = (now - b.born) / 1000 * 4 + b.id;
            Vector3f r = new Vector3f(side).mul((float) Math.cos(roll)).add(new Vector3f(f0).mul((float) Math.sin(roll)));
            Vector3f f = new Vector3f(u).cross(r).normalize();
            Matrix4f frame = FxMesh.frame(c, r, u, f, 0.72f);
            double born = clamp((now - b.born) / 90);
            float sc = (float) (0.4 + 0.6 * born);
            meshes.add(() -> BILLET.part(out[0], m0, frame, "billet", null, null, sc, sc, sc, 0xFFFFFF));
            glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.34f, 0, LIGHT, 0.24f * nm));
            // The heat trail: a soft streak, and pixels cooling behind it
            if (b.trail.size() >= 2) {
                Vector3f tail = rel(com.stardew.craft.port.PortJava.getFirst(b.trail), cam);
                streak.add(() -> SoftFx.streak(out[0], m0, tail, c, view, 0.16f, ORANGE, 0.35f * nm));
                int n = b.trail.size();
                for (int i = 0; i < n - 1; i++) {
                    Vec3 a0 = b.trail.get(i), a1 = b.trail.get(i + 1);
                    double age = (n - 1 - i) / (double) (n - 1);
                    for (int j = 0; j < 3; j++) {
                        Vec3 pt = a0.lerp(a1, j / 3.0);
                        double jit = (h32(i * 3 + j, b.id, (int) (now / 60)) - 0.5) * PX * 2 * age;
                        Vector3f v = rel(pt, cam).add(new Vector3f(side).mul((float) jit));
                        float nv = (float) clamp((v.length() - 1.2) / 1.6);
                        if (nv <= 0) continue;
                        int col = age < 0.15 ? YELLOW : age < 0.4 ? ORANGE : age < 0.65 ? RED : age < 0.85 ? DARK : SCALE;
                        float sz = PX * (float) (1.2 - 0.6 * age) * nv;
                        pixels.add(() -> PixelCanvas.square(buffers, m0, v, right, up, sz, col));
                    }
                }
            }
            if (now >= b.nextEmber) {
                b.nextEmber = now + 45;
                MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 0.6, -0.2 + rnd() * 0.4, (rnd() - 0.5) * 0.6), now, 380 + rnd() * 260, 9,
                        PX * (float) (0.8 + rnd() * 0.4), EMBER));
                if (rnd() < 0.4) MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 0.2, 0.5 + rnd() * 0.3, (rnd() - 0.5) * 0.2), now,
                        500 + rnd() * 300, -0.3, PX * 1.2f, SMOKE));
            }
        }

        // ------------------------------------------------ fire rings
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
            Ring r = it.next();
            double t = now - r.start;
            double endAt = r.end >= 0 ? r.end : r.start + r.grow;
            double after = now - endAt;
            if (t > r.grow + 2600 || after > 2200) {
                it.remove();
                continue;
            }
            double q = clamp(t / r.grow);
            double ease = 1 - Math.pow(1 - q, 2);
            double slice = ease * RING_SLICES;
            int lo = Math.min(RING_SLICES - 1, (int) slice);
            double fr = slice - lo;
            // The scorch left behind: a dark ring band with embers, cooling
            double scorchA = 1 - clamp((after - 300) / 1800);
            for (int k = 1; k <= Math.min(RING_SLICES, (int) slice); k++) {
                for (int a = 0; a < RING_SEG; a++) {
                    Vec3 g = r.floor[k][a];
                    if (g == null) continue;
                    float hs = h32(a, k, (int) r.id);
                    if (hs > 0.42 + 0.5 * scorchA) continue;
                    boolean ember = hs < 0.08 && after < 900;
                    int col = ember ? (((int) (now / 120) + a) % 3 == 0 ? ORANGE : RED) : hs < 0.25 ? IRON : SCALE;
                    Vector3f v = rel(g.add(0, -0.01, 0), cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, v, flatR, flatU, PX * 2, col));
                }
            }
            // The flame front: tongues stood up on the ground along the running edge
            double die = clamp(after / 380);
            if (die < 1) {
                for (int a = 0; a < RING_SEG; a++) {
                    Vec3 g0 = r.floor[lo][a], g1 = r.floor[lo + 1][a];
                    if (g0 == null || g1 == null || Math.abs(g0.y - g1.y) > 0.3) continue;
                    Vec3 g = g0.lerp(g1, fr);
                    float hs = h32(a, 7, (int) r.id);
                    if (die > 0 && hs < die) continue;
                    double flick = 0.5 + 0.5 * Math.sin(now / 70 + a * 2.3 + hs * 6);
                    int h = (int) Math.round((2 + 3 * hs + 2 * flick) * (1 - 0.6 * die) * (0.5 + 0.5 * Math.min(1, q * 3)));
                    Vector3f base = rel(g, cam);
                    float nv = near(base);
                    if (nv <= 0) continue;
                    for (int j = 0; j < h; j++) {
                        double fh = j / (double) Math.max(1, h - 1);
                        int col = fh < 0.2 ? WHITE : fh < 0.45 ? YELLOW : fh < 0.75 ? ORANGE : DEEP;
                        if (j == h - 1 && h > 3) col = RED;
                        int cc = col;
                        float sway = (float) (Math.sin(now / 90 + a + j * 0.7) * PX * 0.6 * fh);
                        Vector3f v = new Vector3f(base).add(0, (j + 0.5f) * PX, 0).add(new Vector3f(right).mul(sway));
                        pixels.add(() -> PixelCanvas.square(buffers, m0, v, right, worldUp, PX, cc));
                    }
                    if (a % 4 == 0 && rnd() < 0.2 && die < 0.5) {
                        MOTES.add(new Mote(g.add(0, 0.1, 0), new Vec3((rnd() - 0.5) * 0.5, 0.8 + rnd() * 1.2, (rnd() - 0.5) * 0.5), now,
                                500 + rnd() * 400, -0.2, PX * 0.9f, EMBER));
                    }
                }
                float ga = (float) (0.28 * (1 - die)), rad = (float) Math.max(0.3, r.radius * ease);
                Vector3f gc = rel(r.c.add(0, 0.06, 0), cam);
                glow.add(() -> SoftFx.quad(out[0], m0, gc, new Vector3f(rad, 0, 0), new Vector3f(0, 0, rad), LIGHT, ga));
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
        while (MOTES.size() > 600) com.stardew.craft.port.PortJava.removeFirst(MOTES);

        if (!meshes.isEmpty()) {
            out[0] = BILLET.begin(buffers);
            meshes.forEach(Runnable::run);
            BILLET.end(buffers);
        }
        batch(buffers, SoftFx.Sprite.GLOW, glow, out);
        batch(buffers, SoftFx.Sprite.STREAK, streak, out);
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
    }

    @Nullable
    static LivingEntity living(ClientLevel level, int id) {
        return level.getEntity(id) instanceof LivingEntity l ? l : null;
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }
}
