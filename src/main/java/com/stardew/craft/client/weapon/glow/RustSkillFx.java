package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The rusty sword's tetanus strike, in the world: the rust shackle ({@code rust_shackle}, hand-built in Blockbench
 * with its own animation). An ember runs round the target from the wound, at the legs and then at the waist, and a
 * band of rusted iron grows behind it segment by segment, molten red cooling to fresh rust; each band closes in a
 * knot facing the caster. At 1 s and 2 s both bands squeeze, shed two scales each and age a step, segment by segment
 * from the knot (fresh → ochre → black-brown). At 3 s, as the vulnerability ends, each knot cracks and the bands burst
 * apart into lumps of iron that bounce on the ground, leaving a rust stain that shrinks away. Colour changes swap a
 * segment's texture whole (cross-fading two textures in place flickers). Flying bits are {@link RustFlakeFx}'s.
 * Presentation only.
 */
public final class RustSkillFx {
    private static final DendriteMesh SHACKLE = new DendriteMesh("rust_shackle", "rust_shackle_hot", "rust_shackle_fresh",
            "rust_shackle_ochre", "rust_shackle_dark");
    private static final double BREAK = 3000, LIFE = 3400, STAIN_FROM = 3150, END = 3400 + RustArt.STAIN_MS;
    /** Per band (legs, waist): when it starts forming, how much later it ages, where it sits up the body, its tilt. */
    private static final double[] FORM_OFF = {0, 70}, AGE_OFF = {0, 40};
    // legs and waist: a chest band hid behind a zombie's raised arms
    private static final float[] HOOP_Y = {0.28f, 0.55f};
    private static final float[][] TILT = {{5, -7}, {-4, 6}};
    /** Model units: the band's radius, and how far the chest band was lifted in the model to keep the two apart. */
    private static final float RADIUS = 9, LIFT = 10;
    private static final double SEG_STEP = 22, COOL = 180;

    private static final class Shackle {
        final int target;
        final Vec3 out;      // horizontal, from the target towards the caster
        final double born;
        Vec3 feet;
        float height, width, floor;
        double dead = Double.NaN;
        final BitSet done = new BitSet();

        Shackle(int target, Vec3 out, double born, Entity e) {
            this.target = target;
            this.out = out;
            this.born = born;
            follow(e, 1);
        }

        void follow(Entity e, float partial) {
            feet = e.getPosition(partial);
            height = e.getBbHeight();
            width = Math.max(0.4f, Math.min(1.6f, e.getBbWidth()));
            floor = (float) e.getY();
        }

        /** A target that dies early makes the shackle break at once. */
        double age(double now) {
            double a = now - born;
            return Double.isNaN(dead) ? a : Math.max(a, BREAK + (now - dead));
        }

        float unit() {
            return (width * 0.5f + 0.22f) / RADIUS;
        }
    }

    private record Puff(Vec3 at, double born, boolean mirror, float scale) {}

    private static final List<Shackle> SHACKLES = new ArrayList<>();
    private static final List<Puff> PUFFS = new ArrayList<>();
    // node tables, read from the names once the mesh is loaded: s{band}_{seg}@form.age, f…@form.age.pulse, k{band}@10.0
    private static int[] hoop, form, ageRank, pulse;
    private static char[] kind;
    private static int[][] segByForm;   // [band][form 0..9] -> segment node, [band][10] -> knot

    private RustSkillFx() {}

    public static void clear() {
        SHACKLES.clear();
        PUFFS.clear();
    }

    /** The strike landed on {@code target}, swung from {@code from}. */
    public static void strike(ClientLevel level, Entity target, Vec3 from, double at) {
        Vec3 out = new Vec3(from.x - target.getX(), 0, from.z - target.getZ());
        out = out.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : out.normalize();
        SHACKLES.removeIf(s -> s.target == target.getId());
        if (SHACKLES.size() >= 8) com.stardew.craft.port.PortJava.removeFirst(SHACKLES);
        SHACKLES.add(new Shackle(target.getId(), out, at, target));
    }

