package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The dwarf dagger's 「开矿」 debris (矮人匕首/设计.md): what a mining strike knocks loose. Presentation only.
 * <ul>
 * <li>Molten bead: a small 3D lump, white-gold → orange → rose copper, a two-step streak behind it and a warm light under
 * it while hot; where it lands it presses a copper splat on the ground that cools and goes from its edge in.</li>
 * <li>Rock: a 3D lump of grey-brown stone with one face of copper showing; tumbles, bounces once, settles, shrinks.</li>
 * <li>Spark: a thin 3D sliver of copper along its flight, gold → orange → dark, a one-pixel streak; bounces once.</li>
 * <li>Flake: a thin 3D plate (gold core or patina) that turns over as it drifts down, bright when it faces the light.</li>
 * <li>Slab: a thin plate of rock heaved up on one edge beside the thrust's seam, held, sunk back.</li>
 * <li>Ring rock: one of the stones a dendrite shoves out round its root, tipped outward and sunk back.</li>
 * <li>Dust ring: a flat ring of dust puffs spreading on the ground, thinning by a hand-set order.</li>
 * </ul>
 * Every direction, speed, size and life is in a hand-set table below; nothing is drawn from a random function.
 */
public final class CopperOreFx {
    private static final float P = 1 / 16f;
    /** Molten copper by age: white-gold, gold, orange, rose copper, dark copper. */
    private static final int[] MOLTEN = {0xFFF4C0, 0xFFC94E, 0xEE8436, 0xC6623F, 0x8E4232};
    private static final double[] MOLTEN_AT = {0, 90, 220, 420, 700};
    /** Stone: lit face, side, shadow; and the copper face it shows. */
    private static final int STONE_TOP = 0x9C8A6E, STONE_SIDE = 0x7A6852, STONE_LOW = 0x54443A, VEIN = 0xC66A44;
    private static final int GOLD = 0xFFCF5A, GOLD_DIM = 0xB8862E, PATINA = 0x5FB89E, PATINA_DIM = 0x357A6A;
    private static final int DUST = 0xC4B394, DUST_DIM = 0xA4927A;

    /** A splat as it is pressed: rows of the ground decal, '#' copper, '+' its bright rim, '.' none. Origin the middle. */
    private static final String[] SPLAT = {
            "..++#..",
            ".+####+",
            "+######",
            ".#####+",
            "..+##.."};
    /** The order the splat goes in, edge first: a cell goes once the fade passes its digit (tenths). */
    private static final String[] SPLAT_PEEL = {
            "..12...",
            ".256731",
            "1578962",
            ".46985.",
            "..23..."};

    // ------------------------------------------------------------------ hand tables (speeds in blocks/s, sizes in px)

