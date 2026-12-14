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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The templar's blade's two skills, drawn from the server's events only.
 *
 * <p><b>Vow.</b> A knight's kite shield ({@code templar_shield}: steel rim, sapphire field, raised gold
 * cross) stands in front of the caster for as long as the vow holds, with a thin sapphire ward
 * traced around it, a bright bead running along the ward, and the cross's gem glinting. On the
 * ground an oath lozenge draws itself (gold outer, sapphire inner) and steel motes rise from it.
 * In the vow's last half second the ward pulls in to the shield. The counter (or the vow running
 * out) shatters the shield forward into steel, sapphire and gold chips while the blade cuts its twin
 * arc; ending the vow lowers the shield away. In the caster's own first person the shield is small
 * and off to the lower left, face turned to them, so it never covers the view.
 *
 * <p><b>Judgement.</b> The blade is raised (a column of gold light) and every marked target gets a
 * verdict sword ({@code templar_sword}) hanging point-down over its head, turning slowly and coming
 * lower as the five seconds pass. Gold corner brackets close in around the target, five sapphire
 * pips under it count the seconds down, and a dashed sapphire circle turns on the ground beneath.
 * Damage the caster shares out runs to each target as a sapphire line; its sword jolts lower and
 * its brackets flash. The verdict drops the sword through the target into the ground and scores
 * two parallel lines, gold and sapphire, in the ground where it stood; the sword then breaks up.
 */
public final class TemplarSkillFx {
    private static final FxMesh SHIELD = new FxMesh("templar_shield");
    private static final FxMesh SWORD = new FxMesh("templar_sword");
    private static final int WHITE = 0xF4F8FF, STEEL_L = 0xC9D3E3, STEEL = 0x9AA8BE, SLATE = 0x707C93, DSLATE = 0x4C566B,
            ICE = 0x9CC4FF, SAPH = 0x5A8CF0, DSAPH = 0x3054B8, NAVY = 0x1E2C6E, PGOLD = 0xFFE7A0, GOLD = 0xE8B84A,
            DGOLD = 0xA87428, BLUE_LIGHT = 0x7FA8FF, GOLD_LIGHT = 0xFFD880, WHITE_LIGHT = 0xE4ECFF;
    private static final float PX = 1 / 16f;
    /** One model block is this many world blocks: the shield (third person / own view) and the verdict sword. */
    private static final float SHIELD_S = 0.76f, OWN_SHIELD_S = 0.4f, SWORD_S = 0.5f;
    /** The shield's centre and the sword's tip, in model units from their origins. */
    private static final float SHIELD_MID = 6, SWORD_TIP = 28;
    private static final double VOW_MS = 2000, SETTLE_FALL_MS = 90, SETTLE_HOLD_MS = 420;
    /** The ward around the shield (model units, y up): top edge, sides, then straight in to the point. */
    private static final double[][] WARD = {{-6.5, 16.5}, {6.5, 16.5}, {6.5, 8}, {0, -5.5}, {-6.5, 8}, {-6.5, 16.5}};

    private record Place(Vec3 centre, Vector3f r, Vector3f u, Vector3f f, float s) {
        /** A point on the shield, in model units about its centre. */
        Vec3 at(double x, double y, double z) {
            float k = s / 16;
            return centre.add(r.x * x * k + u.x * y * k + f.x * z * k, r.y * x * k + u.y * y * k + f.y * z * k,
                    r.z * x * k + u.z * y * k + f.z * z * k);
        }
    }

    private static final class Vow {
        final int caster;
        final double start;
        double strike = -1, end = -1, nextMote;
        boolean shattered;
        float yaw;

        Vow(int caster, double start) {
            this.caster = caster;
            this.start = start;
            this.nextMote = start + 120;
        }
    }

    private static final class Mark {
        final int caster, target;
        final double appear, until, spin;
        double settle = -1, gone = -1, groundY = Double.NaN, scarX, scarZ;
        final List<Double> shares = new ArrayList<>();
        boolean rang, landed, shattered;
        @Nullable Vec3 lastTip;

        Mark(int caster, int target, double appear, double until, double spin) {
            this.caster = caster;
            this.target = target;
            this.appear = appear;
            this.until = until;
            this.spin = spin;
        }
    }