    private static boolean nodes() {
        if (hoop != null) return true;
        int n = SHACKLE.nodeCount();
        if (n == 0) return false;
        int[] ho = new int[n], fo = new int[n], ag = new int[n], pu = new int[n];
        char[] ki = new char[n];
        int[][] by = new int[2][11];
        for (int i = 0; i < n; i++) {
            String name = SHACKLE.nodeName(i);
            ki[i] = name.charAt(0);
            ho[i] = name.length() > 1 && Character.isDigit(name.charAt(1)) && ki[i] != 'h' ? name.charAt(1) - '1' : -1;
            int at = name.indexOf('@');
            if (at < 0) continue;
            String[] r = name.substring(at + 1).split("\\.");
            fo[i] = Integer.parseInt(r[0]);
            ag[i] = Integer.parseInt(r[1]);
            pu[i] = r.length > 2 ? Integer.parseInt(r[2]) : 0;
            if (ki[i] == 's' || ki[i] == 'k') by[ho[i]][fo[i]] = i;
        }
        form = fo;
        ageRank = ag;
        pulse = pu;
        kind = ki;
        segByForm = by;
        hoop = ho;
        return true;
    }

    /** Which texture a node shows at {@code age}: 0 molten, 1 fresh, 2 ochre, 3 black-brown. */
    private static int stateOf(int i, double age) {
        int h = Math.max(0, hoop[i]);
        if (age < 30 + FORM_OFF[h] + form[i] * SEG_STEP + COOL) return 0;
        double a = AGE_OFF[h] + ageRank[i] * 30;
        return age < 1000 + a ? 1 : age < 2000 + a ? 2 : 3;
    }

    // ------------------------------------------------------------------ placing

    /** Band {@code h}'s frame; {@code eye} is subtracted (pass zero for world space). */
    private static Matrix4f frame(Shackle s, int h, Vec3 eye) {
        Vector3f f = new Vector3f((float) s.out.x, 0, (float) s.out.z), up = new Vector3f(0, 1, 0);
        // the exported mesh is Blockbench's, whose x runs the other way: sideways is f × up so faces keep their winding
        Vector3f r = new Vector3f(f).cross(up);
        Quaternionf tilt = new Quaternionf().rotateAxis((float) Math.toRadians(TILT[h][0]), r)
                .premul(new Quaternionf().rotateAxis((float) Math.toRadians(TILT[h][1]), f));
        tilt.transform(up);
        tilt.transform(f);
        tilt.transform(r);
        float u = s.unit();
        Vector3f o = new Vector3f((float) (s.feet.x - eye.x), (float) (s.feet.y + s.height * HOOP_Y[h] - eye.y), (float) (s.feet.z - eye.z))
                .sub(new Vector3f(up).mul(h * LIFT * u));
        return FxMesh.frame(o, r, up, f, u);
    }

    private static Vec3 point(Shackle s, int node, double age) {
        Matrix4f[] pose = SHACKLE.pose("life", (float) (age / 1000));
        Vector3f p = pose == null ? new Vector3f() : SHACKLE.origin(frame(s, Math.max(0, hoop[node]), Vec3.ZERO), pose, node);
        return new Vec3(p.x, p.y, p.z);
    }

    /** Where the forming ember is on band {@code h}, or null when it isn't running. */
    private static Vec3 lead(Shackle s, int h, double age) {
        double t = (age - 30 - FORM_OFF[h]) / SEG_STEP;
        if (t < 0 || t > 10) return null;
        int j = (int) Math.floor(t);
        Vec3 a = point(s, segByForm[h][Math.min(10, j)], age), b = point(s, segByForm[h][Math.min(10, j + 1)], age);
        return a.lerp(b, t - j);
    }

    private static Vec3 outward(Shackle s, Vec3 p, double up) {
        Vec3 d = new Vec3(p.x - s.feet.x, 0, p.z - s.feet.z);
        d = d.lengthSqr() < 1e-6 ? s.out : d.normalize();
        return d.add(0, up, 0);
    }

    // ------------------------------------------------------------------ life