    /** Hit rocks, in the hit's frame (side along the cut, up, toward the camera): side, up, toward, size, life. */
    private static final float[][] HIT_ROCKS = {{-1.3f, 1.6f, 0.5f, 1.5f, 640}, {1.1f, 2.1f, 0.2f, 1, 580}, {0.4f, 1.2f, 0.9f, 1.5f, 700}};
    private static final float[][] CRIT_ROCKS = {{-1.8f, 1.9f, 0.3f, 2, 720}, {1.6f, 1.4f, 0.6f, 1.5f, 660}};
    /** The hit's bead: side, up, toward. */
    private static final float[] HIT_BEAD = {0.35f, 1.5f, 0.45f};
    /** Crit gold flakes: angle round the hit (degrees, on the camera plane), speed, lift. */
    private static final float[][] CRIT_FLAKES = {{15, 1.6f, 1.0f}, {75, 1.2f, 1.6f}, {140, 1.8f, 0.8f}, {200, 1.3f, 1.3f},
            {255, 1.7f, 0.6f}, {320, 1.1f, 1.8f}};
    /** Swing sparks per mining move, in view space (right, up, ahead) at the tip: 下凿, 横撬, 直钻. */
    private static final float[][][] SWING_SPARKS = {
            {{-0.6f, -2.4f, 1.0f}, {0.4f, -2.0f, 1.4f}, {-0.1f, -2.8f, 0.6f}},
            {{2.2f, 0.6f, 1.0f}, {1.8f, 1.2f, 0.5f}},
            {{0.3f, 0.5f, 3.4f}, {-0.5f, 0.2f, 3.0f}, {0.6f, -0.3f, 2.8f}, {-0.2f, 0.8f, 3.6f}}};
    /** The thrust's windup: four stones hop out of the cross seam (angle from the facing, out, up, size). */
    private static final float[][] WINDUP = {{30, 0.7f, 2.2f, 2}, {120, 0.5f, 2.6f, 1.5f}, {210, 0.8f, 2.0f, 2}, {300, 0.6f, 2.4f, 1.5f}};
    /** The ring a dendrite shoves out: angle (degrees from the facing), size. */
    private static final float[][] RING = {{0, 3}, {38, 2.5f}, {70, 3}, {105, 2}, {140, 2.5f}, {178, 3}, {212, 2.5f}, {250, 2}, {290, 3}, {325, 2.5f}};
    /** The rush's stab: six stones (angle, out, up, size). */
    private static final float[][] STAB = {{10, 0.9f, 2.4f, 2}, {70, 0.7f, 2.8f, 1.5f}, {130, 1.0f, 2.1f, 2}, {190, 0.8f, 2.6f, 1.5f},
            {250, 0.9f, 2.2f, 2}, {310, 0.6f, 2.9f, 1.5f}};
    /** The dust ring: angle, size (px), the fade digit it goes at. */
    private static final float[][] DUST_RING = {{0, 3, 5}, {24, 2, 2}, {47, 3, 8}, {70, 2, 4}, {95, 3, 6}, {118, 2, 1}, {140, 3, 7},
            {165, 2, 3}, {190, 3, 9}, {212, 2, 5}, {236, 3, 2}, {260, 2, 6}, {283, 3, 4}, {306, 2, 8}, {330, 3, 3}, {352, 2, 7}};
    /** Spin axes, taken in turn. */
    private static final Vector3f[] AXES = {new Vector3f(1, 0.4f, 0.2f).normalize(), new Vector3f(0.3f, 1, 0.5f).normalize(),
            new Vector3f(0.7f, 0.1f, 1).normalize(), new Vector3f(1, 1, 0).normalize(), new Vector3f(0.1f, 0.6f, 1).normalize()};

    private enum Kind { BEAD, ROCK, SPARK, GOLD_FLAKE, PATINA_FLAKE, CHUNK_COPPER, CHUNK_PATINA }

    private static final class Bit {
        final Kind kind;
        final Vec3 o;
        Vec3 v;
        final double born, life;
        final float size, floor;
        final int axis;
        double landedAt = -1;
        Vec3 landed;

        Bit(Kind kind, Vec3 o, Vec3 v, double born, double life, float size, float floor, int axis) {
            this.kind = kind;
            this.o = o;
            this.v = v;
            this.born = born;
            this.life = life;
            this.size = size;
            this.floor = floor;
            this.axis = axis;
        }
    }

    private record Splat(Vec3 at, double born, int turn) {}

    private record Slab(Vec3 hinge, Vector3f out, double born, float w, float h) {}

    private record Ring(Vec3 at, Vector3f facing, double born) {}

    private record Light(Vec3 at, double born, double life, float size, float alpha, boolean pillar) {}

    private static final List<Bit> BITS = new ArrayList<>();
    private static final List<Splat> SPLATS = new ArrayList<>();
    private static final List<Slab> SLABS = new ArrayList<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Light> LIGHTS = new ArrayList<>();
    /** Swings waiting for their contact frame to throw sparks: move, when. */
    private static final List<double[]> PENDING_SPARKS = new ArrayList<>();

    private CopperOreFx() {}

    public static void clear() {
        BITS.clear();
        SPLATS.clear();
        SLABS.clear();
        RINGS.clear();
        LIGHTS.clear();
        PENDING_SPARKS.clear();
    }

    // ------------------------------------------------------------------ spawning

