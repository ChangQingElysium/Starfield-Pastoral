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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The dwarf dagger's copper that grows: the rune thrust's 3D dendrite, the ley rush's sprouts, the weak point's
 * cleavage mark; what flies off them is {@link CopperOreFx}'s. Both models are hand-built in Blockbench with their own animations
 * ({@link DendriteMesh}); this class only places them, picks the colour state by age and spawns the pixel layer.
 * <ul>
 * <li>Dendrite (5.4 s, the weak point's 5 s): bursts out of the ground behind the target, throwing rock chips and molten
 * beads; molten → warm → copper by 1.2 s, half green by 3 s, all green by 4.2 s, a patina flake dropping from a tip now
 * and then; from 5 s it crumbles tip first into green chips. If the rush clears the thrust's cooldown every tip flashes
 * gold once.</li>
 * <li>Sprout (1.25 s): pops out molten at a rush step, cools to copper and green and sinks back.</li>
 * <li>Cleavage mark (5 s): on the target's side that faces the camera, dark red, lit once a second.</li>
 * </ul>
 */
public final class CopperDendriteFx {
    private static final DendriteMesh BIG = new DendriteMesh("dwarf_dendrite", "dwarf_dendrite_hot", "dwarf_dendrite_warm",
            "dwarf_dendrite_copper", "dwarf_dendrite_half", "dwarf_dendrite_full");
    private static final DendriteMesh SPROUT = new DendriteMesh("dwarf_sprout", "dwarf_sprout_hot", "dwarf_sprout_copper",
            "dwarf_sprout_full");
    /** Sprout colour states by age (ms): a hard swap at each (two textures drawn in one place flicker). */
    private static final double[] SPROUT_STATES = {300, 700};
    /**
     * The big dendrite changes colour bead by bead, each bead swapping whole at its own time. Every bead's node name
     * carries two ranks, {@code @cool.patina}: cooling (molten, warm, copper) runs from the tips down, at these starts
     * plus this much per rank; patina (half, full) creeps from the root up.
     */
    private static final double[][] BIG_SWAPS = {{280, 40}, {600, 60}, {1500, 110}, {2900, 140}};
    private static final double BIG_LIFE = 5400, SPROUT_LIFE = 1250, MARK_LIFE = 5000;
    private static final float U = 1 / 16f;
    /** The crystal tips at the end of every chain. */
    private static final String[] TIP_POINTS = {"tA@0.11", "tB@0.9", "tA1@0.11", "tC@0.7", "tA2@0.12", "tB1@0.9", "tC1@0.7"};
    private static int[] cool = new int[0], patina = new int[0];

    private static final class Growth {
        final boolean big;
        final double x, y, z;
        final float fx, fz;
        final double born;
        final int caster, seed;
        double flash = -1;
        int done;                 // events already spawned (bits)

        Growth(boolean big, Vec3 at, Vec3 facing, double born, int caster, int seed) {
            this.big = big;
            x = at.x;
            y = at.y;
            z = at.z;
            Vec3 f = new Vec3(facing.x, 0, facing.z);
            f = f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
            fx = (float) f.x;
            fz = (float) f.z;
            this.born = born;
            this.caster = caster;
            this.seed = seed;
        }
    }

    private record Mark(int target, double born) {}

    private static final List<Growth> GROWTHS = new ArrayList<>();
    private static final List<Mark> MARKS = new ArrayList<>();

    private CopperDendriteFx() {}

    // ------------------------------------------------------------------ spawning

    /** A dendrite at {@code base} (on the ground), its front towards {@code -facing} (the caster). */
    public static void dendrite(Vec3 base, Vec3 facing, double now, int caster, int seed) {
        while (GROWTHS.stream().filter(g -> g.big).count() >= 6) GROWTHS.remove(GROWTHS.stream().filter(g -> g.big).findFirst().orElseThrow());
        GROWTHS.add(new Growth(true, base, facing, now, caster, seed));
    }

    public static void sprout(Vec3 base, Vec3 facing, double now, int caster, int seed) {
        if (GROWTHS.size() > 64) com.stardew.craft.port.PortJava.removeFirst(GROWTHS);
        GROWTHS.add(new Growth(false, base, facing, now, caster, seed));
    }

    /** The rush cleared the thrust's cooldown: every tip of this caster's dendrites flashes gold at {@code when}. */
    public static void flash(int caster, double when) {
        for (Growth g : GROWTHS) if (g.big && g.caster == caster) g.flash = when;
    }

    public static void mark(Entity target, double now) {
        MARKS.removeIf(m -> m.target == target.getId());
        MARKS.add(new Mark(target.getId(), now));
    }

    // ------------------------------------------------------------------ life

    public static void tick(double now) {
        var mc = Minecraft.getInstance();
        GROWTHS.removeIf(g -> now - g.born > (g.big ? BIG_LIFE : SPROUT_LIFE));
        MARKS.removeIf(m -> now - m.born > MARK_LIFE || mc.level == null || mc.level.getEntity(m.target) == null
                || !mc.level.getEntity(m.target).isAlive());
        if (mc.level == null) return;
        for (Growth g : GROWTHS) {
            double age = now - g.born;
            if (g.big) {
                event(g, 0, age >= 40, () -> {
                    mc.level.playLocalSound(g.x, g.y, g.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 0.9f, 0.7f, false);
                    mc.level.playLocalSound(g.x, g.y, g.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 0.6f, false);
                });
                // beads flung from four tips as the branches open, then drips from the tips while still molten
                event(g, 12, age >= 220, () -> {
                    for (int i = 0; i < 4; i++) {
                        Vector3f p = point(g, TIP_POINTS[i * 2], 220);
                        if (p == null) continue;
                        Vec3 out = new Vec3(p.x - g.x, 0, p.z - g.z);
                        out = out.lengthSqr() < 1e-4 ? new Vec3(g.fx, 0, g.fz) : out.normalize();
                        CopperOreFx.fling(new Vec3(p.x, p.y, p.z), out, (float) g.y, i, now);
                    }
                });
                double[] drips = {420, 720, 1020};
                for (int i = 0; i < drips.length; i++) {
                    final int ii = i;
                    event(g, 13 + i, age >= drips[i], () -> {
                        Vector3f p = point(g, TIP_POINTS[(ii * 3 + 1) % TIP_POINTS.length], age);
                        if (p != null) CopperOreFx.drip(new Vec3(p.x, p.y, p.z), (float) g.y, ii, now);
                    });
                }
                // a quiet cooling crackle each second
                for (int s = 1; s <= 4; s++) {
                    final int ss = s;
                    event(g, s, age >= s * 1000, () -> mc.level.playLocalSound(g.x, g.y + 1, g.z, SoundEvents.LAVA_POP,
                            SoundSource.PLAYERS, 0.25f, 1.2f + 0.1f * ss, false));
                }
                // patina flakes from a tip once it is going green
                double[] flakes = {2500, 3200, 3800, 4300, 4700};
                for (int i = 0; i < flakes.length; i++) {
                    final int ii = i;
                    event(g, 5 + i, age >= flakes[i], () -> flake(g, now, ii));
                }
                event(g, 10, age >= 5020, () -> {
                    crumble(g, now);
                    mc.level.playLocalSound(g.x, g.y + 1, g.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.8f, 0.8f, false);
                    mc.level.playLocalSound(g.x, g.y + 1, g.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.5f, 0.7f, false);
                });
                if (g.flash >= 0) event(g, 11, now >= g.flash, () -> {
                    mc.level.playLocalSound(g.x, g.y + 1.5, g.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.6f, false);
                    for (int i = 0; i < 5; i++) {
                        Vector3f p = point(g, TIP_POINTS[i], age);
                        if (p != null) CopperOreFx.goldFrom(new Vec3(p.x, p.y, p.z), (float) g.y, i, now);
                    }
                });
            } else {
                // the sprout's last moment: three patina flakes off it as it sinks
                event(g, 0, age >= 1050, () -> {
                    for (int i = 0; i < 3; i++) CopperOreFx.patina(new Vec3(g.x, g.y + 0.15 + i * 0.06, g.z), (float) g.y, g.seed + i, now);
                });
            }
        }
    }

    private static void event(Growth g, int bit, boolean due, Runnable r) {
        if (!due || (g.done & 1 << bit) != 0) return;
        g.done |= 1 << bit;
        r.run();
    }

    private static Matrix4f place(Growth g, Vec3 eye) {
        Vector3f f = new Vector3f(g.fx, 0, g.fz), up = new Vector3f(0, 1, 0), r = new Vector3f(up).cross(f);
        return FxMesh.frame(new Vector3f((float) (g.x - eye.x), (float) (g.y - eye.y), (float) (g.z - eye.z)), r, up, f, U);
    }

    /** A node's origin in world space at {@code ageMs}, or null. */
    @Nullable
    private static Vector3f point(Growth g, String node, double ageMs) {
        Matrix4f[] pose = BIG.pose("life", (float) (ageMs / 1000));
        if (pose == null) return null;
        for (int i = 0; i < BIG.nodeCount(); i++) {
            if (!BIG.nodeName(i).equals(node)) continue;
            return BIG.origin(place(g, Vec3.ZERO), pose, i);
        }
        return null;
    }

    private static void flake(Growth g, double now, int i) {
        Vector3f p = point(g, TIP_POINTS[(i * 3 + 2) % TIP_POINTS.length], now - g.born);
        if (p != null) CopperOreFx.patina(new Vec3(p.x, p.y, p.z), (float) g.y, i, now);
    }

    /** How fast each crumbling piece is thrown: out, up (blocks/s), in the order the segments are found. Hand-set. */
    private static final float[][] CRUMBLE = {{0.9f, 1.2f}, {0.6f, 1.6f}, {1.1f, 0.9f}, {0.7f, 1.4f}, {1.3f, 1.1f}, {0.5f, 1.8f},
            {1.0f, 1.3f}, {0.8f, 1.0f}, {1.2f, 1.5f}};

    /** From 5 s the dendrite goes tip first; each stem segment drops a chunk of copper or patina, the higher ones first. */
    private static void crumble(Growth g, double now) {
        int n = 0;
        for (int i = 0; i < BIG.nodeCount() && n < 16; i++) {
            String name = BIG.nodeName(i);
            if (!name.startsWith("b") || i % 2 == 1) continue;
            Vector3f p = point(g, name, 4990);
            if (p == null) continue;
            Vec3 out = new Vec3(p.x - g.x, 0, p.z - g.z);
            if (out.lengthSqr() < 1e-4) out = new Vec3(g.fx, 0, g.fz);
            float[] c = CRUMBLE[n % CRUMBLE.length];
            Vec3 v = out.normalize().scale(c[0]).add(0, c[1], 0);
            // in step with the bead shrinking away in the model: tips first, 50 ms per rank
            ranks();
            CopperOreFx.chunk(new Vec3(p.x, p.y, p.z), v, n % 3 != 1, n % 2 == 0 ? 2 : 1.5f, (float) g.y, n, now + 10 + cool[i] * 50);
            n++;
        }
    }

    public static void clear() {
        GROWTHS.clear();
        MARKS.clear();
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        for (Growth g : GROWTHS) {
            double age = now - g.born;
            if (age < 0) continue;
            DendriteMesh mesh = g.big ? BIG : SPROUT;
            Matrix4f[] p = mesh.pose("life", (float) (age / 1000));
            if (p == null) continue;
            Matrix4f frame = place(g, eye);
            if (g.big) {
                ranks();
                for (int k = 0; k <= BIG_SWAPS.length; k++) {
                    final int kk = k;
                    mesh.draw(buffers, k, m, frame, p, i -> stateOf(i, age) == kk, 0xFFFFFF, 255);
                }
            } else {
                int tex = 0;
                for (double s : SPROUT_STATES) if (age >= s) tex++;
                mesh.draw(buffers, tex, m, frame, p, i -> true, 0xFFFFFF, 255);
            }
            if (g.big && g.flash >= 0 && now >= g.flash && now < g.flash + 260) {
                float a = (float) (1 - (now - g.flash) / 260);
                mesh.draw(buffers, 0, m, frame, p, i -> tip(mesh.nodeName(i)), 0xFFFFFF, Math.round(255 * a));
            }
        }
        // the light layer: a warm glow at the tips while molten, and at the flash
        VertexConsumer glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        for (Growth g : GROWTHS) {
            if (!g.big) continue;
            double age = now - g.born;
            float a = age < 0 ? 0 : age < 350 ? 1 : age < 700 ? (float) (1 - (age - 350) / 350) : 0;
            if (g.flash >= 0 && now >= g.flash && now < g.flash + 260) a = Math.max(a, (float) (1 - (now - g.flash) / 260));
            if (a <= 0) continue;
            Matrix4f[] p = BIG.pose("life", (float) (age / 1000));
            if (p == null) continue;
            Matrix4f frame = place(g, eye);
            for (int i = 0; i < BIG.nodeCount(); i++) {
                String n = BIG.nodeName(i);
                boolean at = n.equals("root");
                for (String t : TIP_POINTS) at |= n.equals(t);
                if (!at) continue;
                Vector3f c = BIG.origin(frame, p, i);
                float s = n.equals("root") ? 0.45f : 0.22f;
                halo(glow, m, c, right, up, s, a * (n.equals("root") ? 0.7f : 1f));
            }
        }
        for (Mark mk : MARKS) {
            double age = now - mk.born;
            if (age < 0) continue;
            float a = pulse(age);
            if (a <= 0) continue;
            Vector3f c = markCentre(mk, eye, partialEntity(mk));
            if (c != null) halo(glow, m, c, right, up, 0.35f, a * 0.8f);
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        VertexConsumer out;
        // cleavage marks: a pixel board facing the camera
        out = buffers.getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE);
        for (Mark mk : MARKS) {
            double age = now - mk.born;
            if (age < 0) continue;
            Vector3f c = markCentre(mk, eye, partialEntity(mk));
            if (c == null) continue;
            int[] pal = pulse(age) > 0 ? CopperArt.WEAK_PULSE : CopperArt.WEAK_IDLE;
            String[] b = CopperArt.WEAK;
            float w = b[0].length(), h = b.length;
            for (int r = 0; r < b.length; r++) {
                for (int k = 0; k < b[r].length(); k++) {
                    int role = CopperArt.ROLES.indexOf(b[r].charAt(k));
                    if (role < 0) continue;
                    Vector3f at = new Vector3f(c).add(new Vector3f(right).mul((k - w / 2 + 0.5f) * U)).add(new Vector3f(up).mul((h / 2 - r - 0.5f) * U));
                    quad(out, m, at, right, up, U / 2, pal[role]);
                }
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.IMPACT_EDGE);
    }

    private static boolean tip(String name) {
        return name.startsWith("t") || name.contains("@1.");
    }

    /** Reads the {@code @cool.patina} ranks out of the node names once per (re)load; nodes without them are rank 0. */
    private static void ranks() {
        int n = BIG.nodeCount();
        if (cool.length == n) return;
        cool = new int[n];
        patina = new int[n];
        for (int i = 0; i < n; i++) {
            String name = BIG.nodeName(i);
            int at = name.indexOf('@');
            if (at < 0) continue;
            String[] r = name.substring(at + 1).split("\\.");
            cool[i] = Integer.parseInt(r[0]);
            patina[i] = Integer.parseInt(r[1]);
        }
    }

    private static int stateOf(int i, double age) {
        int k = 0;
        for (int s = 0; s < BIG_SWAPS.length; s++) {
            int rank = s < 2 ? cool[i] : patina[i];
            if (age >= BIG_SWAPS[s][0] + BIG_SWAPS[s][1] * rank) k = s + 1;
        }
        return k;
    }

    /** The mark lights for 160 ms each second, and as it is left. */
    private static float pulse(double age) {
        double ph = age % 1000;
        return ph < 160 ? (float) (1 - ph / 160) : 0;
    }

    @Nullable
    private static Entity partialEntity(Mark mk) {
        var mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.getEntity(mk.target);
    }

    /** The mark's centre, relative to the eye: chest height, on the target's side towards the camera. */
    @Nullable
    private static Vector3f markCentre(Mark mk, Vec3 eye, @Nullable Entity e) {
        if (e == null) return null;
        float pt = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        Vec3 pos = e.getPosition(pt);
        Vec3 c = pos.add(0, e.getBbHeight() * 0.62, 0);
        Vec3 to = new Vec3(eye.x - c.x, 0, eye.z - c.z);
        if (to.lengthSqr() > 1e-4) c = c.add(to.normalize().scale(e.getBbWidth() * 0.5 + 0.08));
        return new Vector3f((float) (c.x - eye.x), (float) (c.y - eye.y), (float) (c.z - eye.z));
    }


    /** A soft warm square: three nested squares, each brighter towards the middle. */
    private static void halo(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float size, float a) {
        // A soft round light (stacked flat squares read as hard-edged boxes against the sky)
        SoftFx.billboard(out, m, c, right, up, size * 1.3f, 0, 0xFFA034, 0.32f * a);
        SoftFx.billboard(out, m, c, right, up, size * 0.5f, 0, 0xFFE0A0, 0.28f * a);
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
