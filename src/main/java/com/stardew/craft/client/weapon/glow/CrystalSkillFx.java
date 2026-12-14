package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The crystal dagger's layers and its stab, drawn in the world. One motif: crystal that grows a
 * layer with every hit and breaks when it is full.
 *
 * <p><b>Layers.</b> The server tells only the wielder how many layers the blade holds. In first
 * person they are facets on the blade ({@code CrystalDaggerHands}); seen from outside, the same
 * count of small crystals ({@code crystal_shard}) turns round the dagger hand, each one popping into
 * being with a chime when it forms. At four they flicker, ready.
 *
 * <p><b>Burst.</b> When four layers break on a hit, six shards burst out of the target, tumble,
 * fall and shrink away, throwing bright chips as they go; the crystals round the hand go with them.
 *
 * <p><b>Stab.</b> The server moves the wielder to the target before the stab: a thin line of glints
 * runs from where they were to where they land, and two little crystals are left standing at the
 * start, crumbling.
 */
public final class CrystalSkillFx {
    private static final FxMesh SHARD = new FxMesh("crystal_shard");
    private static final int WHITE = 0xF6FFFE, PALE = 0xD8FBF8, CYAN = 0x9CF3EE, SKY = 0x7CCCE0, BLUE = 0x78A4BC, TEAL = 0x4E707C,
            LIGHT = 0x7CCCE0;
    private static final float PX = 1 / 16f;
    private static final int[] CHIP = {WHITE, PALE, CYAN, BLUE}, GLINT = {WHITE, CYAN, SKY};

    private record Mote(Vec3 at, Vec3 v, double born, double life, double g, float size, int[] ramp) {
        Vec3 pos(double now) {
            double s = (now - born) / 1000;
            return at.add(v.x * s, v.y * s - 0.5 * g * s * s, v.z * s);
        }
    }

    /** A shard thrown out of a burst: where from, its velocity, its spin axis. */
    private record Flier(Vec3 at, Vec3 v, Vector3f axis, double born, double life, float size) {}

    /** A stab's path: the caster, where they stood, and crystals left there. */
    private static final class Stab {
        final int caster;
        final Vec3 from;
        final double start;
        Vec3 to;

        Stab(int caster, Vec3 from, double start) {
            this.caster = caster;
            this.from = from;
            this.start = start;
        }
    }

    private static final List<Mote> MOTES = new ArrayList<>();
    private static final List<Flier> FLIERS = new ArrayList<>();
    private static final List<Stab> STABS = new ArrayList<>();
    private static int layers;
    private static final double[] GAINED = new double[4];
    private static double burstAt = -1e9;
    private static long seed = 71;

    private CrystalSkillFx() {}

    public static void clear() {
        MOTES.clear();
        FLIERS.clear();
        STABS.clear();
        layers = 0;
        burstAt = -1e9;
    }

    private static double rnd() {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (seed >>> 11) * 0x1.0p-53;
    }

    /** How many layers the local blade holds now. */
    public static int layers() {
        return layers;
    }

    /** When layer {@code i} (0..3) formed. */
    public static double gained(int i) {
        return GAINED[Math.max(0, Math.min(3, i))];
    }

    /** When the layers last broke. */
    public static double burstAt() {
        return burstAt;
    }

    // ---------------------------------------------------------------- events

    /** The local blade's layer count, as the server last set it (synced every frame). */
    public static void layers(ClientLevel level, int stacks, double now) {
        stacks = Math.max(0, Math.min(4, stacks));
        for (int i = layers; i < stacks; i++) GAINED[i] = now;
        // The chime is the layer packet's own
        layers = stacks;
    }

    /** The local blade's layers broke on a hit. */
    public static void burst(double now) {
        burstAt = now;
        layers = 0;
    }