    /** A blade hit at {@code at}: one molten bead squeezed out, three rocks; on a crit two more rocks and six gold flakes. */
    public static void hit(Vec3 at, Vector3f side, Vector3f toCam, boolean crit, float floor, double now) {
        Vec3 s = new Vec3(side.x, side.y, side.z), c = new Vec3(toCam.x, toCam.y, toCam.z);
        add(new Bit(Kind.BEAD, at, s.scale(HIT_BEAD[0]).add(0, HIT_BEAD[1], 0).add(c.scale(HIT_BEAD[2])), now + 40, 2000, 1.5f, floor, 0));
        throwRocks(HIT_ROCKS, at, s, c, floor, now);
        if (!crit) return;
        throwRocks(CRIT_ROCKS, at, s, c, floor, now + 10);
        Vector3f up = new Vector3f(side).cross(toCam).normalize();
        for (int i = 0; i < CRIT_FLAKES.length; i++) {
            float[] f = CRIT_FLAKES[i];
            double a = Math.toRadians(f[0]);
            Vec3 v = new Vec3(side.x * Math.cos(a) + up.x * Math.sin(a), side.y * Math.cos(a) + up.y * Math.sin(a), side.z * Math.cos(a) + up.z * Math.sin(a))
                    .scale(f[1]).add(0, f[2], 0);
            add(new Bit(Kind.GOLD_FLAKE, at, v, now + 20 + i * 12, 900, 1.5f, floor, i));
        }
        LIGHTS.add(new Light(at, now, 120, 0.5f, 0.35f, false));
    }

    private static void throwRocks(float[][] kit, Vec3 at, Vec3 s, Vec3 c, float floor, double now) {
        for (int i = 0; i < kit.length; i++) {
            float[] r = kit[i];
            add(new Bit(Kind.ROCK, at, s.scale(r[0]).add(0, r[1], 0).add(c.scale(r[2])), now + i * 15, r[4], r[3], floor, i + 1));
        }
    }

    /** Our swing {@code move} reaches its cut at {@code when}: sparks fly from the blade tip then. */
    public static void swing(int move, double when) {
        PENDING_SPARKS.add(new double[] {move % 3, when});
    }

    /** The thrust's windup at {@code at} facing {@code facing}: four stones hop out of the cross seam. */
    public static void windup(Vec3 at, Vec3 facing, double now) {
        for (int i = 0; i < WINDUP.length; i++) {
            float[] w = WINDUP[i];
            Vec3 d = turn(facing, w[0]);
            add(new Bit(Kind.ROCK, at.add(d.scale(0.3)).add(0, 0.05, 0), d.scale(w[1]).add(0, w[2], 0), now + i * 20, 560, w[3], (float) at.y, i));
        }
        LIGHTS.add(new Light(at.add(0, 0.1, 0), now, 260, 0.9f, 0.3f, false));
    }

    /** A slab heaved up beside the seam at {@code at}, hinged on its edge, tipping toward {@code out}. */
    public static void slab(Vec3 at, Vec3 out, double when) {
        SLABS.add(new Slab(at, new Vector3f((float) out.x, 0, (float) out.z).normalize(), when, 3 * P, 2 * P));
    }

    /** Molten spatter thrown up from the seam as the blade drags past, and a spark off the tip. */
    public static void spatter(Vec3 at, Vec3 dir, int i, double when) {
        Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(i % 2 == 0 ? 0.5 : -0.5);
        add(new Bit(Kind.BEAD, at.add(0, 0.05, 0), side.add(0, 1.6 + (i % 3) * 0.3, 0).add(dir.scale(0.4)), when, 1500, 1, (float) at.y, i));
        add(new Bit(Kind.SPARK, at.add(0, 0.1, 0), dir.scale(-1.6).add(side.scale(1.4)).add(0, 1.1, 0), when + 20, 360, 1, (float) at.y, i));
    }

    /** A dendrite bursts at {@code base}: the ring of stones, a dust ring, a short warm pillar. */
    public static void burst(Vec3 base, Vec3 facing, double now) {
        RINGS.add(new Ring(base, new Vector3f((float) facing.x, 0, (float) facing.z).normalize(), now));
        LIGHTS.add(new Light(base, now, 300, 0.7f, 0.45f, true));
    }

    /** A molten bead dripping from a dendrite tip at {@code p}. */
    public static void drip(Vec3 p, float floor, int i, double now) {
        double sx = (i % 3 - 1) * 0.12, sz = ((i + 1) % 3 - 1) * 0.12;
        add(new Bit(Kind.BEAD, p, new Vec3(sx, 0.2, sz), now, 2000, 1.5f, floor, i));
    }

