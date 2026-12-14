package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.client.weapon.firstperson.RustySwordHands;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The rusty sword's flying bits, all 3D and all its own: rust scales (thin plates, some with a lip curled back), lumps
 * of rusted iron band broken off the shackle, a chip of steel, and sparks where iron meets iron. Every shape, colour
 * and throw is hand-typed below. Scales flutter down slowly and turn over at most a few times (fast spins glint on and
 * off and read as flicker), bounce once, settle flat and shrink away. The light layer is small soft ember dots.
 */
public final class RustFlakeFx {
    static final float P = 1 / 16f;
    /** Rust by age, dark to light: 0 molten, 1 fresh, 2 ochre, 3 black-brown (the shackle's own ramps). */
    static final int[][] RUST = {
            {0x2A0C08, 0x4E1608, 0x7A2208, 0xA8360C, 0xD05414, 0xEC7C22, 0xF8A640, 0xFFD27A},
            {0x24120F, 0x3D1B13, 0x5C2716, 0x7E3618, 0xA2491B, 0xC26323, 0xD98336, 0xEAA758},
            {0x261611, 0x3F2416, 0x5C331B, 0x7A4520, 0x965A27, 0xAD7132, 0xC18A42, 0xD3A65A},
            {0x170E0C, 0x251511, 0x361D15, 0x482518, 0x5B2F1C, 0x6F3B22, 0x85502E, 0x9C6A40}};
    /** Iron, letters a–f: cold grey-violet, or burnt red while molten. */
    static final int[][] IRON = {{0x3A0E08, 0x5A1A0C, 0x7E2A10, 0xA43E14, 0xC85A1C, 0xE07A2A},
            {0x1C1820, 0x2C2730, 0x403A44, 0x57515A, 0x737076, 0x8F8D92}};
    static final int EMBER = 0xF07A2A, EMBER_CORE = 0xFFD27A;

    /** Scales: the plate (digits = rust, '.' = hole) and a lip row bent back along its top edge, or none. */
    private static final String[][] FLAKE = {{"787", "565"}, {".7", "76", "54"}, {"78.", "676", "455"}, {"78", "56"}};
    private static final String[] LIP = {"878", null, "87.", null};
    /** Lumps of band (two texels deep): iron with a rust patch, as the band's own faces. */
    private static final String[][] CHUNK = {{"fe7", "dc5"}, {"ef", "cd"}, {"7fe", "5dc", "4cb"}};
    private static final String[] STEEL = {"fe", "ed"};

    // throws: {along the cut, up, towards the camera, shape}
    private static final float[][] HIT_FLAKES = {{0.7f, 0.9f, 0.3f, 0}, {0.3f, 1.3f, 0.5f, 2}, {1.1f, 0.6f, 0.2f, 1}};
    /** Their ages: the blade's rust is mixed, so not every scale is bright. */
    private static final int[] HIT_STATES = {1, 3, 2}, STRIKE_STATES = {1, 2, 1, 3, 2};
    private static final float[][] HIT_SPARKS = {{1.6f, 1.2f, 0.6f}, {2.2f, 0.5f, 0.2f}, {1.0f, 1.8f, 0.9f}, {2.6f, 0.9f, -0.2f},
            {1.3f, 0.2f, 1.0f}};
    private static final float[][] STRIKE_FLAKES = {{0.9f, 1.0f, 0.4f, 0}, {1.4f, 0.6f, 0.2f, 2}, {0.5f, 1.5f, 0.6f, 1},
            {1.8f, 1.1f, -0.1f, 3}, {1.1f, 0.3f, 0.8f, 0}};
    private static final float[][] STRIKE_SPARKS = {{2.4f, 1.0f, 0.5f}, {1.8f, 1.9f, 0.3f}, {3.0f, 0.4f, 0.1f}, {1.2f, 1.4f, 1.0f},
            {2.1f, 0.2f, -0.3f}};
    /** Off the blade as a cut ends, in view space {right, up, forward, shape}: hack, drag, rising cut, the strike. */
    private static final float[][][] SWING = {
            {{-0.6f, 0.3f, 0.4f, 0}, {-0.3f, 0.6f, 0.2f, 3}},
            {{0.7f, 0.2f, 0.3f, 1}, {0.5f, 0.5f, 0.1f, 3}},
            {{0.5f, 1.0f, 0.3f, 0}, {0.2f, 1.3f, 0.1f, 2}, {0.8f, 0.7f, 0.4f, 3}, {0.4f, 0.9f, -0.1f, 1}},
            {{-0.9f, 0.4f, 0.5f, 0}, {-0.6f, 0.8f, 0.3f, 2}, {-1.2f, 0.2f, 0.2f, 1}, {-0.4f, 0.6f, 0.6f, 3}}};
    /** Tumble axes, taken in turn. */
    private static final float[][] AXES = {{0.3f, 1, 0.2f}, {1, 0.2f, 0.4f}, {0.5f, 0.4f, 1}, {0.8f, 1, 0.1f}, {0.2f, 0.5f, 1}};