    private static void tick(ClientLevel level, double now, float partial) {
        SHACKLES.removeIf(s -> s.age(now) > END);
        PUFFS.removeIf(p -> now - p.born > RustArt.PUFF_MS[RustArt.PUFF_MS.length - 1]);
        if (SHACKLES.isEmpty() || !nodes()) return;
        for (Shackle s : SHACKLES) {
            Entity e = level.getEntity(s.target);
            if (e != null && e.isAlive()) {
                if (Double.isNaN(s.dead)) s.follow(e, partial);
            } else if (Double.isNaN(s.dead)) {
                s.dead = now;
            }
            double age = s.age(now);
            if (age < 0) continue;
            for (int h = 0; h < 2; h++) {
                // forming: a spark off each new segment, a light tap every third, the lock clicking shut on the knot
                for (int j = 0; j <= 10; j++) {
                    final int hh = h, jj = j;
                    double t = 30 + FORM_OFF[h] + j * SEG_STEP;
                    event(s, h * 11 + j, age >= t && age < t + 300, () -> formed(level, s, hh, jj, now, t));
                }
                // the knot cracks at the break: its last ember, a puff of rust
                final int hh = h;
                event(s, 30 + h, age >= BREAK + FORM_OFF[h] / 2 + 60, () -> {
                    Vec3 k = point(s, segByForm[hh][10], BREAK);
                    RustFlakeFx.light(k, now, 220, 0.24f, 0.7f);
                    PUFFS.add(new Puff(k, now, hh == 1, 0.6f));
                });
            }
            for (int p = 1; p <= 2; p++) {
                final int pp = p;
                event(s, 33 + p, age >= p * 1000 && age < p * 1000 + 400, () -> pulse(level, s, pp, now));
            }
            event(s, 36, age >= BREAK + 60, () -> {
                Vec3 c = s.feet.add(0, s.height * 0.5, 0);
                level.playLocalSound(c.x, c.y, c.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.5f, 0.8f, false);
                level.playLocalSound(c.x, c.y, c.z, SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 0.45f, 1.2f, false);
            });
            for (int i = 0; i < kind.length; i++) {
                if (hoop[i] < 0) continue;
                int h = hoop[i];
                final int ii = i;
                if (kind[i] == 'f' && pulse[i] > 0) {
                    double t = pulse[i] * 1000 + AGE_OFF[h] + 60 + ageRank[i] * 10;
                    event(s, 40 + i, age >= t && age < t + 400, () -> shed(s, ii, t, now));
                } else if (kind[i] == 's') {
                    double t = BREAK + 80 + FORM_OFF[h] / 2 + ageRank[i] * 30 + 50;
                    event(s, 40 + i, age >= t, () -> burst(s, ii, Math.min(t, BREAK + 380), now));
                }
            }
        }
    }

    private static void event(Shackle s, int bit, boolean due, Runnable r) {
        if (!due || s.done.get(bit)) return;
        s.done.set(bit);
        r.run();
    }

