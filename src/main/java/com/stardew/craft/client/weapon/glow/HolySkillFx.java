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
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The holy blade's two skills, drawn from the server's events only.
 *
 * <p><b>Smite.</b> A sword of dawn light ({@code holy_sword}) drops from the sky straight through the
 * target and plants itself in the ground, landing when the player's own blade comes down. Where it
 * lands a pixel seal draws itself on the ground (two rings and a cross), four thin rays rise from
 * it and gold sparks scatter; the planted sword glows for a moment, then sinks and leaves as rising
 * motes. A hit that heals shows the heal; the dodge it grants is a small halo over the caster.
 *
 * <p><b>Sanctuary.</b> Each pulse the server settles (one a second, centred on the caster) is a
 * square: four smaller light swords drop into its corners on the real ground, the border is drawn
 * along the ground's actual height (solid corner brackets, dashed sides), and a square of light
 * runs out from the centre to the border as the pulse lands. If the caster has moved, the swords
 * lift and drop into the new corners. Shafts of light stand up at the corners on each pulse, dust
 * of light rises inside, and the whole thing goes when the pulses stop.
 */
public final class HolySkillFx {
    private static final FxMesh SWORD = new FxMesh("holy_sword");
    private static final int WHITE = 0xFFFFFF, CREAM = 0xFFF6B8, LEMON = 0xFFF070, GOLD = 0xF2D044, AMBER = 0xE6AE2A,
            COPPER = 0xC8862A, LIGHT = 0xFFE9A0, WARM = 0xFFD070;
    private static final float SMITE_SIZE = 1.45f, CORNER_SIZE = 0.62f, PX = 1 / 16f;
    /** The sword's tip is this many model blocks from its origin (the guard's centre). */
    private static final float TIP = 1.5f;
    private static final double FALL_MS = 110, PLANT_MS = 210, PULSE_MS = 1000, DOMAIN_MS = 4000;

    private static final class Blade {
        final Vec3 tip;
        final Vector3f across;
        final float size;
        final double land, drop;
        final boolean smite;
        double fade = -1;
        boolean landed;

        Blade(Vec3 tip, Vector3f across, float size, double land, double drop, boolean smite) {
            this.tip = tip;
            this.across = across;
            this.size = size;
            this.land = land;
            this.drop = drop;
            this.smite = smite;
        }
    }

    /** A ring of ground pixels: its points and their heights, fixed when it was made. */
    private record Seal(double x, double z, double[] outer, double[] inner, double ground, double start, double across) {}

    private static final class Mote {
        Vec3 at, v;
        final double born, life;
        double last;
        final boolean big;

        Mote(Vec3 at, Vec3 v, double born, double life, boolean big) {
            this.at = at;
            this.v = v;
            this.born = born;
            this.life = life;
            this.big = big;
            this.last = born;
        }
    }

    private record Shaft(Vec3 foot, double height, float width, double start, double life) {}

    private record Flash(Vec3 at, double start, float size, boolean ground) {}

    private static final class Domain {
        final int caster;
        double cast, lastPulse = -1, land, fade = -1;
        @Nullable Vec3 centre;
        float radius;
        /** Ground height along the border, a value per pixel; the corners' height. */
        double[][] edges = new double[4][];
        double[] cornerY = new double[4];
        final Blade[] corners = new Blade[4];
        final List<Double> waves = new ArrayList<>();
        double nextDust;

        Domain(int caster, double cast) {
            this.caster = caster;
            this.cast = cast;
        }

        double end() {
            return Math.min(cast + DOMAIN_MS, lastPulse + PULSE_MS * 1.3);
        }
    }

    /** Watching for a heal; one that comes is shown no earlier than {@code after}. */
    private record Watch(float health, double until, double after) {}

    private record Heal(int entity, double start) {}

    private static final List<Blade> BLADES = new ArrayList<>();
    private static final List<Seal> SEALS = new ArrayList<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    private static final List<Shaft> SHAFTS = new ArrayList<>();
    private static final List<Flash> FLASHES = new ArrayList<>();
    private static final List<Heal> HEALS = new ArrayList<>();
    private static final Map<Integer, Domain> DOMAINS = new HashMap<>();
    private static final Map<Integer, Double> HALOS = new HashMap<>();
    private static final Map<Integer, Watch> WATCH = new HashMap<>();
    private static long seed = 1;