    private enum Kind { FLAKE, CHUNK, STEEL, SPARK }

    private static final class Bit {
        final Kind kind;
        final int shape, state;
        final Vector3f p, v, axis;
        final Quaternionf q = new Quaternionf();
        final double born, life;
        final float floor;
        float spin, size = 1;
        double last;
        boolean bounced, resting, gone;

        Bit(Kind kind, int shape, int state, Vec3 at, Vec3 v, double born, double life, float floor, int i) {
            this.kind = kind;
            this.shape = shape;
            this.state = state;
            this.p = new Vector3f((float) at.x, (float) at.y, (float) at.z);
            this.v = new Vector3f((float) v.x, (float) v.y, (float) v.z);
            float[] a = AXES[Math.floorMod(i, AXES.length)];
            this.axis = new Vector3f(a[0], a[1], a[2]).normalize();
            this.q.rotateAxis(i * 1.3f, axis);
            this.spin = kind == Kind.FLAKE ? 3.2f + (i % 3) * 1.1f : kind == Kind.SPARK ? 0 : 6f + (i % 3) * 1.5f;
            this.born = born;
            this.last = born;
            this.life = life;
            this.floor = floor;
        }
    }

    private record Light(Vec3 at, double born, double life, float size, float alpha) {}

    private static final List<Bit> BITS = new ArrayList<>();
    private static final List<Light> LIGHTS = new ArrayList<>();
    private static final List<double[]> PENDING = new ArrayList<>();

    private RustFlakeFx() {}

    public static void clear() {
        BITS.clear();
        LIGHTS.clear();
        PENDING.clear();
    }

    // ------------------------------------------------------------------ spawning

    private static void add(Bit b) {
        if (BITS.size() > 260) com.stardew.craft.port.PortJava.removeFirst(BITS);
        BITS.add(b);
    }

    private static Vec3 mix(Vector3f a, float x, Vector3f b, float y, Vector3f c, float z) {
        return new Vec3(a.x * x + b.x * y + c.x * z, a.y * x + b.y * y + c.y * z, a.z * x + b.z * y + c.z * z);
    }

    /** A blade hit: two scales (three on a crit) and three sparks (five); a crit also knocks off a steel chip and glows. */
    public static void hit(Vec3 at, Vector3f cut, Vector3f toCam, boolean crit, float floor, double now) {
        Vector3f up = new Vector3f(0, 1, 0);
        for (int i = 0; i < (crit ? 3 : 2); i++) {
            float[] f = HIT_FLAKES[i];
            add(new Bit(Kind.FLAKE, (int) f[3], HIT_STATES[i], at, mix(cut, f[0], up, f[1], toCam, f[2]), now + 15 * i, 1100 + 120 * i, floor, i));
        }
        for (int i = 0; i < (crit ? 5 : 3); i++) {
            float[] s = HIT_SPARKS[i];
            add(new Bit(Kind.SPARK, 0, 0, at, mix(cut, s[0], up, s[1], toCam, s[2]), now + 8 * i, 200 + 30 * (i % 3), floor, i));
        }
        if (crit) {
            add(new Bit(Kind.STEEL, 0, 1, at, mix(cut, 2.0f, up, 1.2f, toCam, 0.3f), now, 1200, floor, 4));
            LIGHTS.add(new Light(at, now, 140, 0.22f, 0.55f));
        }
    }