    /** The burst landed on a target at {@code at}. */
    public static void burstAt(ClientLevel level, Vec3 at, double now) {
        // Thrown away from the eye, never into it
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double away = Math.atan2(at.z - eye.z, at.x - eye.x);
        for (int i = 0; i < 6; i++) {
            double a = away + (i / 5.0 - 0.5) * Math.PI * 1.3 + (rnd() - 0.5) * 0.3, sp = 1.6 + rnd() * 1.2;
            Vector3f axis = new Vector3f((float) rnd() - 0.5f, (float) rnd() - 0.5f, (float) rnd() - 0.5f).normalize();
            FLIERS.add(new Flier(at, new Vec3(Math.cos(a) * sp, 2.4 + rnd() * 1.6, Math.sin(a) * sp), axis, now, 700 + rnd() * 250,
                    (float) (0.34 + rnd() * 0.1)));
        }
        while (FLIERS.size() > 48) com.stardew.craft.port.PortJava.removeFirst(FLIERS);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 1.1f, false);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.25f, 1.6f, false);
    }

    /** A caster began the crystal layer's stab standing at {@code from}. */
    public static void stab(ClientLevel level, int caster, Vec3 from, double now) {
        STABS.add(new Stab(caster, from, now));
        while (STABS.size() > 8) com.stardew.craft.port.PortJava.removeFirst(STABS);
        level.playLocalSound(from.x, from.y + 1, from.z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.6f, 1.4f, false);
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

    /** Where an entity's dagger hand is, roughly. */
    private static Vec3 hand(Entity e, float partial) {
        double yaw = Math.toRadians((e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()));
        Vec3 p = e.getPosition(partial);
        return p.add(-Math.cos(yaw) * 0.38 - Math.sin(yaw) * 0.25, e.getBbHeight() * 0.45, -Math.sin(yaw) * 0.38 + Math.cos(yaw) * 0.25);
    }

    private static void shard(List<Runnable> meshes, VertexConsumer[] out, Matrix4f m0, Vector3f at, Quaternionf q, float s, int tint) {
        Vector3f r = q.transform(new Vector3f(1, 0, 0)), u = q.transform(new Vector3f(0, 1, 0)), f = q.transform(new Vector3f(0, 0, 1));
        // The model stands on its base; lift it so it turns about its middle
        Vector3f o = new Vector3f(at).sub(new Vector3f(u).mul(0.3f * s));
        Matrix4f frame = FxMesh.frame(o, r, u, f, s);
        meshes.add(() -> SHARD.part(out[0], m0, frame, "shard", null, null, 1, 1, 1, tint));
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        List<Runnable> glow = new ArrayList<>(), pixels = new ArrayList<>(), meshes = new ArrayList<>();
        var mc = Minecraft.getInstance();

        // ------------------------------------------------ layers round the hand, seen from outside
        var me = mc.player;
        boolean outside = me != null && !mc.options.getCameraType().isFirstPerson();
        double sinceBurst = now - burstAt;
        if (me != null && outside && (layers > 0 || sinceBurst < 300)) {
            Vec3 h = hand(me, partial);
            int n = layers > 0 ? layers : 4;
            for (int i = 0; i < n; i++) {
                double a = now / 900 + i * Math.PI / 2, rr = 0.45;
                double pop = layers > 0 ? clamp((now - GAINED[i]) / 140) : 1;
                double fly = layers > 0 ? 0 : clamp(sinceBurst / 300);
                Vec3 c = h.add(Math.cos(a) * (rr + fly * 1.2), 0.12 * Math.sin(now / 300 + i) + fly * 0.4, Math.sin(a) * (rr + fly * 1.2));
                Vector3f v = rel(c, cam);
                float s = (float) (0.48 * (pop < 1 ? 1.3 * pop : 1) * (1 - fly));
                if (s <= 0.01f) continue;
                Quaternionf q = new Quaternionf().rotateY((float) (-a)).rotateZ(0.5f);
                boolean ready = layers >= 4 && ((int) (now / 120) + i) % 3 == 0;
                shard(meshes, out, m0, v, q, s, ready ? 0xFFFFFF : 0xD8E8E8);
                float ga = (ready ? 0.3f : 0.14f) * near(v);
                glow.add(() -> SoftFx.billboard(out[0], m0, v, right, up, 0.2f, 0, LIGHT, ga));
            }
        }

        // ------------------------------------------------ stab paths
        for (Iterator<Stab> it = STABS.iterator(); it.hasNext();) {
            Stab st = it.next();
            double t = now - st.start;
            Entity e = level.getEntity(st.caster);
            if (t > 900) {
                it.remove();
                continue;
            }
            if (e != null && t < 260) st.to = e.getPosition(partial);
            Vec3 to = st.to;
            if (to != null && to.distanceToSqr(st.from) > 0.5) {
                // A line of glints from the old place to the new, going out from the start
                double len = to.distanceTo(st.from);
                int n = (int) Math.min(40, len * 6);
                for (int i = 0; i <= n; i++) {
                    double f = i / (double) n, born = f * 90, age = t - born;
                    if (age < 0 || age > 320) continue;
                    Vec3 p = st.from.lerp(to, f).add(0, 0.9 + 0.08 * Math.sin(i * 1.9), 0);
                    Vector3f v = rel(p, cam);
                    float nv = near(v);
                    if (nv <= 0) continue;
                    int col = age < 80 ? WHITE : age < 180 ? CYAN : BLUE;
                    float sz = PX * (i % 3 == 0 ? 1.2f : 0.8f) * nv;
                    pixels.add(() -> PixelCanvas.square(buffers, m0, v, right, up, sz, col));
                }
            }
            // Two little crystals left where they stood, crumbling
            if (t < 700) {
                double crumble = clamp((t - 300) / 400);
                for (int i = 0; i < 2; i++) {
                    Vec3 base = st.from.add(i == 0 ? 0.25 : -0.2, 0, i == 0 ? 0.1 : -0.15);
                    Vector3f v = rel(base, cam);
                    float grow = (float) clamp(t / 90);
                    float s = (float) ((i == 0 ? 0.32 : 0.24) * grow * (1 - crumble));
                    if (s <= 0.01f) continue;
                    Quaternionf q = new Quaternionf().rotateY(i * 1.7f).rotateZ(i == 0 ? 0.15f : -0.3f);
                    Vector3f r = q.transform(new Vector3f(1, 0, 0)), u = q.transform(new Vector3f(0, 1, 0)), f = q.transform(new Vector3f(0, 0, 1));
                    Matrix4f frame = FxMesh.frame(v, r, u, f, s);
                    meshes.add(() -> SHARD.part(out[0], m0, frame, "shard", null, null, 1, 1, 1, 0xFFFFFF));
                    if (crumble > 0 && rnd() < 0.3) {
                        MOTES.add(new Mote(base.add(0, rnd() * s * 0.5, 0), new Vec3((rnd() - 0.5) * 0.8, 0.4 + rnd() * 0.6, (rnd() - 0.5) * 0.8),
                                now, 320 + rnd() * 200, 8, PX * 0.8f, CHIP));
                    }
                }
            }
        }

        // ------------------------------------------------ burst shards
        for (Iterator<Flier> it = FLIERS.iterator(); it.hasNext();) {
            Flier fl = it.next();
            double t = now - fl.born();
            if (t > fl.life()) {
                it.remove();
                continue;
            }
            double s = t / 1000;
            Vec3 p = fl.at().add(fl.v().x * s, fl.v().y * s - 0.5 * 12 * s * s, fl.v().z * s);
            Vector3f v = rel(p, cam);
            double f = t / fl.life();
            // Shrink fast at the end, chips flying off as it goes
            float sc = (float) (fl.size() * (f < 0.6 ? 1 : 1 - (f - 0.6) / 0.4) * clamp((v.length() - 0.7) / 1.2));
            if (sc <= 0.01f) continue;
            Quaternionf q = new Quaternionf().rotateAxis((float) (t / 1000 * 9), fl.axis());
            shard(meshes, out, m0, v, q, sc, f < 0.15 ? 0xFFFFFF : 0xE0F0F0);
            if (f > 0.55 && rnd() < 0.5) {
                MOTES.add(new Mote(p, new Vec3((rnd() - 0.5) * 2, 0.5 + rnd(), (rnd() - 0.5) * 2), now, 220 + rnd() * 160, 10, PX * 0.8f, GLINT));
            }
            if (t < 120) {
                float ga = (float) (0.3 * (1 - t / 120)) * near(v);
                glow.add(() -> SoftFx.billboard(out[0], m0, v, right, up, 0.2f, 0, LIGHT, ga));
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
        while (MOTES.size() > 300) com.stardew.craft.port.PortJava.removeFirst(MOTES);

        if (!meshes.isEmpty()) {
            out[0] = SHARD.begin(buffers);
            meshes.forEach(Runnable::run);
            SHARD.end(buffers);
        }
        if (!glow.isEmpty()) {
            out[0] = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            glow.forEach(Runnable::run);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
    }
}