    /** Beads flung off the dendrite's tips as it bursts: from {@code p} outward along {@code out}. */
    public static void fling(Vec3 p, Vec3 out, float floor, int i, double now) {
        add(new Bit(Kind.BEAD, p, out.scale(1.2).add(0, 1.4, 0), now, 2000, 1.5f, floor, i));
    }

    /** A patina flake peeling off a tip at {@code p}. */
    public static void patina(Vec3 p, float floor, int i, double now) {
        double sx = (i % 2 == 0 ? 0.25 : -0.2), sz = (i % 3 - 1) * 0.2;
        add(new Bit(Kind.PATINA_FLAKE, p, new Vec3(sx, 0.3, sz), now, 1500, 1.5f, floor, i));
    }

    /** A piece of the dendrite as it crumbles: copper or patina, thrown out from {@code p} along {@code out}. */
    public static void chunk(Vec3 p, Vec3 out, boolean green, float size, float floor, int i, double when) {
        add(new Bit(green ? Kind.CHUNK_PATINA : Kind.CHUNK_COPPER, p, out, when, 900, size, floor, i));
    }

    /** Gold flakes off a tip as the rush clears the cooldown. */
    public static void goldFrom(Vec3 p, float floor, int i, double when) {
        Vec3 v = turn(new Vec3(1, 0, 0), i * 72 + 20).scale(0.9).add(0, 1.3, 0);
        add(new Bit(Kind.GOLD_FLAKE, p, v, when, 900, 1.5f, floor, i));
    }

    /** The rush's stab at {@code at}: six stones jump round the blade. */
    public static void stab(Vec3 at, Vec3 facing, double now) {
        for (int i = 0; i < STAB.length; i++) {
            float[] w = STAB[i];
            Vec3 d = turn(facing, w[0]);
            add(new Bit(Kind.ROCK, at.add(d.scale(0.25)).add(0, 0.05, 0), d.scale(w[1]).add(0, w[2], 0), now + i * 15, 600, w[3], (float) at.y, i));
        }
        LIGHTS.add(new Light(at.add(0, 0.1, 0), now, 220, 0.8f, 0.4f, false));
    }

    /** A rush stride at {@code foot}: two pebbles kicked back and out, a small ember where the foot came down. */
    public static void step(Vec3 foot, Vec3 dir, int n, double now) {
        Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(n % 2 == 0 ? 1 : -1);
        add(new Bit(Kind.ROCK, foot.add(0, 0.05, 0), dir.scale(-1.2).add(side.scale(0.5)).add(0, 1.5, 0), now, 460, 2, (float) foot.y, n));
        add(new Bit(Kind.ROCK, foot.add(0, 0.05, 0), dir.scale(-0.8).add(side.scale(0.9)).add(0, 1.9, 0), now + 30, 420, 1, (float) foot.y, n + 1));
        LIGHTS.add(new Light(foot.add(0, 0.05, 0), now, 200, 0.35f, 0.3f, false));
    }

    private static void add(Bit b) {
        if (BITS.size() > 300) com.stardew.craft.port.PortJava.removeFirst(BITS);
        BITS.add(b);
    }