    /** The tetanus strike's contact: five scales and a steel chip along the cut, five sparks, an ember in the wound. */
    public static void strike(Vec3 at, Vector3f cut, Vector3f toCam, float floor, double now) {
        Vector3f up = new Vector3f(0, 1, 0);
        for (int i = 0; i < STRIKE_FLAKES.length; i++) {
            float[] f = STRIKE_FLAKES[i];
            add(new Bit(Kind.FLAKE, (int) f[3], STRIKE_STATES[i], at, mix(cut, f[0], up, f[1], toCam, f[2]), now + 12 * i, 1200 + 90 * i, floor, i + 1));
        }
        for (int i = 0; i < STRIKE_SPARKS.length; i++) {
            float[] s = STRIKE_SPARKS[i];
            add(new Bit(Kind.SPARK, 0, 0, at, mix(cut, s[0], up, s[1], toCam, s[2]), now + 6 * i, 230 + 30 * (i % 3), floor, i));
        }
        add(new Bit(Kind.STEEL, 0, 1, at, mix(cut, 2.4f, up, 1.4f, toCam, 0.2f), now, 1300, floor, 3));
        LIGHTS.add(new Light(at, now, 200, 0.3f, 0.75f));
    }

    public static void flake(Vec3 at, Vec3 v, int shape, int state, float floor, int i, double when) {
        add(new Bit(Kind.FLAKE, Math.floorMod(shape, FLAKE.length), state, at, v, when, 1200 + 100 * (i % 3), floor, i));
    }

    public static void chunk(Vec3 at, Vec3 v, int shape, int state, float floor, int i, double when) {
        add(new Bit(Kind.CHUNK, Math.floorMod(shape, CHUNK.length), state, at, v, when, 1100 + 120 * (i % 3), floor, i));
    }

    public static void spark(Vec3 at, Vec3 v, float floor, int i, double when) {
        add(new Bit(Kind.SPARK, 0, 0, at, v, when, 150 + 20 * (i % 3), floor, i));
    }

    public static void light(Vec3 at, double when, double life, float size, float alpha) {
        LIGHTS.add(new Light(at, when, life, size, alpha));
    }

    /** A cut of the held sword ends at {@code when}: kit 0–2 the three cuts, 3 the strike. Thrown from the drawn tip. */
    public static void swing(int kit, double when) {
        PENDING.add(new double[] {kit, when});
    }

    private static void release(Camera camera, double now) {
        if (PENDING.isEmpty()) return;
        var mc = Minecraft.getInstance();
        for (var it = PENDING.iterator(); it.hasNext();) {
            double[] s = it.next();
            if (now < s[1]) continue;
            it.remove();
            if (now - s[1] > 200 || mc.player == null) continue;
            Vector3f tip = RustySwordHands.tipView(now);
            if (tip == null) continue;
            Vector3f r = new Vector3f(camera.getLeftVector()).negate(), u = new Vector3f(camera.getUpVector()),
                    f = new Vector3f(camera.getLookVector());
            Vec3 cam = camera.getPosition();
            Vec3 ray = new Vec3(r.x * tip.x + u.x * tip.y - f.x * tip.z, r.y * tip.x + u.y * tip.y - f.y * tip.z,
                    r.z * tip.x + u.z * tip.y - f.z * tip.z);
            // the drawn tip sits a hand's length from the eye; thrown from there a 3-texel scale fills a corner of the
            // screen, so it leaves along the same line of sight at least 2 blocks out
            Vec3 at = cam.add(ray.normalize().scale(Math.max(2.0, ray.length())));
            float[][] kit = SWING[(int) s[0]];
            for (int i = 0; i < kit.length; i++) {
                float[] k = kit[i];
                // specks off the edge, smaller than the shackle's scales: they fly close to the eye
                Bit b = new Bit(Kind.FLAKE, (int) k[3], 1 + i % 3, at, mix(r, k[0], u, k[1], f, k[2]), now + 25 * i, 1100 + 100 * i,
                        (float) mc.player.getY(), i + (int) s[0]);
                b.size = 0.6f;
                add(b);
            }
        }
    }