    private static void formed(ClientLevel level, Shackle s, int h, int j, double now, double t) {
        Vec3 p = point(s, segByForm[h][j], t + 40);
        if (j == 10) {
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.35f, h == 0 ? 1.5f : 1.3f, false);
            RustFlakeFx.light(p, now, 180, 0.3f, 0.85f);
            return;
        }
        RustFlakeFx.spark(p, outward(s, p, 0.6).scale(0.9), s.floor, j + h * 3, now);
        if (j % 3 == 0) level.playLocalSound(p.x, p.y, p.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.14f, 1.6f + j * 0.03f, false);
    }

    /** A pulse: both bands squeeze; the knots glow, weaker the second time; an iron creak. */
    private static void pulse(ClientLevel level, Shackle s, int p, double now) {
        for (int h = 0; h < 2; h++) {
            Vec3 k = point(s, segByForm[h][10], p * 1000 + 80);
            RustFlakeFx.light(k, now + h * 40, 160, 0.2f, p == 1 ? 0.55f : 0.35f);
        }
        Vec3 c = s.feet.add(0, s.height * 0.55, 0);
        level.playLocalSound(c.x, c.y, c.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.25f, 0.55f, false);
        level.playLocalSound(c.x, c.y, c.z, SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.3f, 0.7f, false);
    }

    /** A scale lets go of its band: a 3D scale of the band's colour by then flutters down, with a pinch of rust dust. */
    private static void shed(Shackle s, int node, double t, double now) {
        Vec3 p = point(s, node, t);
        RustFlakeFx.flake(p, outward(s, p, 0.5).scale(0.7), node, stateOf(node, t), s.floor, node, now);
        PUFFS.add(new Puff(p, now, (node & 1) == 0, 0.5f));
    }

    /** A segment bursts off: one or two lumps of rusted band, bouncing on the ground. */
    private static void burst(Shackle s, int node, double t, double now) {
        Vec3 p = point(s, node, t);
        Vec3 v = outward(s, p, 1.0).scale(1.1);
        RustFlakeFx.chunk(p, v, node, 3, s.floor, node, now);
        if (node % 2 == 0) RustFlakeFx.flake(p, v.scale(0.6).add(0, 0.3, 0), node + 1, 3, s.floor, node + 1, now + 20);
    }

    // ------------------------------------------------------------------ the charge, on the held sword

    private static final double SPECK_STEP = 30, SPECK_HOLD = 450, SPECK_OUT = 600;
    /** Specks that shed a scale as they light: {speck, scale shape}. */
    private static final int[][] SPECK_FLAKES = {{0, 3}, {2, 0}, {4, 1}};

    /**
     * The charge: rust specks on the blade light up from the guard to the tip, dark brown → orange → bright, each with a
     * small ember glow, stay lit through the strike and go dark again; three of them shed a scale that lifts off the
     * blade and drifts. {@code item} maps the sprite's model space (±0.5, 48 texels a side) into {@code m}'s space;
     * {@code ageMs} is the time since the skill started.
     */
    public static void charge(MultiBufferSource buffers, Matrix4f m, Matrix4f item, double ageMs) {
        if (ageMs < 0 || ageMs > SPECK_OUT) return;
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        float t = 1 / 48f, zf = 1 / 32f + 0.002f;
        List<Vector3f> lit = new ArrayList<>();
        for (int k = 0; k < RustArt.SPECKS.length; k++) {
            double a = ageMs - k * SPECK_STEP;
            if (a < 0) continue;
            int step = ageMs >= SPECK_OUT - 80 ? 0 : ageMs >= SPECK_HOLD ? 1 : a < 40 ? 0 : a < 80 ? 1 : 2;
            int x0 = RustArt.SPECKS[k][0], y0 = RustArt.SPECKS[k][1];
            for (int r = 0; r < RustArt.SPECK.length; r++) {
                for (int c = 0; c < RustArt.SPECK[r].length(); c++) {
                    int role = Math.min(RustArt.SPECK_KEYS.indexOf(RustArt.SPECK[r].charAt(c)), step);
                    int argb = RustArt.SPECK_COL[role];
                    float x = (x0 + c) * t - 0.5f, y = 0.5f - (y0 + r) * t;
                    for (float z : new float[] {zf, -zf}) {
                        Vector3f[] v = {item.transformPosition(x, y - t, z, new Vector3f()), item.transformPosition(x + t, y - t, z, new Vector3f()),
                                item.transformPosition(x + t, y, z, new Vector3f()), item.transformPosition(x, y, z, new Vector3f())};
                        for (Vector3f p : z > 0 ? v : new Vector3f[] {v[3], v[2], v[1], v[0]})
                            PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, 255).endVertex();
                    }
                }
            }
            if (step == 2) lit.add(item.transformPosition(x0 * t + t - 0.5f, 0.5f - y0 * t - t, 0, new Vector3f()));
        }
        // scales lifting off the blade: up and a little towards the eye, turning slowly, shrinking away
        Vector3f o = item.transformPosition(0, 0, 0, new Vector3f());
        float px = item.transformPosition(t, 0, 0, new Vector3f()).sub(o).length();
        for (int[] sf : SPECK_FLAKES) {
            double a = ageMs - sf[0] * SPECK_STEP - 80;
            if (a < 0 || a > 460) continue;
            float f = (float) (a / 460);
            int x0 = RustArt.SPECKS[sf[0]][0], y0 = RustArt.SPECKS[sf[0]][1];
            Vector3f p = item.transformPosition(x0 * t + t - 0.5f, 0.5f - y0 * t - t, zf, new Vector3f())
                    .add(0, px * (2 + 9 * f - 6 * f * f), px * 2 * f);
            Quaternionf q = new Quaternionf().rotateY(0.6f + sf[1]).rotateX(f * 2.2f + sf[1] * 0.7f);
            RustFlakeFx.drawFlake(out, m, p, q, sf[1], 1, px * (f > 0.75f ? (1 - f) * 4 : 1));
        }
        InfinityFx.end(buffers, WeaponEffectRenderTypes.PROJECTILE_BODY);
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, 1, 0);
        for (Vector3f p : lit) {
            p.mul(1 - 0.04f / Math.max(0.2f, p.length()));
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, p, right, up, 0.035f, 0, RustFlakeFx.EMBER, 0.45f);
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        tick(level, now, partial);
        if (SHACKLES.isEmpty() && PUFFS.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        if (!SHACKLES.isEmpty() && nodes()) {
            for (Shackle s : SHACKLES) {
                double age = s.age(now);
                if (age < 0 || age > LIFE) continue;
                Matrix4f[] p = SHACKLE.pose("life", (float) (age / 1000));
                if (p == null) continue;
                for (int h = 0; h < 2; h++) {
                    Matrix4f frame = frame(s, h, eye);
                    final int hh = h;
                    for (int k = 0; k < 4; k++) {
                        final int kk = k;
                        SHACKLE.draw(buffers, k, m, frame, p, i -> hoop[i] == hh && stateOf(i, age) == kk, 0xFFFFFF, 255);
                    }
                }
            }
            // the light layer: the ember running round as each band forms
            VertexConsumer glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            for (Shackle s : SHACKLES) {
                double age = s.age(now);
                for (int h = 0; h < 2; h++) {
                    Vec3 l = lead(s, h, age);
                    if (l == null) continue;
                    Vector3f c = new Vector3f((float) (l.x - eye.x), (float) (l.y - eye.y), (float) (l.z - eye.z));
                    c.mul(1 - 0.1f / Math.max(0.5f, c.length()));
                    SoftFx.billboard(glow, m, c, right, up, 0.16f, 0, RustFlakeFx.EMBER, 0.75f);
                    SoftFx.billboard(glow, m, c, right, up, 0.06f, 0, RustFlakeFx.EMBER_CORE, 0.7f);
                }
            }
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
        // boards: rust dust facing the camera, the stain flat on the ground
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE);
        float U = 1 / 16f;
        for (Puff p : PUFFS) {
            double age = now - p.born;
            if (age < 0) continue;
            int f = 0;
            while (f < RustArt.PUFF.length - 1 && age >= RustArt.PUFF_MS[f + 1]) f++;
            String[] g = RustArt.PUFF[f];
            float u = U * p.scale;
            Vector3f c = new Vector3f((float) (p.at.x - eye.x), (float) (p.at.y - eye.y), (float) (p.at.z - eye.z));
            for (int r = 0; r < g.length; r++) {
                for (int k = 0; k < g[r].length(); k++) {
                    int role = RustArt.PUFF_KEYS.indexOf(g[r].charAt(k));
                    if (role < 0) continue;
                    float x = (k - g[r].length() / 2f + 0.5f) * u * (p.mirror ? -1 : 1), y = (g.length / 2f - r - 0.5f) * u;
                    Vector3f at = new Vector3f(c).add(new Vector3f(right).mul(x)).add(new Vector3f(up).mul(y));
                    quad(out, m, at, right, up, u / 2, RustArt.PUFF_COL[role]);
                }
            }
        }
        for (Shackle s : SHACKLES) {
            double age = s.age(now);
            if (age < STAIN_FROM) continue;
            int cut = age < LIFE ? 0 : (int) ((age - LIFE) / RustArt.STAIN_MS * 10);
            String[] g = RustArt.STAIN;
            Vector3f across = new Vector3f((float) -s.out.z, 0, (float) s.out.x), along = new Vector3f((float) s.out.x, 0, (float) s.out.z);
            Vector3f c = new Vector3f((float) (s.feet.x - eye.x), (float) (s.floor + 0.06 - eye.y), (float) (s.feet.z - eye.z));
            for (int r = 0; r < g.length; r++) {
                for (int k = 0; k < g[r].length(); k++) {
                    int role = RustArt.STAIN_KEYS.indexOf(g[r].charAt(k));
                    if (role < 0 || RustArt.STAIN_ORDER[r].charAt(k) - '0' <= cut) continue;
                    Vector3f at = new Vector3f(c).add(new Vector3f(across).mul((k - g[r].length() / 2f + 0.5f) * U * 1.4f))
                            .add(new Vector3f(along).mul((r - g.length / 2f + 0.5f) * U * 1.4f));
                    quad(out, m, at, across, along, U * 0.7f, RustArt.STAIN_COL[role]);
                }
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.IMPACT_EDGE);
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float h, int argb) {
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float rx = right.x * h, ry = right.y * h, rz = right.z * h, ux = up.x * h, uy = up.y * h, uz = up.z * h;
        PortVertex.of(out).addVertex(m, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz).setColor(r, g, b, a).endVertex();
    }
}