    /** A pixel flying under gravity (negative gravity rises); colours run light to dark over its life. */
    private record Bit(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    private record Flash(Vec3 at, double start, float size, int rgb) {}

    private record Ring(Vec3 at, Vector3f r, Vector3f u, double start, float size) {}

    private record Beam(int caster, int target, double start) {}

    private static final class Cast {
        final int caster;
        final double start;
        boolean sparked;

        Cast(int caster, double start) {
            this.caster = caster;
            this.start = start;
        }
    }

    private record Scar(Vec3 c, double dx, double dz, double start) {}

    private static final Map<Integer, Vow> VOWS = new HashMap<>();
    private static final Map<Integer, Mark> MARKS = new HashMap<>();
    private static final List<Bit> BITS = new ArrayList<>();
    private static final List<Flash> FLASHES = new ArrayList<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Beam> BEAMS = new ArrayList<>();
    private static final List<Cast> CASTS = new ArrayList<>();
    private static final List<Scar> SCARS = new ArrayList<>();
    private static final int[] STEEL_RAMP = {WHITE, STEEL_L, STEEL, SLATE, DSLATE}, SAPH_RAMP = {ICE, SAPH, DSAPH, NAVY},
            GOLD_RAMP = {PGOLD, GOLD, DGOLD}, MOTE_RAMP = {STEEL_L, ICE, SAPH, DSAPH};
    private static long seed = 7;

    private TemplarSkillFx() {}

    public static void clear() {
        VOWS.clear();
        MARKS.clear();
        BITS.clear();
        FLASHES.clear();
        RINGS.clear();
        BEAMS.clear();
        CASTS.clear();
        SCARS.clear();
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

    public static void vow(int caster, double now) {
        VOWS.put(caster, new Vow(caster, now));
    }

    /** The counter, or the vow running out: the shield breaks forward as the blade cuts. */
    public static void strike(int caster, double now) {
        Vow v = VOWS.get(caster);
        if (v != null && v.strike < 0 && v.end < 0) v.strike = now;
    }

    public static void end(int caster, double now) {
        Vow v = VOWS.get(caster);
        if (v != null && v.strike < 0 && v.end < 0) v.end = now;
    }

    public static void judgementCast(int caster, double now) {
        CASTS.add(new Cast(caster, now));
    }

    /** A mark the server sent: {@code durationTicks} 0 takes it away. The sword comes once the blade points. */
    public static void mark(int caster, int target, int durationTicks, double now) {
        Mark m = MARKS.get(target);
        if (durationTicks <= 0) {
            if (m != null && m.settle < 0 && m.gone < 0) m.gone = now + 150;
            return;
        }
        if (m != null && m.caster == caster && m.settle < 0 && m.gone < 0) return;
        MARKS.put(target, new Mark(caster, target, now + 330, now + 330 + durationTicks * 50.0 - 330, rnd() * Math.PI * 2));
    }

    /** Damage the caster took was shared to {@code target}. */
    public static void share(int target, double now) {
        Mark m = MARKS.get(target);
        if (m == null || m.settle >= 0) return;
        m.shares.add(now);
        BEAMS.add(new Beam(m.caster, target, now));
    }

    /** The verdict landed on {@code target}. */
    public static void settle(ClientLevel level, int target, double now) {
        Mark m = MARKS.get(target);
        if (m == null) {
            Entity e = level.getEntity(target);
            if (e == null) return;
            m = new Mark(-1, target, now - 400, now, rnd() * Math.PI * 2);
            MARKS.put(target, m);
        }
        if (m.settle >= 0) return;
        m.settle = now;
        m.gone = -1;
    }

    // ---------------------------------------------------------------- drawing helpers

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

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static Place shieldPlace(Entity e, float partial, Camera camera, boolean own) {
        if (own) {
            Vector3f look = new Vector3f(camera.getLookVector()), up = new Vector3f(camera.getUpVector());
            Vector3f right = new Vector3f(camera.getLeftVector()).negate();
            Vec3 c = camera.getPosition().add(look.x * 1.5 - right.x * 0.56 - up.x * 0.4, look.y * 1.5 - right.y * 0.56 - up.y * 0.4,
                    look.z * 1.5 - right.z * 0.56 - up.z * 0.4);
            Vector3f f = new Vector3f(look).negate();
            return new Place(c, new Vector3f(up).cross(f).normalize(), up, f, OWN_SHIELD_S);
        }
        Vec3 fw = Vec3.directionFromRotation(0, e.getViewYRot(partial));
        Vec3 c = e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0).add(fw.scale(0.8));
        Vector3f f = new Vector3f((float) fw.x, 0, (float) fw.z).normalize(), u = new Vector3f(0, 1, 0);
        return new Place(c, new Vector3f(u).cross(f).normalize(), u, f, SHIELD_S);
    }

    /** Is {@code (x, y)} (model units) on the shield's face? */
    private static boolean onShield(double x, double y) {
        double hw = y >= 8 ? 6 : y >= 5 ? 5 : y >= 2 ? 4 : y >= 0 ? 3 : y >= -2 ? 2 : y >= -4 ? 1 : -1;
        return y <= 16 && Math.abs(x) <= hw;
    }

    private static void shatter(Vow v, Place p, double now) {
        for (int i = 0; i < 34; i++) {
            double x, y;
            do {
                x = (rnd() - 0.5) * 12;
                y = -4 + rnd() * 20;
            } while (!onShield(x, y));
            boolean cross = Math.abs(x) < 1 && y > -2 && y < 14 || y > 9 && y < 11 && Math.abs(x) < 5;
            double hw = y >= 8 ? 6 : y >= 5 ? 5 : y >= 2 ? 4 : 3;
            int[] ramp = cross ? GOLD_RAMP : Math.abs(x) > hw - 1.3 || y > 15 ? STEEL_RAMP : SAPH_RAMP;
            Vec3 at = p.at(x, y - SHIELD_MID, 0.5);
            double out = 1.2 + rnd() * 1.8, push = 2.4 + rnd() * 2.2;
            double len = Math.max(0.5, Math.hypot(x, y - SHIELD_MID));
            Vec3 vel = new Vec3(p.r().x * x / len * out + p.u().x * (y - SHIELD_MID) / len * out + p.f().x * push,
                    p.r().y * x / len * out + p.u().y * (y - SHIELD_MID) / len * out + p.f().y * push + 1.2,
                    p.r().z * x / len * out + p.u().z * (y - SHIELD_MID) / len * out + p.f().z * push);
            float size = PX * (float) (1 + rnd() * 0.7) * p.s() / SHIELD_S;
            BITS.add(new Bit(at, vel, now, 450 + rnd() * 350, 9, size, ramp));
        }
        Vec3 c = p.centre();
        FLASHES.add(new Flash(c, now, 0.85f * p.s() / SHIELD_S, WHITE_LIGHT));
        RINGS.add(new Ring(c, p.r(), p.u(), now, 0.9f * p.s() / SHIELD_S));
    }

    // ---------------------------------------------------------------- render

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
        List<Runnable> pixels = new ArrayList<>(), shields = new ArrayList<>(), swords = new ArrayList<>();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        // ------------------------------------------------ vows
        for (Iterator<Vow> it = VOWS.values().iterator(); it.hasNext();) {
            Vow v = it.next();
            Entity e = level.getEntity(v.caster);
            double age = now - v.start;
            if (v.strike < 0 && v.end < 0 && age > VOW_MS + 600) v.end = now;
            if (e == null || v.strike >= 0 && now > v.strike + 200 || v.end >= 0 && now > v.end + 320) {
                it.remove();
                continue;
            }
            boolean own = firstPerson && mc.player != null && v.caster == mc.player.getId();
            Place p = shieldPlace(e, partial, camera, own);
            double q = clamp(age / 170);
            double grow = 0.55 + 0.45 * q + 0.12 * Math.sin(q * Math.PI);
            double endQ = v.end < 0 ? 0 : clamp((now - v.end) / 300);
            double st = v.strike < 0 ? -1 : now - v.strike;
            if (st >= 40 && !v.shattered) {
                v.shattered = true;
                shatter(v, p, now);
            }
            float fade = (float) ((1 - endQ) * (v.shattered ? 0 : 1));
            // The shield
            if (!v.shattered) {
                Vec3 centre = p.centre().add(0, 0.025 * Math.sin(age / 320) - 0.35 * endQ * endQ, 0);
                Place pl = new Place(centre, p.r(), p.u(), p.f(), p.s());
                Vector3f origin = rel(centre, cam).sub(new Vector3f(p.u()).mul(SHIELD_MID / 16 * p.s()));
                Matrix4f frame = FxMesh.frame(origin, p.r(), p.u(), p.f(), p.s());
                float sc = (float) (grow * (st >= 0 ? 1.08 : 1) * (1 - 0.3 * endQ));
                int tint = age < 90 ? lerp(0xFFFFFF, 0xDCE6FF, (float) (age / 90)) : st >= 0 ? 0xFFFFFF : endQ > 0
                        ? lerp(0xFFFFFF, 0x8090B0, (float) endQ) : 0xFFFFFF;
                shields.add(() -> SHIELD.part(out[0], m0, frame, "shield", null, null, sc, sc, sc, tint));
                Vector3f c = rel(centre, cam);
                float nm = near(c);
                // Sapphire light behind the shield, a glint on the cross's gem
                float ga = (float) ((0.26 + 0.07 * Math.sin(age / 260)) * fade * q) * nm;
                Vector3f behind = new Vector3f(c).sub(new Vector3f(p.f()).mul(0.06f));
                glow.add(() -> SoftFx.billboard(out[0], m0, behind, right, up, 0.95f * p.s(), 0, SAPH, ga));
                double ph = ((age + 300) % 800) / 800;
                if (ph < 0.16 && fade > 0) {
                    Vector3f gem = rel(pl.at(0, 10 - SHIELD_MID, 1.6 * sc), cam);
                    float a = (float) (Math.sin(ph / 0.16 * Math.PI) * 0.6) * fade * nm;
                    flash.add(() -> SoftFx.billboard(out[0], m0, gem, right, up, 0.22f * p.s(), 0, WHITE_LIGHT, a));
                }
                if (st >= 0 && st < 60) {
                    float a = (float) (0.7 * (1 - st / 60)) * nm;
                    flash.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.9f * p.s(), 0, WHITE_LIGHT, a));
                }
                // The ward: dashed sapphire, a bright bead running round it, gold ticks at the top corners
                double k = 1.3 - (v.strike < 0 && v.end < 0 ? 0.2 * clamp((age - (VOW_MS - 500)) / 400) : 0);
                if (st >= 0) k += 0.6 * clamp(st / 120);
                double wardIn = clamp((age - 60) / 220);
                float wa = fade * (float) (st >= 0 ? 1 - clamp(st / 120) : 1);
                if (wa > 0.05f) {
                    double total = 0;
                    for (int i = 0; i < WARD.length - 1; i++)
                        total += Math.hypot(WARD[i + 1][0] - WARD[i][0], WARD[i + 1][1] - WARD[i][1]);
                    double bead = (age * 0.028) % total, s0 = 0;
                    boolean tight = k < 1.25;
                    float ps = p.s() / 16 * 0.9f * (0.3f + 0.7f * nm);
                    for (int i = 0; i < WARD.length - 1; i++) {
                        double[] a = WARD[i], b = WARD[i + 1];
                        double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
                        for (double s = 0; s < len; s += 0.9) {
                            double along = s0 + s;
                            if (along > total * wardIn) continue;
                            double fx = a[0] + (b[0] - a[0]) * s / len, fy = a[1] + (b[1] - a[1]) * s / len;
                            double dBead = Math.abs(along - bead);
                            dBead = Math.min(dBead, total - dBead);
                            boolean dash = ((int) (along / 0.9)) % 4 != 3;
                            if (!dash && dBead > 2) continue;
                            int col = dBead < 1 ? WHITE : dBead < 3 ? ICE : tight ? SAPH : (((int) (along / 0.9)) % 4 == 0 ? SAPH : DSAPH);
                            if (st >= 0) col = lerp(WHITE, ICE, (float) clamp(st / 120));
                            Vector3f at = rel(pl.at(fx * k, (fy - SHIELD_MID) * k + 0 * SHIELD_MID, -0.3), cam);
                            int cc = col;
                            pixels.add(() -> PixelCanvas.square(buffers, m0, at, p.r(), p.u(), ps, cc));
                        }
                        s0 += len;
                    }
                    // Gold ticks at the ward's top corners
                    for (int side = -1; side <= 1; side += 2) {
                        for (int j = 0; j < 3; j++) {
                            double[][] pts = {{6.5 * side * k, (16.5 - SHIELD_MID) * k}, {(6.5 - 0.9 * (j + 1)) * side * k,
                                    (16.5 - SHIELD_MID) * k}, {6.5 * side * k, (16.5 - SHIELD_MID - 0.9 * (j + 1)) * k}};
                            for (double[] pt : j == 0 ? pts : new double[][] {pts[1], pts[2]}) {
                                if (wardIn < 1) continue;
                                Vector3f at = rel(pl.at(pt[0], pt[1], -0.3), cam);
                                int cc = j == 0 ? PGOLD : j == 1 ? GOLD : DGOLD;
                                pixels.add(() -> PixelCanvas.square(buffers, m0, at, p.r(), p.u(), ps, cc));
                            }
                        }
                    }
                }
            }
            // The oath lozenge on the ground under the caster
            Vec3 feet = e.getPosition(partial);
            double gy = ground(level, e, feet.x, feet.y + 0.3, feet.z) + 0.03;
            Vec3 fw = Vec3.directionFromRotation(0, e.getViewYRot(partial));
            double fx = fw.x, fz = fw.z, sx = -fz, sz = fx;
            double drawn = clamp((age - 40) / 240);
            float la = (float) ((1 - endQ) * (v.strike < 0 ? 1 : 1 - clamp((now - v.strike) / 200)));
            if (la > 0.05f) {
                for (int lane = 0; lane < 2; lane++) {
                    double R = lane == 0 ? 0.78 : 0.42;
                    int edgeCount = (int) Math.round(R * Math.sqrt(2) / PX);
                    for (int edge = 0; edge < 4; edge++) {
                        // Corners at front, right, back, left; each edge drawn in from the front corner
                        double[] a = corner(edge, R, fx, fz, sx, sz), b = corner(edge + 1, R, fx, fz, sx, sz);
                        for (int j = 0; j <= edgeCount; j++) {
                            double f = j / (double) edgeCount;
                            double fromFront = edge < 2 ? (edge + f) / 2 : (4 - edge - f) / 2;
                            if (fromFront > drawn) continue;
                            if (lane == 1 && j % 3 == 2) continue;
                            int col = lane == 0 ? (j % 5 == 0 ? PGOLD : j % 2 == 0 ? GOLD : DGOLD) : (j % 3 == 0 ? ICE : SAPH);
                            if (la < 0.5f && (j + edge) % 2 == 0) continue;
                            Vector3f at = rel(new Vec3(feet.x + a[0] + (b[0] - a[0]) * f, gy, feet.z + a[1] + (b[1] - a[1]) * f), cam);
                            pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
                        }
                    }
                }
                Vector3f gc = rel(new Vec3(feet.x, gy + 0.01, feet.z), cam);
                float ga = 0.16f * la * (float) drawn;
                glow.add(() -> SoftFx.quad(out[0], m0, gc, new Vector3f(0.9f, 0, 0), new Vector3f(0, 0, 0.9f), BLUE_LIGHT, ga));
                // Steel motes rising off the lozenge
                if (v.strike < 0 && v.end < 0 && now >= v.nextMote) {
                    v.nextMote = now + 70;
                    int edge = (int) (rnd() * 4);
                    double f = rnd();
                    double[] a = corner(edge, 0.78, fx, fz, sx, sz), b = corner(edge + 1, 0.78, fx, fz, sx, sz);
                    BITS.add(new Bit(new Vec3(feet.x + a[0] + (b[0] - a[0]) * f, gy + 0.05, feet.z + a[1] + (b[1] - a[1]) * f),
                            new Vec3(0, 0.55 + rnd() * 0.4, 0), now, 600 + rnd() * 350, -0.4, PX * 0.9f, MOTE_RAMP));
                }
            }
        }
        // Expanding rings in the shield's plane where it broke
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext();) {
            Ring rg = it.next();
            double t = now - rg.start();
            if (t > 260) {
                it.remove();
                continue;
            }
            Vector3f c = rel(rg.at(), cam);
            float rad = rg.size() * (float) (0.4 + 1.2 * t / 260), a = (float) (0.55 * (1 - t / 260)) * near(c);
            Vector3f rr = new Vector3f(rg.r()).mul(rad), uu = new Vector3f(rg.u()).mul(rad);
            ring.add(() -> SoftFx.quad(out[0], m0, c, rr, uu, BLUE_LIGHT, a));
        }

        // ------------------------------------------------ judgement: the raised blade
        for (Iterator<Cast> it = CASTS.iterator(); it.hasNext();) {
            Cast c = it.next();
            double t = now - c.start;
            Entity e = level.getEntity(c.caster);
            if (t > 520 || e == null) {
                it.remove();
                continue;
            }
            if (t < 120) continue;
            Vec3 base = e.getPosition(partial).add(0, e.getBbHeight() * 0.85, 0);
            Vec3 top = base.add(0, 2.4 * clamp((t - 120) / 70), 0);
            Vector3f b = rel(base, cam), tp = rel(top, cam);
            float a = (float) (Math.sin(clamp((t - 120) / 400) * Math.PI) * 0.6) * near(b);
            streak.add(() -> SoftFx.streak(out[0], m0, b, tp, view, 0.16f, GOLD_LIGHT, a));
            streak.add(() -> SoftFx.streak(out[0], m0, b, tp, view, 0.05f, WHITE_LIGHT, a));
            if (t > 180 && t < 340) {
                float fa = (float) (Math.sin((t - 180) / 160 * Math.PI) * 0.55) * near(tp);
                flash.add(() -> SoftFx.billboard(out[0], m0, tp, right, up, 0.45f, 0, WHITE_LIGHT, fa));
                glow.add(() -> SoftFx.billboard(out[0], m0, tp, right, up, 0.9f, 0, GOLD_LIGHT, fa * 0.6f));
            }
            if (t >= 200 && !c.sparked) {
                c.sparked = true;
                for (int i = 0; i < 4; i++) {
                    double ang = rnd() * Math.PI * 2;
                    BITS.add(new Bit(top, new Vec3(Math.cos(ang) * 1.2, 0.6 + rnd(), Math.sin(ang) * 1.2), now, 380 + rnd() * 200, 4,
                            PX, GOLD_RAMP));
                }
            }
        }

        // ------------------------------------------------ judgement: marks
        for (Iterator<Mark> it = MARKS.values().iterator(); it.hasNext();) {
            Mark mk = it.next();
            Entity e = level.getEntity(mk.target);
            if (mk.settle < 0 && mk.gone < 0 && now > mk.until + 700) mk.gone = now;
            double gt = mk.gone < 0 ? -1 : now - mk.gone;
            double tt = mk.settle < 0 ? -1 : now - mk.settle;
            if (gt > 320 || tt > 1400 || e == null && mk.settle < 0) {
                it.remove();
                continue;
            }
            if (now < mk.appear) continue;
            double age = now - mk.appear;
            double p = clamp(age / Math.max(1, mk.until - mk.appear));
            Vec3 pos = e != null ? e.getPosition(partial) : mk.lastTip;
            if (pos == null) continue;
            float bw = e != null ? e.getBbWidth() : 0.6f, bh = e != null ? e.getBbHeight() : 1.8f;
            double lastShare = mk.shares.isEmpty() ? -1e9 : com.stardew.craft.port.PortJava.getLast(mk.shares);
            double sh = now - lastShare;
            if (!mk.rang) {
                mk.rang = true;
                level.playLocalSound(pos.x, pos.y + bh, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.45f, 0.75f, false);
                FLASHES.add(new Flash(pos.add(0, bh + 1.2, 0), now, 0.5f, ICE));
            }
            // The sword: hanging, turning, lower as time passes and with every share; the verdict drops it
            double appearQ = clamp(age / 200);
            double hang = 1.35 - 0.9 * p - 0.05 * Math.min(6, mk.shares.size()) + 0.03 * Math.sin(age / 280)
                    + 0.9 * Math.pow(1 - appearQ, 2) - (sh < 160 ? 0.12 * (1 - sh / 160) : 0);
            Vec3 tip = pos.add(0, bh + hang, 0);
            if (mk.settle >= 0) {
                if (Double.isNaN(mk.groundY)) {
                    mk.groundY = ground(level, e, pos.x, pos.y + 0.3, pos.z);
                    Entity from = level.getEntity(mk.caster);
                    double dx = from == null ? 1 : pos.x - from.getX(), dz = from == null ? 0 : pos.z - from.getZ(), dl = Math.hypot(dx, dz);
                    mk.scarX = dl < 1e-3 ? 1 : dx / dl;
                    mk.scarZ = dl < 1e-3 ? 0 : dz / dl;
                    mk.lastTip = new Vec3(pos.x, pos.y, pos.z);
                }
                double from = (mk.lastTip == null ? pos.y : mk.lastTip.y) + bh + Math.max(0.35, hang);
                double fall = clamp(tt / SETTLE_FALL_MS);
                tip = new Vec3(pos.x, from + (mk.groundY - 0.25 - from) * fall * fall, pos.z);
                if (tt >= SETTLE_FALL_MS && !mk.landed) {
                    mk.landed = true;
                    Vec3 g = new Vec3(pos.x, mk.groundY + 0.05, pos.z);
                    SCARS.add(new Scar(g, mk.scarX, mk.scarZ, now));
                    FLASHES.add(new Flash(g.add(0, 0.4, 0), now, 1.1f, WHITE_LIGHT));
                    RINGS.add(new Ring(g, new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), now, 1.2f));
                    level.playLocalSound(g.x, g.y, g.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 0.9f, false);
                    level.playLocalSound(g.x, g.y, g.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.55f, 1.25f, false);
                    for (int i = 0; i < 14; i++) {
                        double ang = rnd() * Math.PI * 2, sp = 1.2 + rnd() * 1.6;
                        BITS.add(new Bit(g, new Vec3(Math.cos(ang) * sp, 1.5 + rnd() * 1.5, Math.sin(ang) * sp), now, 400 + rnd() * 300, 9,
                                PX * (float) (1 + rnd() * 0.5), i % 3 == 0 ? GOLD_RAMP : STEEL_RAMP));
                    }
                }
                if (tt >= SETTLE_HOLD_MS && !mk.shattered) {
                    mk.shattered = true;
                    for (int i = 0; i < 22; i++) {
                        double y = rnd() * (SWORD_TIP + 6) - 6;
                        Vec3 at = tip.add(0, (SWORD_TIP - y) / 16 * SWORD_S, 0);
                        double ang = rnd() * Math.PI * 2, sp = 0.6 + rnd();
                        BITS.add(new Bit(at, new Vec3(Math.cos(ang) * sp, 0.4 + rnd() * 1.2, Math.sin(ang) * sp), now, 420 + rnd() * 320, 6,
                                PX * (float) (1 + rnd() * 0.5), y < 1 ? GOLD_RAMP : STEEL_RAMP));
                    }
                }
            } else {
                mk.lastTip = new Vec3(pos.x, pos.y, pos.z);
            }
            if (gt >= 0) tip = tip.add(0, 0.7 * Math.pow(gt / 320, 2), 0);
            boolean drawSword = !(mk.settle >= 0 && mk.shattered);
            Vector3f tipR = rel(tip, cam);
            float nm = near(tipR);
            if (drawSword) {
                double th = mk.spin + age * 0.0011;
                Vector3f u = new Vector3f(0, -1, 0), f = new Vector3f((float) Math.cos(th), 0, (float) Math.sin(th));
                Vector3f r = new Vector3f(u).cross(f).normalize();
                Vector3f origin = new Vector3f(tipR).add(0, SWORD_TIP / 16 * SWORD_S, 0);
                Matrix4f frame = FxMesh.frame(origin, r, u, f, SWORD_S);
                float gq = (float) (gt < 0 ? 1 : 1 - gt / 320);
                float sc = (float) (0.35 + 0.65 * appearQ) * gq;
                int tint = tt >= SETTLE_FALL_MS
                        ? lerp(0xFFFFFF, 0x9098B8, (float) clamp((tt - SETTLE_FALL_MS) / (SETTLE_HOLD_MS - SETTLE_FALL_MS))) : 0xFFFFFF;
                Vector3f pivotAt = null;
                swords.add(() -> SWORD.part(out[0], m0, frame, "sword", pivotAt, null, sc, 1, sc, tint));
                // Sapphire light at the guard; a faint aiming line from the point to the head
                Vector3f guard = new Vector3f(origin);
                float ga = (float) (0.32 + (sh < 200 ? 0.3 * (1 - sh / 200) : 0)) * gq * nm * (float) appearQ;
                glow.add(() -> SoftFx.billboard(out[0], m0, guard, right, up, 0.5f, 0, BLUE_LIGHT, ga));
                if (sh < 110) {
                    Vector3f blade = new Vector3f(tipR).add(0, SWORD_TIP / 32 * SWORD_S, 0);
                    float fa = (float) (0.55 * (1 - sh / 110)) * nm;
                    flash.add(() -> SoftFx.billboard(out[0], m0, blade, right, up, 0.35f, 0, WHITE_LIGHT, fa));
                }
                if (mk.settle < 0) {
                    Vector3f head = rel(pos.add(0, bh, 0), cam);
                    float aa = (float) ((0.16 + 0.06 * Math.sin(age / 90)) * appearQ) * gq * near(head);
                    streak.add(() -> SoftFx.streak(out[0], m0, head, tipR, view, 0.06f, BLUE_LIGHT, aa));
                } else if (tt < SETTLE_FALL_MS + 60) {
                    // The drop's streak
                    Vector3f topR = rel(tip.add(0, SWORD_TIP / 16 * SWORD_S + 1.2, 0), cam);
                    float aa = 0.6f * (float) (1 - clamp((tt - SETTLE_FALL_MS) / 60)) * nm;
                    streak.add(() -> SoftFx.streak(out[0], m0, tipR, topR, view, 0.3f, WHITE_LIGHT, aa));
                }
            }
            if (e == null) continue;
            // Brackets closing in, pips counting down
            Vec3 mid = pos.add(0, bh / 2, 0);
            Vector3f mc0 = rel(mid, cam);
            float bn = near(mc0);
            double k = 2.1 - 0.8 * clamp(age / 160) - 0.45 * p;
            if (mk.settle >= 0) k = Math.max(0.8, k - 0.6 * clamp(tt / 80));
            boolean showBr = (mk.settle < 0 || tt < 140) && gt < 0;
            if (showBr) {
                double hw = (bw / 2 + 0.22) * k, hh = (bh / 2 + 0.18) * k;
                float ps = PX * 1.1f * (0.3f + 0.7f * bn);
                double remain = mk.until - now;
                boolean blink = mk.settle < 0 && remain < 1200 && ((int) (now / 110)) % 2 == 0;
                boolean white = sh < 120 || mk.settle >= 0 || blink;
                for (int cx = -1; cx <= 1; cx += 2) {
                    for (int cy = -1; cy <= 1; cy += 2) {
                        for (int j = 0; j < 5; j++) {
                            int col = white ? (j == 0 ? WHITE : STEEL_L) : j == 0 ? PGOLD : j < 3 ? GOLD : DGOLD;
                            float ox = (float) (cx * hw - cx * j * PX * 1.1), oy = (float) (cy * hh);
                            float ox2 = (float) (cx * hw), oy2 = (float) (cy * hh - cy * j * PX * 1.1);
                            Vector3f a1 = new Vector3f(mc0).add(new Vector3f(right).mul(ox)).add(new Vector3f(up).mul(oy));
                            Vector3f a2 = new Vector3f(mc0).add(new Vector3f(right).mul(ox2)).add(new Vector3f(up).mul(oy2));
                            int cc = col;
                            pixels.add(() -> PixelCanvas.square(buffers, m0, a1, right, up, ps, cc));
                            if (j > 0) pixels.add(() -> PixelCanvas.square(buffers, m0, a2, right, up, ps, cc));
                        }
                    }
                }
                if (mk.settle < 0) {
                    int lit = (int) Math.ceil((1 - p) * 5);
                    for (int i = 0; i < 5; i++) {
                        float ox = (float) ((i - 2) * 3 * PX * 1.1);
                        float oy = (float) (-hh - 3 * PX * 1.1);
                        int col = i < lit ? (i == lit - 1 && ((int) (now / 250)) % 2 == 0 ? ICE : SAPH) : NAVY;
                        for (int dx = 0; dx < 2; dx++) {
                            Vector3f at = new Vector3f(mc0).add(new Vector3f(right).mul(ox + dx * PX * 1.1f)).add(new Vector3f(up).mul(oy));
                            pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, ps, col));
                        }
                    }
                }
            }
            // The dashed circle turning on the ground
            if (mk.settle < 0 && gt < 0) {
                double gy = ground(level, e, pos.x, pos.y + 0.3, pos.z) + 0.03;
                double R = bw * 0.5 + 0.35;
                int n = (int) Math.round(Math.PI * 2 * R / PX);
                double turn = age * 0.0009;
                for (int i = 0; i < n; i++) {
                    if (i % 6 >= 4) continue;
                    double ang = Math.PI * 2 * i / n + turn;
                    if (i / (double) n > clamp(age / 260)) continue;
                    int col = i % 6 == 0 ? ICE : i % 6 == 3 ? DSAPH : SAPH;
                    Vector3f at = rel(new Vec3(pos.x + Math.cos(ang) * R, gy, pos.z + Math.sin(ang) * R), cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
                }
                Vector3f gc = rel(new Vec3(pos.x, gy + 0.01, pos.z), cam);
                float ga = (float) (0.14 + 0.1 * p) * (float) clamp(age / 260);
                float gr = (float) R * 1.2f;
                glow.add(() -> SoftFx.quad(out[0], m0, gc, new Vector3f(gr, 0, 0), new Vector3f(0, 0, gr), BLUE_LIGHT, ga));
            }
        }

        // ------------------------------------------------ shared damage running out to the marked
        for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext();) {
            Beam b = it.next();
            double t = now - b.start();
            Entity from = level.getEntity(b.caster()), to = level.getEntity(b.target());
            if (t > 280 || from == null || to == null) {
                it.remove();
                continue;
            }
            Vec3 a = from.getPosition(partial).add(0, from.getBbHeight() * 0.6, 0), z = to.getPosition(partial).add(0, to.getBbHeight() * 0.5, 0);
            double len = a.distanceTo(z);
            double head = clamp(t / 90), tail = clamp((t - 120) / 160);
            Vec3 d = z.subtract(a);
            for (double s = tail * len; s <= head * len; s += PX * 2) {
                if (((int) (s / PX / 2 + t / 30)) % 3 == 2) continue;
                Vector3f at = rel(a.add(d.scale(s / len)), cam);
                float nn = near(at);
                if (nn <= 0) continue;
                int col = s > head * len - 0.3 ? WHITE : ((int) (s / PX / 2)) % 2 == 0 ? ICE : SAPH;
                float ps = PX * (0.3f + 0.7f * nn);
                pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, ps, col));
            }
            Vector3f ha = rel(a.add(d.scale(tail)), cam), hz = rel(a.add(d.scale(head)), cam);
            float la = (float) (0.4 * (1 - t / 280));
            streak.add(() -> SoftFx.streak(out[0], m0, ha, hz, view, 0.1f, BLUE_LIGHT, la));
        }

        // ------------------------------------------------ the verdict's scar in the ground
        for (Iterator<Scar> it = SCARS.iterator(); it.hasNext();) {
            Scar sc = it.next();
            double t = now - sc.start();
            if (t > 1300) {
                it.remove();
                continue;
            }
            double reach = clamp(t / 70), gone = clamp((t - 700) / 600);
            double nx = -sc.dz(), nz = sc.dx(), L = 0.95;
            for (int lane = 0; lane < 2; lane++) {
                double off = lane == 0 ? 0.14 : -0.14;
                int n = (int) Math.round(2 * L / PX);
                for (int i = 0; i <= n; i++) {
                    double s = -L + i * PX;
                    if (i / (double) n > reach) continue;
                    if (gone > 0 && ((i * 7 + lane * 3) % 10) < gone * 10) continue;
                    double f = Math.abs(s) / L;
                    int col = t < 90 ? (f < 0.7 ? WHITE : STEEL_L) : lane == 0 ? (f < 0.5 ? PGOLD : f < 0.85 ? GOLD : DGOLD)
                            : (f < 0.5 ? ICE : f < 0.85 ? SAPH : DSAPH);
                    Vector3f at = rel(sc.c().add(sc.dx() * s + nx * off, 0, sc.dz() * s + nz * off), cam);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, at, flatR, flatU, PX, col));
                }
                if (t < 500) {
                    Vector3f a = rel(sc.c().add(-sc.dx() * L * reach + nx * off, 0.02, -sc.dz() * L * reach + nz * off), cam);
                    Vector3f b = rel(sc.c().add(sc.dx() * L * reach + nx * off, 0.02, sc.dz() * L * reach + nz * off), cam);
                    float la = (float) (0.5 * (1 - t / 500));
                    int lc = lane == 0 ? GOLD_LIGHT : BLUE_LIGHT;
                    streak.add(() -> SoftFx.streak(out[0], m0, a, b, new Vector3f(0, 1, 0), 0.12f, lc, la));
                }
            }
        }

        // ------------------------------------------------ flashes and pixels
        for (Iterator<Flash> it = FLASHES.iterator(); it.hasNext();) {
            Flash fl = it.next();
            double t = now - fl.start();
            if (t > 220) {
                it.remove();
                continue;
            }
            Vector3f at = rel(fl.at(), cam);
            float nn = near(at);
            if (t < 110) flash.add(() -> SoftFx.billboard(out[0], m0, at, right, up, fl.size() * 0.6f, 0, WHITE_LIGHT,
                    (float) (0.7 * (1 - t / 110)) * nn));
            glow.add(() -> SoftFx.billboard(out[0], m0, at, right, up, fl.size(), 0, fl.rgb(), (float) (0.4 * (1 - t / 220)) * nn));
        }
        for (Iterator<Bit> it = BITS.iterator(); it.hasNext();) {
            Bit b = it.next();
            double t = now - b.born();
            if (t > b.life()) {
                it.remove();
                continue;
            }
            Vector3f at = rel(b.pos(now), cam);
            float nn = near(at);
            if (nn <= 0) continue;
            int[] ramp = b.ramp();
            int col = ramp[Math.min(ramp.length - 1, (int) (t / b.life() * ramp.length))];
            float ps = b.size() * (0.3f + 0.7f * nn);
            pixels.add(() -> PixelCanvas.square(buffers, m0, at, right, up, ps, col));
        }
        while (BITS.size() > 500) com.stardew.craft.port.PortJava.removeFirst(BITS);

        if (!shields.isEmpty()) {
            out[0] = SHIELD.begin(buffers);
            shields.forEach(Runnable::run);
            SHIELD.end(buffers);
        }
        if (!swords.isEmpty()) {
            out[0] = SWORD.begin(buffers);
            swords.forEach(Runnable::run);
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

    /** The lozenge's corner {@code i} (0 front, 1 right, 2 back, 3 left), as an x/z offset. */
    private static double[] corner(int i, double R, double fx, double fz, double sx, double sz) {
        return switch (Math.floorMod(i, 4)) {
            case 0 -> new double[] {fx * R, fz * R};
            case 1 -> new double[] {sx * R, sz * R};
            case 2 -> new double[] {-fx * R, -fz * R};
            default -> new double[] {-sx * R, -sz * R};
        };
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }
}