    private HolySkillFx() {}

    public static void clear() {
        BLADES.clear();
        SEALS.clear();
        MOTES.clear();
        SHAFTS.clear();
        FLASHES.clear();
        HEALS.clear();
        DOMAINS.clear();
        HALOS.clear();
        WATCH.clear();
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    /** The ground under {@code p} (looking a little above and below it), or {@code p}'s own height. */
    private static double ground(ClientLevel level, @Nullable Entity actor, double x, double y, double z) {
        BlockHitResult hit = WeaponGroundContact.find(level, actor, new Vec3(x, y, z));
        return hit == null ? y : hit.getLocation().y;
    }

    /** Watches {@code entity}'s health for a short while, to show a heal only if one comes. */
    private static void watch(ClientLevel level, int entity, double now, double after) {
        if (level.getEntity(entity) instanceof LivingEntity e) WATCH.put(entity, new Watch(e.getHealth(), Math.max(now, after) + 450, after));
    }

    // ---------------------------------------------------------------- smite

    /** The smite of {@code caster} hit {@code target}: the light sword lands on it at {@code land}. */
    public static void smite(ClientLevel level, int caster, @Nullable Entity target, Vec3 point, double land, double now) {
        Entity from = level.getEntity(caster);
        Vec3 at = target != null ? target.position() : point;
        Vec3 dir = from != null ? at.subtract(from.position()) : new Vec3(0, 0, 1);
        // Planted just before the target, on the caster's side, so the body does not hide it
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        double half = target != null ? target.getBbWidth() / 2 + 0.3 : 0.3;
        Vec3 feet = flat.lengthSqr() < 1.0E-6 ? at : at.subtract(flat.normalize().scale(half));
        double g = ground(level, target, feet.x, at.y + 0.2, feet.z);
        Vector3f across = new Vector3f((float) -dir.z, 0, (float) dir.x);
        if (across.lengthSquared() < 1.0E-6f) across.set(1, 0, 0);
        across.normalize();
        BLADES.add(new Blade(new Vec3(feet.x, g - 0.35, feet.z), across, SMITE_SIZE, land, 3.6, true));
        double[] outer = new double[96], inner = new double[56];
        for (int i = 0; i < outer.length; i++) {
            double a = Math.PI * 2 * i / outer.length;
            outer[i] = ground(level, target, feet.x + Math.cos(a) * 1.05, g + 0.3, feet.z + Math.sin(a) * 1.05);
        }
        for (int i = 0; i < inner.length; i++) {
            double a = Math.PI * 2 * i / inner.length;
            inner[i] = ground(level, target, feet.x + Math.cos(a) * 0.6, g + 0.3, feet.z + Math.sin(a) * 0.6);
        }
        SEALS.add(new Seal(feet.x, feet.z, outer, inner, g, land, Math.atan2(dir.z, dir.x)));
        HALOS.put(caster, land);
        watch(level, caster, now, land + 80);
        while (BLADES.size() > 24) com.stardew.craft.port.PortJava.removeFirst(BLADES);
        while (SEALS.size() > 8) com.stardew.craft.port.PortJava.removeFirst(SEALS);
    }

    private static void smiteLanded(ClientLevel level, Blade b, double now) {
        Vec3 foot = new Vec3(b.tip.x, b.tip.y + 0.35, b.tip.z);
        level.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.55f, 1.55f, false);
        level.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7f, 1.2f, false);
        level.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.18f, 1.9f, false);
        FLASHES.add(new Flash(foot.add(0, 0.05, 0), b.land, 1.6f, true));
        FLASHES.add(new Flash(foot.add(0, 1.2, 0), b.land, 0.9f, false));
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + Math.PI / 2 * i + (rnd() - 0.5) * 0.4;
            SHAFTS.add(new Shaft(foot.add(Math.cos(a) * 1.05, 0, Math.sin(a) * 1.05), 1.6 + rnd() * 0.8, 0.13f,
                    b.land + 30 * i + rnd() * 30, 520));
        }
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16 + rnd() * 0.3, sp = 2.2 + rnd() * 2.2;
            MOTES.add(new Mote(foot.add(0, 0.08, 0), new Vec3(Math.cos(a) * sp, 0.6 + rnd() * 1.6, Math.sin(a) * sp),
                    b.land, 600 + rnd() * 400, i % 4 == 0));
        }
    }

    // ---------------------------------------------------------------- sanctuary

    /** The sanctuary of {@code caster} began: the first pulse lands as the blade is planted. */
    public static void domainCast(int caster, double now) {
        Domain d = new Domain(caster, now);
        Domain old = DOMAINS.put(caster, d);
        if (old != null) retire(old, now);
    }

    /** A pulse the server settled, centred at {@code c}; returns when it lands. */
    public static double pulse(ClientLevel level, Vec3 c, float radius, double now) {
        Domain d = null;
        double best = 2.5 * 2.5;
        for (Domain o : DOMAINS.values()) {
            Entity e = level.getEntity(o.caster);
            if (e == null || o.fade >= 0) continue;
            double dd = e.position().distanceToSqr(c);
            if (dd < best) {
                best = dd;
                d = o;
            }
        }
        if (d == null) {
            Player p = level.getNearestPlayer(c.x, c.y, c.z, 2.5, false);
            int caster = p == null ? Integer.MIN_VALUE + (int) (now / 50) : p.getId();
            d = new Domain(caster, now);
            Domain old = DOMAINS.put(caster, d);
            if (old != null) retire(old, now);
        }
        Entity actor = level.getEntity(d.caster);
        double land = d.lastPulse < 0 ? Math.max(now, d.cast + PLANT_MS) : now;
        d.lastPulse = now;
        d.land = land;
        boolean moved = d.centre == null || d.centre.distanceToSqr(c) > 0.4 * 0.4 || Math.abs(d.radius - radius) > 0.01;
        if (moved) {
            for (int k = 0; k < 4; k++) {
                if (d.corners[k] != null && d.corners[k].fade < 0) d.corners[k].fade = now;
            }
            d.centre = c;
            d.radius = radius;
            int n = Math.round(radius * 2 * 16);
            for (int k = 0; k < 4; k++) {
                double[] h = new double[n + 1];
                for (int i = 0; i <= n; i++) {
                    Vec3 p = edgePoint(c, radius, k, i / (double) n);
                    h[i] = ground(level, actor, p.x, c.y + 0.4, p.z);
                }
                d.edges[k] = h;
                d.cornerY[k] = h[0];
            }
            for (int k = 0; k < 4; k++) {
                Vec3 p = edgePoint(c, radius, k, 0);
                // Each faces out along the diagonal
                Vector3f across = new Vector3f((float) (p.z - c.z), 0, (float) -(p.x - c.x)).normalize();
                Blade b = new Blade(new Vec3(p.x, d.cornerY[k] - 0.22, p.z), across, CORNER_SIZE, land + 28 * k, 2.4, false);
                d.corners[k] = b;
                BLADES.add(b);
            }
        }
        d.waves.add(land);
        for (int k = 0; k < 4; k++) {
            Vec3 p = edgePoint(c, radius, k, 0);
            SHAFTS.add(new Shaft(new Vec3(p.x, d.cornerY[k], p.z), 2.4, 0.2f, land + 60, 420));
        }
        level.playLocalSound(c.x, c.y, c.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.32f, 2.0f, false);
        level.playLocalSound(c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.4f, 1.5f, false);
        if (actor != null) watch(level, d.caster, now, land + 300);
        return land;
    }

    /** When the latest pulse near {@code entity} lands, for its hits to wait for. */
    public static double pulseLand(int caster, double now) {
        Domain d = DOMAINS.get(caster);
        return d != null && d.land > now ? d.land : now;
    }

    /** A pulse hit {@code target}: a thin shaft of light from the ground up through it. */
    public static void column(ClientLevel level, Entity target, double at) {
        Vec3 f = target.position();
        double g = ground(level, target, f.x, f.y + 0.2, f.z);
        SHAFTS.add(new Shaft(new Vec3(f.x, g, f.z), target.getBbHeight() + 0.6, 0.28f, at, 300));
    }

    /** Corner {@code k} of the square (going round), and {@code f} of the way to the next one. */
    private static Vec3 edgePoint(Vec3 c, float r, int k, double f) {
        double[][] cs = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        double[] a = cs[k], b = cs[(k + 1) % 4];
        return new Vec3(c.x + r * (a[0] + (b[0] - a[0]) * f), c.y, c.z + r * (a[1] + (b[1] - a[1]) * f));
    }

    private static void retire(Domain d, double now) {
        if (d.fade < 0) d.fade = now;
        for (Blade b : d.corners) if (b != null && b.fade < 0) b.fade = now;
    }

    // ---------------------------------------------------------------- drawing

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    /** Light and pixels give way right at the eye, so nothing passing the camera covers the view. */
    private static float near(Vector3f fromEye) {
        return (float) Math.max(0, Math.min(1, (fromEye.length() - 0.45) / 0.8));
    }

    private static int lerp(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * f);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * f);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * f);
        return r << 16 | g << 8 | bl;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(right).cross(up);
        Vector3f flatR = new Vector3f(1, 0, 0), flatU = new Vector3f(0, 0, 1);
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), streak = new ArrayList<>(), ring = new ArrayList<>();
        List<Runnable> pixels = new ArrayList<>();

        // Heals: only when the health really went up
        for (Iterator<Map.Entry<Integer, Watch>> it = WATCH.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            Entity en = level.getEntity(e.getKey());
            if (!(en instanceof LivingEntity le) || now > e.getValue().until) {
                it.remove();
                continue;
            }
            if (le.getHealth() > e.getValue().health + 0.01f) {
                HEALS.add(new Heal(e.getKey(), Math.max(now, e.getValue().after())));
                it.remove();
            }
        }

        // The domains: border, waves, dust, ending
        for (Iterator<Domain> it = DOMAINS.values().iterator(); it.hasNext();) {
            Domain d = it.next();
            if (d.fade < 0 && d.lastPulse >= 0 && now > d.end()) retire(d, now);
            if (d.fade < 0 && d.lastPulse < 0 && now > d.cast + 1500) retire(d, now);
            if (d.fade >= 0 && now - d.fade > 500) {
                it.remove();
                continue;
            }
            if (d.centre == null || now < d.land - 5) continue;
            Vec3 c = d.centre;
            float R = d.radius;
            double age = now - d.land, out01 = d.fade < 0 ? 0 : (now - d.fade) / 500;
            // The border along the ground, drawn out from the corners as the first pulse lands
            double drawn = Math.min(1, (now - com.stardew.craft.port.PortJava.getFirst(d.waves)) / 260);
            double lastWave = com.stardew.craft.port.PortJava.getLast(d.waves);
            double hit = now - lastWave - 300;
            boolean bright = hit >= 0 && hit < 160;
            for (int k = 0; k < 4; k++) {
                double[] h = d.edges[k];
                if (h == null) continue;
                int n = h.length - 1;
                for (int i = 0; i <= n; i++) {
                    int fromCorner = Math.min(i, n - i);
                    if (fromCorner > drawn * n / 2.0) continue;
                    boolean bracket = fromCorner < 16;
                    if (!bracket && (i % 8) >= 5) continue;
                    if (out01 > 0 && ((i * 7 + k * 3) % 10) < out01 * 10) continue;
                    Vec3 p = edgePoint(c, R, k, i / (double) n);
                    Vector3f at = rel(new Vec3(p.x, h[i] + 0.03, p.z), cam);
                    int col = bracket ? (bright ? WHITE : fromCorner < 3 ? CREAM : LEMON) : bright ? CREAM : GOLD;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
                }
                // A soft glow pooled at each corner
                Vector3f cg = rel(new Vec3(edgePoint(c, R, k, 0).x, d.cornerY[k] + 0.04, edgePoint(c, R, k, 0).z), cam);
                float ca = (float) ((0.22 + (bright ? 0.25 : 0)) * (1 - out01));
                glow.add(() -> SoftFx.quad(out[0], m0, cg, new Vector3f(0.7f, 0, 0), new Vector3f(0, 0, 0.7f), WARM, ca));
            }
            // A faint wash of light over the square, brighter as each pulse lands
            {
                double since = now - lastWave;
                float wa = (float) ((0.08 + (since >= 0 && since < 400 ? 0.16 * (1 - since / 400) : 0)) * (1 - out01) * Math.min(1, age / 200));
                Vector3f cc = rel(new Vec3(c.x, d.cornerY[0] * 0.25 + d.cornerY[1] * 0.25 + d.cornerY[2] * 0.25 + d.cornerY[3] * 0.25 + 0.05, c.z), cam);
                glow.add(() -> SoftFx.quad(out[0], m0, cc, new Vector3f(R * 1.15f, 0, 0), new Vector3f(0, 0, R * 1.15f), LIGHT, wa));
            }
            // The waves: a square of light running from the centre to the border
            for (Iterator<Double> w = d.waves.iterator(); w.hasNext();) {
                double t = now - w.next();
                if (t > 420) {
                    if (d.waves.size() > 1) w.remove();
                    continue;
                }
                if (t < 0) continue;
                double q = Math.min(1, t / 300), r = R * (1 - Math.pow(1 - q, 2.2));
                if (r < 0.1) continue;
                int n = (int) Math.round(r * 2 * 16);
                int col = t < 120 ? WHITE : t < 240 ? CREAM : t < 320 ? LEMON : GOLD;
                double thin = t < 300 ? 0 : (t - 300) / 120;
                for (int k = 0; k < 4; k++) {
                    for (int i = 0; i < n; i++) {
                        if (thin > 0 && ((i * 5 + k) % 7) < thin * 7) continue;
                        Vec3 p = edgePoint(c, (float) r, k, i / (double) n);
                        double gy = heightAt(d, p);
                        Vector3f at = rel(new Vec3(p.x, gy + 0.035, p.z), cam);
                        pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
                    }
                }
            }
            // Dust of light rising inside the square
            if (d.fade < 0 && now >= d.nextDust) {
                d.nextDust = now + 90 + rnd() * 70;
                double x = c.x + (rnd() * 2 - 1) * R, z = c.z + (rnd() * 2 - 1) * R;
                double gy = heightAt(d, new Vec3(x, c.y, z));
                MOTES.add(new Mote(new Vec3(x, gy + 0.05, z), new Vec3(0, 0.7 + rnd() * 0.5, 0), now, 900 + rnd() * 500, false));
            }
        }

        // The swords
        List<Runnable> meshes = new ArrayList<>();
        for (Iterator<Blade> it = BLADES.iterator(); it.hasNext();) {
            Blade b = it.next();
            double t = now - b.land;
            if (t < -FALL_MS) continue;
            if (!b.landed && t >= 0) {
                b.landed = true;
                if (b.smite) smiteLanded(level, b, now);
                else {
                    level.playLocalSound(b.tip.x, b.tip.y, b.tip.z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.4f, 1.4f, false);
                    FLASHES.add(new Flash(new Vec3(b.tip.x, b.tip.y + 0.25, b.tip.z), b.land, 0.7f, true));
                    for (int i = 0; i < 5; i++) {
                        double a = rnd() * Math.PI * 2, sp = 1 + rnd() * 1.2;
                        MOTES.add(new Mote(new Vec3(b.tip.x, b.tip.y + 0.26, b.tip.z), new Vec3(Math.cos(a) * sp, 0.8 + rnd(), Math.sin(a) * sp),
                                b.land, 450 + rnd() * 300, false));
                    }
                }
            }
            if (b.smite && b.fade < 0 && t > 760) b.fade = b.land + 760;
            double fq = b.fade < 0 ? 0 : (now - b.fade) / (b.smite ? 460 : 320);
            if (fq >= 1) {
                it.remove();
                continue;
            }
            double fall = t < 0 ? b.drop * (1 - Math.pow(1 + t / FALL_MS, 2)) : 0;
            // A planted sword gives way downward and narrows as it goes; a corner one lifts away instead
            double sink = fq <= 0 ? 0 : b.smite ? 0.5 * fq * fq : -1.2 * fq * fq;
            Vec3 tip = b.tip.add(0, fall - sink, 0);
            Vector3f u = new Vector3f(0, -1, 0), r = new Vector3f(b.across), f = new Vector3f(r).cross(u);
            Vector3f origin = rel(tip, cam).add(0, TIP * b.size, 0);
            Matrix4f frame = FxMesh.frame(origin, r, u, f, b.size);
            float sx = (float) (1 - fq * 0.85);
            int tint = fq <= 0 ? 0xFFFFFF : lerp(0xFFFFFF, 0xC88A50, (float) fq);
            meshes.add(() -> SWORD.part(out[0], m0, frame, "sword", null, null, sx, 1, 1, tint));
            // A sheath of light along the blade, and a warm light at the guard
            Vector3f guard = new Vector3f(origin), point = rel(tip, cam);
            float la = (float) ((1 - fq) * (t < 0 ? 0.7 : 0.35 + 0.25 * Math.exp(-Math.max(0, t) / 180)));
            float big = b.smite ? 1 : 0.6f;
            streak.add(() -> SoftFx.streak(out[0], m0, point, guard, view, 0.42f * b.size, LIGHT, la));
            glow.add(() -> SoftFx.billboard(out[0], m0, guard, right, up, 0.7f * big, 0, WARM, la * 0.8f));
            if (t < 80) {
                // The fall leaves a streak above the sword
                Vector3f top = rel(tip.add(0, TIP * b.size + Math.min(1.6, b.drop - fall + 0.6), 0), cam);
                float sa = (float) (t < 0 ? 0.6 : 0.6 * (1 - t / 80));
                streak.add(() -> SoftFx.streak(out[0], m0, guard, top, view, 0.3f * b.size, CREAM, sa));
            }
            // Motes leaving a sword that is going
            if (fq > 0 && rnd() < (b.smite ? 0.55 : 0.3)) {
                double y = b.tip.y - sink + rnd() * TIP * b.size;
                MOTES.add(new Mote(new Vec3(b.tip.x + (rnd() - 0.5) * 0.12, y, b.tip.z + (rnd() - 0.5) * 0.12),
                        new Vec3((rnd() - 0.5) * 0.4, 0.9 + rnd() * 0.6, (rnd() - 0.5) * 0.4), now, 500 + rnd() * 300, false));
            }
        }

        // The smite's seal on the ground
        for (Iterator<Seal> it = SEALS.iterator(); it.hasNext();) {
            Seal s = it.next();
            double t = now - s.start();
            if (t > 1000) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            double trace = Math.min(1, t / 130), gone = t < 620 ? 0 : (t - 620) / 380;
            int col = t < 160 ? WHITE : t < 360 ? CREAM : t < 560 ? LEMON : t < 800 ? GOLD : AMBER;
            ringPixels(pixels, buffers, m0, cam, flatR, flatU, s, s.outer(), 1.05, trace, gone, col, 0);
            if (t > 40) ringPixels(pixels, buffers, m0, cam, flatR, flatU, s, s.inner(), 0.6, Math.min(1, (t - 40) / 110), gone,
                    t < 200 ? CREAM : t < 520 ? LEMON : GOLD, 3);
            // The cross: four spokes between the rings, and short rays out past the outer one
            if (t > 70) {
                double reach = Math.min(1, (t - 70) / 90);
                for (int k = 0; k < 8; k++) {
                    double a = s.across() + Math.PI / 4 * k;
                    boolean spoke = k % 2 == 0;
                    double r0 = spoke ? 0.6 : 1.12, r1 = spoke ? 1.05 : 1.12 + 0.3 * reach;
                    if (spoke) r1 = r0 + (r1 - r0) * reach;
                    for (double rr = r0; rr <= r1; rr += PX) {
                        if (gone > 0 && ((int) (rr * 16) + k) % 4 < gone * 4) continue;
                        double x = s.x() + Math.cos(a) * rr, z = s.z() + Math.sin(a) * rr;
                        Vector3f at = rel(new Vec3(x, s.ground() + 0.03, z), cam);
                        int c2 = spoke ? col : lerp(col, AMBER, 0.4f);
                        pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, c2));
                    }
                }
            }
            float ga = (float) (0.35 * Math.exp(-t / 300) * (1 - gone));
            Vector3f cc = rel(new Vec3(s.x(), s.ground() + 0.05, s.z()), cam);
            glow.add(() -> SoftFx.quad(out[0], m0, cc, new Vector3f(1.3f, 0, 0), new Vector3f(0, 0, 1.3f), WARM, ga));
        }

        // Flashes
        for (Iterator<Flash> it = FLASHES.iterator(); it.hasNext();) {
            Flash fl = it.next();
            double t = now - fl.start();
            if (t > 360) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            Vector3f at = rel(fl.at(), cam);
            float nf = near(at);
            if (fl.ground()) {
                float q = (float) (t / 360);
                ring.add(() -> SoftFx.quad(out[0], m0, at, new Vector3f(fl.size() * (0.4f + q), 0, 0),
                        new Vector3f(0, 0, fl.size() * (0.4f + q)), CREAM, 0.6f * (1 - q) * nf));
                glow.add(() -> SoftFx.quad(out[0], m0, at, new Vector3f(fl.size(), 0, 0), new Vector3f(0, 0, fl.size()), WARM,
                        0.45f * (float) Math.exp(-t / 120) * nf));
            }
            if (t < 120) flash.add(() -> SoftFx.billboard(out[0], m0, at, right, up, fl.size() * 0.5f, 0, WHITE,
                    0.8f * (float) (1 - t / 120) * nf));
        }

        // Shafts of light
        for (Iterator<Shaft> it = SHAFTS.iterator(); it.hasNext();) {
            Shaft sh = it.next();
            double t = now - sh.start();
            if (t > sh.life()) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            double q = t / sh.life(), grow = Math.min(1, t / 90);
            Vector3f foot = rel(sh.foot(), cam), top = rel(sh.foot().add(0, sh.height() * grow, 0), cam);
            float a = (float) (0.55 * (1 - q) * near(foot));
            streak.add(() -> SoftFx.streak(out[0], m0, foot, top, view, sh.width() * (float) (1 - 0.5 * q), LIGHT, a));
            // A thin pixel line up the shaft's middle while it is young
            if (q < 0.5) {
                int n = (int) (sh.height() * grow * 16);
                for (int i = 0; i < n; i += 2) {
                    if (i > n * (1 - q * 1.6)) break;
                    Vector3f p = rel(sh.foot().add(0, i * PX, 0), cam);
                    int col = i > n * 0.7 ? CREAM : i > n * 0.35 ? LEMON : GOLD;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, p, right, up, PX * 0.8f, col));
                }
            }
        }

        // Halo over a caster the smite has blessed with a dodge (two seconds)
        for (Iterator<Map.Entry<Integer, Double>> it = HALOS.entrySet().iterator(); it.hasNext();) {
            var e = it.next();
            double t = now - e.getValue();
            if (t > 2000) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            Entity en = level.getEntity(e.getKey());
            if (en == null) continue;
            if (en == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            Vec3 c = en.getPosition(partial).add(0, en.getBbHeight() + 0.22, 0);
            double in = Math.min(1, t / 140), outq = t < 1600 ? 0 : (t - 1600) / 400;
            int n = 22;
            double spin = t / 900;
            for (int i = 0; i < n; i++) {
                if (i % 4 == 3) continue;
                if (outq > 0 && (i * 7) % n < outq * n) continue;
                double a = Math.PI * 2 * i / n + spin;
                double rr = 0.3 * in;
                Vector3f at = rel(c.add(Math.cos(a) * rr, 0, Math.sin(a) * rr), cam);
                int col = i % 4 == 0 ? CREAM : LEMON;
                pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
            }
            Vector3f hc = rel(c, cam);
            float ha = (float) (0.3 * in * (1 - outq));
            glow.add(() -> SoftFx.billboard(out[0], m0, hc, right, up, 0.5f, 0, WARM, ha));
        }

        // Heals: gold motes drawn in to the chest (below the view for your own first person), a warm flash and a cross rising
        for (Iterator<Heal> it = HEALS.iterator(); it.hasNext();) {
            Heal h = it.next();
            double t = now - h.start();
            Entity en = level.getEntity(h.entity());
            if (t > 900 || en == null) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            boolean own = en == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            Vec3 look = new Vec3(camera.getLookVector().x, 0, camera.getLookVector().z).normalize();
            Vec3 c = own ? cam.add(look.scale(1.7)).add(0, -0.8, 0) : en.getPosition(partial).add(0, en.getBbHeight() * 0.6, 0);
            for (int i = 0; i < 8; i++) {
                double q = (t - 25 * i) / 340;
                if (q < 0 || q > 1) continue;
                double a = Math.PI * 2 * i / 8 + 0.4, rr = (own ? 0.4 : 0.8) * (1 - q * q);
                Vec3 p = c.add(Math.cos(a) * rr, (1 - q) * 0.35 - 0.1, Math.sin(a) * rr);
                Vector3f at = rel(p, cam);
                int col = q < 0.5 ? GOLD : q < 0.8 ? LEMON : CREAM;
                float ps = own ? PX * 0.75f : PX * 1.2f;
                pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, ps, col));
            }
            Vector3f at = rel(c, cam);
            if (t > 300 && t < 600) {
                float q = (float) ((t - 300) / 300);
                glow.add(() -> SoftFx.billboard(out[0], m0, at, right, up, own ? 0.35f : 0.6f, 0, WARM, 0.5f * (1 - q)));
            }
            if (!own && t > 320) {
                double q = (t - 320) / 580;
                Vec3 cp = c.add(0, 0.5 + q * 0.6, 0);
                int col = q < 0.4 ? CREAM : q < 0.75 ? LEMON : GOLD;
                for (int s = -2; s <= 2; s++) {
                    if (q > 0.6 && Math.abs(s) == 2) continue;
                    Vector3f a1 = rel(cp, cam).add(new Vector3f(right).mul(s * PX)), a2 = rel(cp, cam).add(new Vector3f(up).mul(s * PX));
                    pixels.add(() -> PixelCanvas.square(buffers, m0, a1, right, up, PX, col));
                    if (s != 0) pixels.add(() -> PixelCanvas.square(buffers, m0, a2, right, up, PX, col));
                }
            }
        }

        // Motes
        for (Iterator<Mote> it = MOTES.iterator(); it.hasNext();) {
            Mote mo = it.next();
            double t = now - mo.born;
            if (t > mo.life) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            double dt = Math.max(0, Math.min(0.05, (now - mo.last) / 1000));
            mo.last = now;
            // Quick out, slowing, then drifting up as light does
            mo.v = mo.v.scale(Math.exp(-dt * 4.5)).add(0, 0.9 * dt, 0);
            mo.at = mo.at.add(mo.v.scale(dt));
            double q = t / mo.life;
            Vector3f at = rel(mo.at, cam);
            float nm = near(at);
            if (nm < 0.05f) continue;
            if ((int) (t / 60) % 5 == 4 && q > 0.5) continue;
            int col = q < 0.25 ? WHITE : q < 0.5 ? CREAM : q < 0.75 ? LEMON : GOLD;
            float size = (mo.big && q < 0.5 ? 2 : 1) * PX * nm;
            pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, size, col));
            if (q < 0.4) glow.add(() -> SoftFx.billboard(out[0], m0, at, right, up, 0.14f, 0, WARM, 0.35f * (float) (1 - q / 0.4) * nm));
        }
        while (MOTES.size() > 400) com.stardew.craft.port.PortJava.removeFirst(MOTES);

        if (!meshes.isEmpty()) {
            out[0] = SWORD.begin(buffers);
            meshes.forEach(Runnable::run);
            SWORD.end(buffers);
        }
        batch(buffers, SoftFx.Sprite.GLOW, glow, out);
        batch(buffers, SoftFx.Sprite.RING, ring, out);
        batch(buffers, SoftFx.Sprite.STREAK, streak, out);
        batch(buffers, SoftFx.Sprite.FLASH, flash, out);
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
    }

    /** The ground's height inside a domain's square, from its border's heights (good enough for a moving line). */
    private static double heightAt(Domain d, Vec3 p) {
        Vec3 c = d.centre;
        float R = d.radius;
        double fx = (p.x - c.x) / R, fz = (p.z - c.z) / R;
        // Blend the four corners' heights by where p sits
        double u = (fx + 1) / 2, v = (fz + 1) / 2;
        double y0 = d.cornerY[0] * (1 - u) + d.cornerY[1] * u, y1 = d.cornerY[3] * (1 - u) + d.cornerY[2] * u;
        return y0 * (1 - v) + y1 * v;
    }

    private static void ringPixels(List<Runnable> pixels, MultiBufferSource buffers, Matrix4f m0, Vec3 cam, Vector3f flatR,
            Vector3f flatU, Seal s, double[] heights, double radius, double trace, double gone, int col, int salt) {
        int n = heights.length;
        int start = (int) Math.round((s.across() + Math.PI / 2) / (Math.PI * 2) * n);
        for (int j = 0; j < n; j++) {
            int i = Math.floorMod(start + j, n);
            int fromStart = Math.min(j, n - j);
            if (fromStart > trace * n / 2.0) continue;
            if (gone > 0 && ((i + salt) * 7) % 10 < gone * 10) continue;
            double a = Math.PI * 2 * i / n;
            Vector3f at = rel(new Vec3(s.x() + Math.cos(a) * radius, heights[i] + 0.03, s.z() + Math.sin(a) * radius), cam);
            pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
        }
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }
}