    // ------------------------------------------------------------------ motion

    private static void step(Bit b, double now) {
        if (now < b.born) return;
        float dt = (float) Math.min(0.05, Math.max(0, now - Math.max(b.last, b.born)) / 1000);
        b.last = now;
        if (dt <= 0) return;
        if (b.resting) {
            b.q.slerp(flat(b.q), Math.min(1, dt * 12));
            return;
        }
        float drag = switch (b.kind) { case FLAKE -> 2.8f; case SPARK -> 3f; default -> 1.0f; };
        float g = switch (b.kind) { case FLAKE -> 7f; case SPARK -> 6f; default -> 18f; };
        b.v.add(-b.v.x * drag * dt, (-b.v.y * drag - g) * dt, -b.v.z * drag * dt);
        b.p.add(b.v.x * dt, b.v.y * dt, b.v.z * dt);
        b.q.rotateAxis(b.spin * dt, b.axis);
        float bottom = b.floor + (b.kind == Kind.CHUNK ? P : P * 0.5f);
        if (b.p.y > bottom || b.v.y > 0) return;
        b.p.y = bottom;
        if (b.kind == Kind.SPARK) {
            b.gone = true;
        } else if (!b.bounced && b.v.y < -0.8f) {
            b.bounced = true;
            b.v.set(b.v.x * 0.5f, -b.v.y * 0.3f, b.v.z * 0.5f);
            b.spin *= 0.5f;
        } else {
            b.resting = true;
            b.v.zero();
        }
    }