    private static Vec3 turn(Vec3 f, double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        Vec3 h = new Vec3(f.x, 0, f.z);
        h = h.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : h.normalize();
        return new Vec3(h.x * c - h.z * s, 0, h.x * s + h.z * c);
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        Matrix4f m = pose.last().pose();
        Vec3 cam = camera.getPosition();
        Vector3f camR = new Vector3f(camera.getLeftVector()).negate(), camU = new Vector3f(camera.getUpVector());
        Vector3f look = new Vector3f(camera.getLookVector());
        releaseSparks(camera, now);

        BITS.removeIf(b -> now - b.born > b.life || b.landedAt >= 0 && now - b.landedAt > settle(b));
        SPLATS.removeIf(s -> now - s.born > 900);
        SLABS.removeIf(s -> now - s.born > 460);
        RINGS.removeIf(r -> now - r.born > 900);
        LIGHTS.removeIf(l -> now - l.born > l.life);

        List<Runnable> glows = new ArrayList<>();
        VertexConsumer[] gl = new VertexConsumer[1];
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        Quaternionf q = new Quaternionf();
        for (Bit b : BITS) {
            double t = now - b.born;
            if (t < 0) continue;
            Vec3 p = at(b, t, now);
            Vector3f c = rel(p, cam);
            float sz = b.size * P;
            double sinceLand = b.landedAt < 0 ? 0 : now - b.landedAt;
            float shrink = (float) Math.max(0, Math.min(1, 1 - (sinceLand - settle(b) + 160) / 160));
            switch (b.kind) {
                case BEAD -> {
                    int col = ramp(MOLTEN, MOLTEN_AT, t);
                    // Two-step streak behind it while it flies
                    if (b.landedAt < 0) {
                        for (int k = 1; k <= 2; k++) {
                            double tt = Math.max(0, t - 22 * k);
                            Vector3f sc = rel(at(b, tt, now), cam);
                            box(out, m, sc, q.identity(), sz * (1 - 0.3f * k), ramp(MOLTEN, MOLTEN_AT, t + 120 * k));
                        }
                        box(out, m, c, q.identity(), sz, col);
                        if (t < 450) {
                            float a = (float) (0.3 * (1 - t / 450));
                            glows.add(() -> SoftFx.billboard(gl[0], m, c, camR, camU, 0.22f + sz, 0, 0xFFB050, a));
                        }
                    }
                }
                case ROCK, CHUNK_COPPER, CHUNK_PATINA -> {
                    float spin = b.landedAt >= 0 ? (float) ((b.landedAt - b.born) / 1000 * 9) : (float) (t / 1000 * 9);
                    q.identity().rotateAxis(spin, AXES[b.axis % AXES.length]);
                    int top = b.kind == Kind.ROCK ? STONE_TOP : b.kind == Kind.CHUNK_COPPER ? 0xD8794C : PATINA;
                    int sid = b.kind == Kind.ROCK ? STONE_SIDE : b.kind == Kind.CHUNK_COPPER ? 0xB05A3A : 0x4C9C86;
                    int low = b.kind == Kind.ROCK ? STONE_LOW : b.kind == Kind.CHUNK_COPPER ? 0x7E3E2C : PATINA_DIM;
                    int face = b.kind == Kind.ROCK ? VEIN : b.kind == Kind.CHUNK_COPPER ? 0xF09A5C : 0x8ED8C0;
                    rock(out, m, c, q, sz * shrink, top, sid, low, face);
                }
                case SPARK -> {
                    if (b.landedAt >= 0 && sinceLand > 80) continue;
                    Vec3 v = vel(b, t);
                    Vector3f dir = new Vector3f((float) v.x, (float) v.y, (float) v.z);
                    if (dir.lengthSquared() < 1e-6f) dir.set(0, 1, 0);
                    dir.normalize();
                    int col = t < 110 ? 0xFFE38A : t < 230 ? 0xF2953C : 0x9A4A2C;
                    q.identity().rotationTo(new Vector3f(0, 0, 1), dir);
                    boxXYZ(out, m, c, q, P, P, 3 * P, col);
                    // One-pixel streak: three squares behind, dimmer
                    for (int k = 1; k <= 3; k++) {
                        Vector3f sc = rel(at(b, Math.max(0, t - 16 * k), now), cam);
                        boxXYZ(out, m, sc, q.identity(), P * 0.7f, P * 0.7f, P * 0.7f, k == 1 ? 0xF2953C : 0x9A4A2C);
                    }
                }
                case GOLD_FLAKE, PATINA_FLAKE -> {
                    // A slow turn (a fast one strobes): it catches the light once or twice on its way down
                    q.identity().rotateAxis((float) (t / 1000 * 4.5), AXES[b.axis % AXES.length]);
                    Vector3f n = q.transform(new Vector3f(0, 1, 0));
                    boolean lit = Math.abs(n.dot(look)) > 0.8f;
                    int col = b.kind == Kind.GOLD_FLAKE ? lit ? GOLD : GOLD_DIM : lit ? PATINA : PATINA_DIM;
                    boxXYZ(out, m, c, q, sz * shrink, sz * 0.25f * shrink, sz * shrink, col);
                }
            }
        }
        // Slabs: a plate hinged on its seam-side edge, tipping up to 30°, held, sinking back
        for (Slab s : SLABS) {
            double t = now - s.born;
            if (t < 0) continue;
            float tilt = (float) (t < 90 ? t / 90 : t < 210 ? 1 : Math.max(0, 1 - (t - 210) / 250)) * (float) Math.toRadians(32);
            float sink = (float) (t < 210 ? 0 : Math.min(1, (t - 210) / 250)) * s.h;
            Vector3f axis = new Vector3f(s.out).cross(0, 1, 0).normalize();
            q.identity().rotateAxis(-tilt, axis);
            Vector3f half = q.transform(new Vector3f(s.out).mul(s.w / 2)).add(q.transform(new Vector3f(0, P / 2, 0)));
            Vector3f c = rel(s.hinge, cam).add(half).sub(0, sink, 0);
            Quaternionf qq = new Quaternionf(q).mul(new Quaternionf().rotationTo(new Vector3f(1, 0, 0), s.out));
            rockXYZ(out, m, c, qq, s.w, P, s.h, STONE_TOP, STONE_SIDE, STONE_LOW, VEIN);
        }
        // Ring rocks: shoved up and tipped outward, then sunk back into the ground
        for (Ring r : RINGS) {
            double t = now - r.born;
            if (t < 0) continue;
            for (int i = 0; i < RING.length; i++) {
                double tt = t - (i % 3) * 25;
                if (tt < 0) continue;
                double rise = tt < 120 ? tt / 120 : tt < 420 ? 1 : Math.max(0, 1 - (tt - 420) / 380);
                double tip = tt < 120 ? tt / 120 : 1;
                float size = RING[i][1] * P;
                Vec3 d = turn(new Vec3(r.facing.x, 0, r.facing.z), RING[i][0]);
                double rad = 0.55 + 0.25 * Math.min(1, tt / 160);
                Vec3 p = r.at.add(d.scale(rad)).add(0, size * 0.5 * rise - size * (1 - rise) * 0.6, 0);
                Vector3f axis = new Vector3f((float) d.x, 0, (float) d.z).cross(0, 1, 0).normalize();
                q.identity().rotateAxis((float) (-Math.toRadians(55) * tip), axis);
                rock(out, m, rel(p, cam), q, size, STONE_TOP, STONE_SIDE, STONE_LOW, VEIN);
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);

        // Flat ground decals: copper splats and the dust ring
        Vector3f gx = new Vector3f(1, 0, 0), gz = new Vector3f(0, 0, 1);
        for (Splat s : SPLATS) {
            double t = now - s.born;
            float fade = (float) Math.max(0, (t - 450) / 450);
            int col = ramp(MOLTEN, MOLTEN_AT, t * 0.8 + 60), rim = ramp(MOLTEN, MOLTEN_AT, Math.max(0, t * 0.8 - 40));
            for (int y = 0; y < SPLAT.length; y++)
                for (int x = 0; x < SPLAT[y].length(); x++) {
                    char ch = SPLAT[y].charAt(x);
                    if (ch == '.') continue;
                    char pd = SPLAT_PEEL[y].charAt(x);
                    if (pd != '.' && fade * 10 > pd - '0') continue;
                    int dx = x - 3, dz = y - 2;
                    if (s.turn % 2 == 1) { int k = dx; dx = -dz; dz = k; }
                    Vector3f c = rel(s.at, cam).add(dx * P, 0.035f, dz * P);
                    PixelCanvas.square(buffers, m, c, gx, gz, P, ch == '+' ? rim : col);
                }
            if (t < 300) {
                Vector3f c = rel(s.at, cam).add(0, 0.05f, 0);
                float a = (float) (0.22 * (1 - t / 300));
                glows.add(() -> SoftFx.billboard(gl[0], m, c, camR, camU, 0.4f, 0, 0xFF9A40, a));
            }
        }
        for (Ring r : RINGS) {
            double t = now - r.born;
            if (t < 0 || t > 700) continue;
            float fade = (float) (t / 700);
            double rad = 0.5 + 1.4 * (1 - Math.pow(1 - Math.min(1, t / 500), 2));
            for (float[] d : DUST_RING) {
                if (fade * 10 > d[2]) continue;
                Vec3 dir = turn(new Vec3(r.facing.x, 0, r.facing.z), d[0]);
                Vector3f c = rel(r.at.add(dir.scale(rad)), cam).add(0, 0.045f, 0);
                float s = d[1] * P;
                PixelCanvas.square(buffers, m, c, gx, gz, s, d[1] > 2 ? DUST : DUST_DIM);
                PixelCanvas.square(buffers, m, new Vector3f(c).add((float) dir.x * s, 0, (float) dir.z * s), gx, gz, s * 0.6f, DUST_DIM);
            }
        }
        buffers.endBatch(PixelCanvas.squares());

        for (Light l : LIGHTS) {
            double t = now - l.born;
            if (t < 0) continue;
            float a = (float) (l.alpha * (1 - t / l.life));
            Vector3f c = rel(l.at, cam);
            if (l.pillar) {
                // A short warm column at the root: four soft lights stacked, the top ones going first
                for (int k = 0; k < 4; k++) {
                    float ak = a * (1 - k * 0.22f) * (float) Math.max(0, 1 - t / (l.life * (1 - k * 0.18)));
                    Vector3f ck = new Vector3f(c).add(0, 0.25f + k * 0.42f, 0);
                    float sk = l.size * (1 - k * 0.12f);
                    glows.add(() -> SoftFx.billboard(gl[0], m, ck, camR, camU, sk, 0, 0xFFB45A, ak));
                }
            } else {
                glows.add(() -> SoftFx.billboard(gl[0], m, c, camR, camU, l.size, 0, 0xFFAA50, a));
            }
        }
        if (!glows.isEmpty()) {
            gl[0] = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            for (Runnable r : glows) r.run();
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
    }

    /** Swings whose contact frame has come: sparks from where the blade tip is drawn now. */
    private static void releaseSparks(Camera camera, double now) {
        if (PENDING_SPARKS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        for (var it = PENDING_SPARKS.iterator(); it.hasNext();) {
            double[] s = it.next();
            if (now < s[1]) continue;
            it.remove();
            if (now - s[1] > 200 || mc.player == null) continue;
            Vector3f tip = com.stardew.craft.client.weapon.firstperson.DwarfDaggerHands.tipView(now);
            if (tip == null) continue;
            Vector3f r = new Vector3f(camera.getLeftVector()).negate(), u = new Vector3f(camera.getUpVector()), f = new Vector3f(camera.getLookVector());
            Vec3 cam = camera.getPosition();
            Vec3 at = cam.add(r.x * tip.x + u.x * tip.y - f.x * tip.z, r.y * tip.x + u.y * tip.y - f.y * tip.z, r.z * tip.x + u.z * tip.y - f.z * tip.z);
            float floor = (float) mc.player.getY();
            float[][] kit = SWING_SPARKS[(int) s[0]];
            for (int i = 0; i < kit.length; i++) {
                float[] k = kit[i];
                Vec3 v = new Vec3(r.x * k[0] + u.x * k[1] + f.x * k[2], r.y * k[0] + u.y * k[1] + f.y * k[2], r.z * k[0] + u.z * k[1] + f.z * k[2]);
                add(new Bit(Kind.SPARK, at, v, now + i * 14, 380, 1, floor, i));
            }
            LIGHTS.add(new Light(at, now, 140, 0.3f, 0.3f, false));
        }
    }

    /** Where a bit is at {@code t}; on first touching its floor a bead becomes a splat and a rock or spark bounces once. */
    private static Vec3 at(Bit b, double t, double now) {
        if (b.landedAt >= 0) return b.landed;
        double k = t / 1000, g = gravity(b.kind), drag = drag(b.kind);
        double e = (1 - Math.exp(-drag * k)) / drag;
        Vec3 p = b.o.add(b.v.scale(e)).add(0, -g * k * k / 2, 0);
        if (p.y <= b.floor + b.size * P * 0.5 && t > 30) {
            Vec3 land = new Vec3(p.x, b.floor + b.size * P * 0.5, p.z);
            if (b.kind == Kind.BEAD) {
                if (b.size >= 2) SPLATS.add(new Splat(new Vec3(p.x, b.floor, p.z), now, b.axis));
                var mc = Minecraft.getInstance();
                if (mc.level != null && b.size >= 2)
                    mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.PLAYERS, 0.08f, 1.9f, false);
                b.landedAt = now;
                b.landed = land;
                return land;
            }
            b.landedAt = now;
            b.landed = land;
            return land;
        }
        return p;
    }

    private static Vec3 vel(Bit b, double t) {
        double k = t / 1000, drag = drag(b.kind);
        return b.v.scale(Math.exp(-drag * k)).add(0, -gravity(b.kind) * k, 0);
    }

    private static double gravity(Kind k) {
        return switch (k) {
            case GOLD_FLAKE, PATINA_FLAKE -> 1.6;
            case SPARK -> 9;
            default -> 13;
        };
    }

    private static double drag(Kind k) {
        return switch (k) {
            case GOLD_FLAKE, PATINA_FLAKE -> 3.5;
            case SPARK -> 1.2;
            default -> 0.8;
        };
    }

    /** How long a bit lies on the ground before it is gone (the last 160 ms of it shrinking). */
    private static double settle(Bit b) {
        return switch (b.kind) {
            case BEAD -> 0;
            case SPARK -> 80;
            case GOLD_FLAKE, PATINA_FLAKE -> 300;
            default -> 420;
        };
    }

    private static int ramp(int[] cols, double[] at, double t) {
        for (int i = cols.length - 1; i >= 0; i--) if (t >= at[i]) return cols[i];
        return cols[0];
    }

    // ------------------------------------------------------------------ boxes

    private static void box(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float s, int rgb) {
        boxXYZ(out, m, c, q, s, s, s, rgb);
    }

    /** A box of one colour, its faces shaded by where they point (lit from above). */
    private static void boxXYZ(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz, int rgb) {
        faces(out, m, c, q, sx, sy, sz, rgb, rgb, rgb, -1);
    }

    private static void rock(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float s, int top, int side, int low, int vein) {
        rockXYZ(out, m, c, q, s, s * 0.8f, s, top, side, low, vein);
    }

    /** A stone: its faces lit by where they point; its local +z face shows the copper vein. */
    private static void rockXYZ(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz, int top, int side,
            int low, int vein) {
        faces(out, m, c, q, sx, sy, sz, top, side, low, vein);
    }

    private static void faces(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz, int top, int side,
            int low, int vein) {
        if (sx <= 0) return;
        Vector3f x = q.transform(new Vector3f(sx / 2, 0, 0)), y = q.transform(new Vector3f(0, sy / 2, 0)), z = q.transform(new Vector3f(0, 0, sz / 2));
        Vector3f nx = new Vector3f(x).negate(), ny = new Vector3f(y).negate(), nz = new Vector3f(z).negate();
        face(out, m, c, x, y, z, top, side, low, -1);
        face(out, m, c, nx, z, y, top, side, low, -1);
        face(out, m, c, y, z, x, top, side, low, -1);
        face(out, m, c, ny, x, z, top, side, low, -1);
        face(out, m, c, z, x, y, top, side, low, vein);
        face(out, m, c, nz, y, x, top, side, low, -1);
    }

    private static void face(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f n, Vector3f u, Vector3f v, int top, int side, int low,
            int vein) {
        float len = n.length();
        float up = len < 1e-6f ? 0 : n.y / len;
        int rgb = vein >= 0 ? vein : up > 0.5f ? top : up < -0.5f ? low : side;
        float shade = vein >= 0 ? (up < -0.5f ? 0.6f : 1) : up > 0.5f ? 1 : up < -0.5f ? 0.8f : 0.9f + 0.1f * up;
        int r = Math.round((rgb >> 16 & 0xFF) * shade), g = Math.round((rgb >> 8 & 0xFF) * shade), b = Math.round((rgb & 0xFF) * shade);
        float cx = c.x + n.x, cy = c.y + n.y, cz = c.z + n.z;
        corner(out, m, cx - u.x - v.x, cy - u.y - v.y, cz - u.z - v.z, r, g, b);
        corner(out, m, cx + u.x - v.x, cy + u.y - v.y, cz + u.z - v.z, r, g, b);
        corner(out, m, cx + u.x + v.x, cy + u.y + v.y, cz + u.z + v.z, r, g, b);
        corner(out, m, cx - u.x + v.x, cy - u.y + v.y, cz - u.z + v.z, r, g, b);
    }

    private static void corner(VertexConsumer out, Matrix4f m, float x, float y, float z, int r, int g, int b) {
        PortVertex.of(out).addVertex(m, x, y, z).setColor(r, g, b, 255).endVertex();
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }
}