    /** {@code q} turned the least way so the plate lies flat on the ground. */
    private static Quaternionf flat(Quaternionf q) {
        Vector3f n = q.transform(new Vector3f(0, 0, 1));
        Vector3f to = new Vector3f(0, n.y >= 0 ? 1 : -1, 0);
        return new Quaternionf().rotationTo(n, to).mul(q);
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        release(camera, now);
        BITS.removeIf(b -> b.gone || now - b.born > b.life);
        LIGHTS.removeIf(l -> now - l.born > l.life);
        if (BITS.isEmpty() && LIGHTS.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Bit b : BITS) {
            step(b, now);
            double age = now - b.born;
            if (age < 0) continue;
            Vector3f c = new Vector3f(b.p).sub((float) eye.x, (float) eye.y, (float) eye.z);
            float s = (age > b.life - 160 ? (float) Math.max(0, (b.life - age) / 160) : 1) * b.size;
            switch (b.kind) {
                case FLAKE -> drawFlake(out, m, c, b.q, b.shape, b.state, P * s);
                case CHUNK -> grid(out, m, c, b.q, CHUNK[b.shape], b.state, P * s, 2);
                case STEEL -> grid(out, m, c, b.q, STEEL, 1, P * s, 1);
                case SPARK -> {
                    float f = (float) (age / b.life);
                    Vector3f d = b.v.lengthSquared() < 1e-6 ? new Vector3f(0, -1, 0) : new Vector3f(b.v).normalize();
                    Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 0, 1), d);
                    box(out, m, c, q, P * 0.3f, P * 0.3f, P * (0.9f + 0.6f * Math.min(1, b.v.length() / 3)),
                            SoftFx.ramp(f, 0xFFF4C8, 0xFFB050, 0xE0601C, 0x7A2810));
                }
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        // the light layer: ember dots on young sparks, and the brief embers left by hits and the shackle
        VertexConsumer glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        for (Bit b : BITS) {
            double age = now - b.born;
            if (b.kind != Kind.SPARK || age < 0 || age > b.life * 0.7) continue;
            Vector3f c = new Vector3f(b.p).sub((float) eye.x, (float) eye.y, (float) eye.z);
            SoftFx.billboard(glow, m, c, right, up, 0.045f, 0, EMBER, 0.5f * (1 - (float) (age / (b.life * 0.7))));
        }
        for (Light l : LIGHTS) {
            double age = now - l.born;
            if (age < 0) continue;
            float k = 1 - (float) (age / l.life);
            k *= k;
            Vector3f c = new Vector3f((float) (l.at.x - eye.x), (float) (l.at.y - eye.y), (float) (l.at.z - eye.z));
            c.mul(1 - 0.12f / Math.max(0.5f, c.length()));
            SoftFx.billboard(glow, m, c, right, up, l.size, 0, EMBER, l.alpha * k);
            SoftFx.billboard(glow, m, c, right, up, l.size * 0.4f, 0, EMBER_CORE, l.alpha * k * 0.8f);
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    /** A rust scale at {@code c} turned {@code q}, one texel {@code px} big: the plate and its curled lip. */
    public static void drawFlake(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, int shape, int state, float px) {
        String[] g = FLAKE[shape];
        grid(out, m, c, q, g, state, px, 1);
        String lip = LIP[shape];
        if (lip == null) return;
        // the lip hinges on the plate's top edge and leans back 55°
        Quaternionf ql = new Quaternionf(q).rotateX((float) Math.toRadians(-55));
        Vector3f hinge = q.transform(new Vector3f(0, g.length / 2f * px, 0));
        Vector3f lc = ql.transform(new Vector3f(0, px * 0.5f, 0)).add(hinge).add(c);
        grid(out, m, lc, ql, new String[] {lip}, state, px, 1);
    }

    /** One voxel per texel of {@code g}, {@code depth} texels thick, centred on {@code c}. */
    private static void grid(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, String[] g, int state, float px, int depth) {
        if (px <= 0) return;
        for (int r = 0; r < g.length; r++) {
            for (int k = 0; k < g[r].length(); k++) {
                char ch = g[r].charAt(k);
                if (ch == '.') continue;
                int rgb = Character.isDigit(ch) ? RUST[state][ch - '1'] : IRON[state == 0 ? 0 : 1][ch - 'a'];
                Vector3f o = q.transform(new Vector3f((k - (g[r].length() - 1) / 2f) * px, ((g.length - 1) / 2f - r) * px, 0)).add(c);
                box(out, m, o, q, px / 2, px / 2, px * depth / 2, rgb);
            }
        }
    }

    /** A box turned {@code q}, shaded by where each face points: up full, sideways 75 %, down half. */
    private static void box(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float hx, float hy, float hz, int rgb) {
        Vector3f[] v = new Vector3f[8];
        for (int i = 0; i < 8; i++)
            v[i] = q.transform(new Vector3f((i & 1) == 0 ? -hx : hx, (i & 2) == 0 ? -hy : hy, (i & 4) == 0 ? -hz : hz)).add(c);
        int[][] faces = {{2, 3, 7, 6}, {0, 4, 5, 1}, {0, 1, 3, 2}, {4, 6, 7, 5}, {1, 5, 7, 3}, {0, 2, 6, 4}};
        float[][] normals = {{0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}};
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        Vector3f n = new Vector3f();
        for (int f = 0; f < 6; f++) {
            q.transform(n.set(normals[f][0], normals[f][1], normals[f][2]));
            float shade = 0.75f + 0.25f * n.y;
            int cr = Math.round(r * shade), cg = Math.round(g * shade), cb = Math.round(b * shade);
            for (int k : faces[f]) PortVertex.of(out).addVertex(m, v[k].x, v[k].y, v[k].z).setColor(cr, cg, cb, 255).endVertex();
        }
    }
}
