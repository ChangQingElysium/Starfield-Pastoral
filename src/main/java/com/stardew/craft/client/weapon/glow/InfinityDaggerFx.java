package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.CameraShakeState;
import com.stardew.craft.client.weapon.YetiFreezeClientState;
import com.stardew.craft.client.weapon.firstperson.InfinityDaggerHands;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The infinity dagger's skills, one motif throughout: the blade cuts space open, and space breaks
 * into deep-space crystal. Every lead is a hand-built Blockbench model (作品/无限匕首技能, exported
 * to {@code effect_mesh/idagger_*}); light only supports them.
 *
 * <p>Singularity Stab: each stab drives a deep-space nail into the target's chest, and the air
 * behind the target cracks a little further. The fourth stab tears the crack into a rift five blocks
 * tall, its lips white-hot, deep space and a white star inside, crystals thrusting out of its mouth
 * at the caster; then the rift closes from both ends and the deep space squeezed out of it
 * condenses into the mark crystal, which rises above the target's head with a thread of light to the
 * last nail. It turns slowly, its petals breathe, and in its last half second the petals close, the
 * thread breaks and it shatters into splinters. A hit that spends the mark slams it down the
 * thread into the chest; the rift flashes open behind the target and slams shut, throwing splinters.
 *
 * <p>Singularity Backstab: a gate (a small rift) opens where the caster stood and its body slides
 * in; another closes behind the arrival. With a mark, the mark crystal is yanked onto the dagger's
 * point and shatters, the only gold in the set. The stab grows a crystal coffin around the target
 * from the stab point outwards, the tallest crystal on the far side, small crystals bursting out at
 * its feet and roots in the ground; it holds while time is stopped, a star glinting in it now and
 * then, and breaks crystal by crystal from the stab point when time runs again.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/idagger_skill5.html}; times are measured
 * from the server's events (the stabs, the mark, the leap, the backstab's hit and its freeze).
 */
public final class InfinityDaggerFx {
    private static final int WHITE = 0xFFFFFF, CREAM = 0xFFF0D8, LILAC = 0xB084EC, GOLD = 0xFFC86A, VIOLET = 0x6A3AA8;
    private static final Vector3f UP = new Vector3f(0, 1, 0);

    private static final FxMesh RIFT = new FxMesh("idagger_rift"), COFFIN = new FxMesh("idagger_coffin"),
            MARK = new FxMesh("idagger_mark"), NAILS = new FxMesh("idagger_nails");
    /** The coffin's crystals with the white cracks a third, two thirds and all the way up them. */
    private static final FxMesh[] COFFIN_CRACK = {new FxMesh("idagger_coffin", "idagger_coffin_crack1"),
            new FxMesh("idagger_coffin", "idagger_coffin_crack2"), new FxMesh("idagger_coffin", "idagger_coffin_crack3")};
    private static final String[] RIFT_BODY = {"rimR0", "rimR1", "rimR2", "rimR3", "rimR4", "wallR0", "wallR1", "wallR2", "wallR3",
            "rimL0", "rimL1", "rimL2", "rimL3", "rimL4", "wallL0", "wallL1", "wallL2", "wallL3", "abyss", "star"};
    private static final String[] COF = {"frontR", "frontL", "backL", "backR", "back"};
    /** When each big coffin crystal grows, ms after the leap: nearest the stab first, the tallest (far side) last. */
    private static final float[] COF_AT = {190, 215, 250, 275, 315};
    private static final float[] PET_YAW = {45, 135, 225, 315}, PET_TILT = {34, 24, 38, 28};

    // Places in the target's frame (blocks for a zombie; x across, y up, z out of the front, towards the caster).
    private static final Vector3f[] PTS = {new Vector3f(-0.12f, 1.38f, 0.14f), new Vector3f(0.15f, 1.13f, 0.14f),
            new Vector3f(0.02f, 1.26f, 0.14f), new Vector3f(-0.04f, 1.2f, 0.14f)};
    private static final int[] NAIL_KIND = {1, 0, 2, 1};
    private static final Vector3f RIFT_C = new Vector3f(0, 2.75f, -1.1f), MARK_AT = new Vector3f(0, 2.42f, 0);
    /** Where the backstab lands, on the caster's side: the stab point. */
    private static final Vector3f BACK = new Vector3f(0, 1.28f, 0.16f);
    /** Where each big coffin crystal breaks through the ground (COF order). */
    private static final Vector3f[] COF_BASE = {new Vector3f(0.5625f, 0, 0.5625f), new Vector3f(-0.5625f, 0, 0.5f),
            new Vector3f(-0.6875f, 0, -0.25f), new Vector3f(0.6875f, 0, -0.3125f), new Vector3f(0, 0, -0.625f)};
    /** When the coffin is whole and the target's time stops: the debris hangs in the air until it breaks. */
    private static final float SEAL = 440;

    // The pixel layers (InfinityDaggerSkillPixels): the same cracks every time, as in the preview.
    private static final InfinityDaggerSkillPixels.AirCrack[] AIR = InfinityDaggerSkillPixels.airCracks(7);
    private static final InfinityDaggerSkillPixels.GroundCrack[] GROUND_RIFT = InfinityDaggerSkillPixels.groundCracks(9, 21, 6, 18),
            GROUND_COFFIN = InfinityDaggerSkillPixels.groundCracks(18, 33, 20, 46);
    private static final int[] CHIPS = {6, 5, 1, 0, 6, 7, 2}, LIPS = {0, 1, 1, 2, 7}, DUST = {9, 8, 6, 5, 11}, STREAM = {3, 1, 0, 2},
            SPLINTERS = {1, 2, 5, 0, 6}, BLAST = {0, 1, 2, 5, 6, 7}, GOLD_CHIPS = {4, 0, 4, 1}, SOIL = {8, 10, 9, 11, 2, 5},
            CRYSTAL = {2, 5, 1, 6}, GLASS = {0, 1, 2, 5, 6}, GATE_DUST = {6, 5, 9, 7}, ORBIT = {3, 1, 2};

    private static final List<Combo> COMBOS = new ArrayList<>();
    private static final List<Leap> LEAPS = new ArrayList<>();
    @Nullable private static ClientLevel activeLevel;

    private InfinityDaggerFx() {}

    /** One singularity stab on one target, its mark and how the mark ends. */
    private static final class Combo {
        final int caster, target;
        final Vector3f face;
        final double[] hits = {Double.NaN, Double.NaN, Double.NaN, Double.NaN};
        int n;
        double markOn = Double.NaN, markEnd = Double.NaN, kill = Double.NaN;
        /** The backstab that spent the mark (yanked onto the point), or null when a hit spent it (detonated). */
        @Nullable Leap yank;
        int voiced;
        @Nullable Vec3 last;
        float height = 1.95f;

        Combo(int caster, int target, Vector3f face) {
            this.caster = caster;
            this.target = target;
            this.face = face;
        }

        boolean marked() {
            return !Double.isNaN(markOn);
        }

        /** When the mark stopped being a mark: spent, or run out. */
        double markGone() {
            return Double.isNaN(kill) ? markEnd : Math.min(kill, markEnd);
        }

        double end() {
            if (!Double.isNaN(kill)) return kill + (yank != null ? 150 : 900);
            if (marked()) return markEnd + 700;
            return n == 0 ? 0 : hits[n - 1] + 2100;
        }
    }

    private static final class Leap {
        final int caster;
        final double at;
        final Vec3 from, to;
        int target = -1;
        @Nullable Vector3f face;
        @Nullable Vec3 last;
        float height = 1.95f;
        int voiced;

        Leap(int caster, double at, Vec3 from, Vec3 to) {
            this.caster = caster;
            this.at = at;
            this.from = from;
            this.to = to;
        }
    }

    // ---------------------------------------------------------------- maths, as in the preview

    private static float cl(double x) {
        return (float) Math.max(0, Math.min(1, x));
    }

    private static float eo(double q) {
        return 1 - (float) Math.pow(1 - cl(q), 3);
    }

    private static float ei(double q) {
        return (float) Math.pow(cl(q), 3);
    }

    private static float eio(double q) {
        float x = cl(q);
        return x < 0.5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
    }

    /** Overshoots, then settles. */
    private static float back(double q) {
        float x = cl(q), s = 1.9f;
        return 1 + (s + 1) * (float) Math.pow(x - 1, 3) + s * (float) Math.pow(x - 1, 2);
    }

    /** The preview's hash. */
    private static float h32(int a, int b, int s) {
        int h = a * 374761393 + b * 668265263 + s * 2147483647;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        return (float) (Integer.toUnsignedLong(h) / 4294967296.0);
    }

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    // ---------------------------------------------------------------- what the server tells us

    private static double now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() * 50.0;
    }

    private static void ensureLevel() {
        var level = Minecraft.getInstance().level;
        if (level == activeLevel) return;
        activeLevel = level;
        clear();
    }

    private static Vector3f faceTo(Entity target, @Nullable Entity caster) {
        Vector3f f = caster == null ? new Vector3f(0, 0, 1)
                : new Vector3f((float) (caster.getX() - target.getX()), 0, (float) (caster.getZ() - target.getZ()));
        if (f.lengthSquared() < 1.0E-4f) f.set(0, 0, 1);
        return f.normalize();
    }

    /** A Singularity Stab hit {@code targetId}. */
    public static void stabHit(int casterId, int targetId) {
        ensureLevel();
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity target = level.getEntity(targetId);
        if (target == null) return;
        double now = now();
        Combo c = null;
        for (Combo x : COMBOS) if (x.caster == casterId && x.target == targetId && x.n > 0 && x.n < 4 && now - x.hits[x.n - 1] < 600) c = x;
        if (c == null) {
            if (COMBOS.size() >= 16) COMBOS.remove(0);
            c = new Combo(casterId, targetId, faceTo(target, level.getEntity(casterId)));
            COMBOS.add(c);
        }
        int i = c.n++;
        c.hits[i] = now;
        Vec3 p = target.position().add(0, target.getBbHeight() * 0.6, 0);
        if (i < 3) {
            play(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.4f, 1.75f);
            play(p, SoundEvents.AMETHYST_BLOCK_HIT, 0.6f, 1.2f + 0.15f * i);
            play(p, SoundEvents.GLASS_HIT, 0.4f, 1.5f + 0.1f * i);
        } else {
            // The tear: the nail driven home, glass giving, and the air ripping open behind.
            play(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.6f, 0.8f);
            play(p, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8f, 0.6f);
            play(p, SoundEvents.GLASS_BREAK, 0.7f, 0.55f);
            play(p, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.45f, 1.4f);
        }
    }

    /** How many stabs of the current singularity stab have landed on {@code targetId}. */
    public static int stabCount(int casterId, int targetId) {
        for (int i = COMBOS.size() - 1; i >= 0; i--) {
            Combo c = COMBOS.get(i);
            if (c.caster == casterId && c.target == targetId) return c.n;
        }
        return 0;
    }

    /** The server put the dagger's mark on (or, {@code durationTicks} 0, took it off) {@code entityId}. */
    public static void mark(int entityId, int durationTicks, boolean wasMarked) {
        ensureLevel();
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        double now = now();
        if (durationTicks > 0) {
            Entity target = level.getEntity(entityId);
            if (target == null) return;
            Combo c = null;
            for (Combo x : COMBOS) {
                if (x.target != entityId) continue;
                if (x.marked() && Double.isNaN(x.kill) && now < x.markEnd) x.markEnd = now;
                if (x.n > 0 && now - x.hits[x.n - 1] < 600 && !x.marked()) c = x;
            }
            if (c == null) {
                // A mark we did not see made (a spectator coming into range): it is simply there.
                c = new Combo(-1, entityId, faceTo(target, Minecraft.getInstance().player));
                COMBOS.add(c);
            }
            c.markOn = now;
            c.markEnd = now + durationTicks * 50.0;
            return;
        }
        if (!wasMarked) return;
        for (Combo c : COMBOS) if (c.target == entityId && c.marked() && Double.isNaN(c.kill) && now < c.markEnd) c.kill = now;
    }

    /** A Singularity Backstab hit {@code targetId}: its freeze is stopped time, and the leap knows its target. */
    public static void backHit(int casterId, int targetId) {
        ensureLevel();
        YetiFreezeClientState.markInfinity(targetId);
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        double now = now();
        Entity target = level.getEntity(targetId);
        for (Leap l : LEAPS) {
            if (l.caster != casterId || l.target >= 0 || now - l.at > 600) continue;
            l.target = targetId;
            Vector3f f = target != null ? new Vector3f((float) (l.to.x - target.getX()), 0, (float) (l.to.z - target.getZ())) : new Vector3f();
            if (f.lengthSquared() < 1.0E-4f) f.set((float) (l.from.x - l.to.x), 0, (float) (l.from.z - l.to.z));
            if (f.lengthSquared() < 1.0E-4f) f.set(0, 0, 1);
            l.face = f.normalize();
            if (target != null) l.height = target.getBbHeight();
            return;
        }
    }

    /** The caster leapt from {@code from} to {@code to} (feet), {@code marked} if it spends a mark. */
    public static void leap(int casterId, Vec3 from, Vec3 to, boolean marked) {
        ensureLevel();
        double now = now();
        for (Leap l : LEAPS) if (l.caster == casterId && Math.abs(now - l.at) < 100) return;
        if (LEAPS.size() >= 8) LEAPS.remove(0);
        Leap l = new Leap(casterId, now, from, to);
        LEAPS.add(l);
        if (!marked) return;
        // The server spends the mark just before it sends the leap.
        Combo best = null;
        for (Combo c : COMBOS) if (c.marked() && c.yank == null && !Double.isNaN(c.kill) && now - c.kill < 250) best = c;
        if (best != null) best.yank = l;
    }

    public static void reload() {
        FxMesh.reloadAll();
    }

    public static void clear() {
        COMBOS.clear();
        LEAPS.clear();
    }

    // ---------------------------------------------------------------- drawing

    /** A target's frame, relative to the eye: feet, front (towards the caster), right, and its size against a zombie. */
    private record Fr(Vector3f feet, Vector3f f, Vector3f r, float k) {
        Vector3f at(Vector3f p) {
            return new Vector3f(feet).fma(p.x * k, r).add(0, p.y * k, 0).fma(p.z * k, f);
        }

        Matrix4f mesh() {
            return FxMesh.frame(feet, r, UP, f, k);
        }
    }

    private static Fr frame(Vec3 feet, Vector3f face, float height, Vec3 eye) {
        Vector3f f = new Vector3f(face.x, 0, face.z);
        if (f.lengthSquared() < 1.0E-6f) f.set(0, 0, 1);
        f.normalize();
        Vector3f r = new Vector3f(0, 1, 0).cross(f).normalize();
        float k = com.stardew.craft.port.PortJava.clamp(height / 1.95f, 0.45f, 2.5f);
        return new Fr(new Vector3f((float) (feet.x - eye.x), (float) (feet.y - eye.y), (float) (feet.z - eye.z)), f, r, k);
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    /** One part of a model to draw this frame; drawn per model at the end so each model is one batch. */
    private record Draw(FxMesh mesh, Matrix4f frame, String part, @Nullable Vector3f at, @Nullable Quaternionf q, float sx, float sy,
            float sz) {}

    /** This frame's work: voxels and glows ({@link InfinityFx.Kit}), threads of light and model parts. */
    private static final class Pen {
        final InfinityFx.Kit kit;
        final MultiBufferSource buffers;
        final Matrix4f m;
        final List<Draw> draws = new ArrayList<>();
        final List<float[]> beams = new ArrayList<>();

        Pen(InfinityFx.Kit kit, MultiBufferSource buffers, Matrix4f m) {
            this.kit = kit;
            this.buffers = buffers;
            this.m = m;
        }

        /** A voxel of palette colour {@code idx}, {@code size} blocks, at {@code c} (eye-relative), tumbling by {@code spin}. */
        void vox(Vector3f c, float size, int idx, float spin) {
            if (size > 0.002f) kit.box(false, c, new Quaternionf().rotateXYZ(spin, spin * 1.3f, spin * 0.7f), size, size, size,
                    InfinityDaggerSkillPixels.PAL[idx]);
        }

        /** A pixel board {@code w × h} painted by {@code paint}, on the quad at {@code c} spanning ±{@code halfU} across and ±{@code halfV} down. */
        void board(int w, int h, java.util.function.Consumer<PixelGrid> paint, Vector3f c, Vector3f halfU, Vector3f halfV) {
            PixelCanvas canvas = PixelCanvas.obtain(w, h);
            paint.accept(canvas.grid);
            canvas.upload(canvas.grid, InfinityDaggerSkillPixels.PAL);
            canvas.quad(buffers, m, c, halfU, halfV, 1);
            InfinityFx.end(buffers, canvas.type());
            canvas.release();
        }

        /** A board facing the eye, 16 pixels a block times {@code scale}. */
        void billboard(int w, int h, java.util.function.Consumer<PixelGrid> paint, Vector3f c, float scale) {
            float half = w / 32f * scale;
            board(w, h, paint, c, new Vector3f(kit.right).mul(half), new Vector3f(kit.up).mul(-half * h / w));
        }

        /** A board lying on the ground of {@code fr} at frame point {@code p}; {@code flip} turns it about (the backstab's frame). */
        void flat(Fr fr, int w, int h, java.util.function.Consumer<PixelGrid> paint, Vector3f p, boolean flip) {
            float s = flip ? -1 : 1;
            board(w, h, paint, fr.at(p), new Vector3f(fr.r).mul(s * w / 32f * fr.k), new Vector3f(fr.f).mul(s * h / 32f * fr.k));
        }

        void part(FxMesh mesh, Matrix4f frame, String part, @Nullable Vector3f at, @Nullable Quaternionf q, float s) {
            if (s > 0.002f) draws.add(new Draw(mesh, frame, part, at, q, s, s, s));
        }

        void part(FxMesh mesh, Matrix4f frame, String part, @Nullable Vector3f at, float sx, float sy, float sz) {
            if (sx > 0.002f && sy > 0.002f && sz > 0.002f) draws.add(new Draw(mesh, frame, part, at, null, sx, sy, sz));
        }

        void glow(Vector3f c, float size, int rgb, float alpha) {
            kit.glow(c, size, rgb, alpha);
        }

        /** A thread of light from {@code a} to {@code b} (eye-relative). */
        void beam(Vector3f a, Vector3f b, float width, int rgb, float alpha) {
            if (alpha > 0.004f) beams.add(new float[] {a.x, a.y, a.z, b.x, b.y, b.z, width, Float.intBitsToFloat(rgb), alpha});
        }

        /** A pixel of light. */
        void dot(Vector3f c, float size, int rgb) {
            if (size > 0.002f) kit.box(false, c, new Quaternionf(), size, size, size, rgb);
        }

        void flush(MultiBufferSource buffers, Matrix4f m) {
            for (FxMesh mesh : new FxMesh[] {RIFT, COFFIN, COFFIN_CRACK[0], COFFIN_CRACK[1], COFFIN_CRACK[2], MARK, NAILS}) {
                VertexConsumer out = null;
                for (Draw d : draws) {
                    if (d.mesh != mesh) continue;
                    if (out == null) out = mesh.begin(buffers);
                    mesh.part(out, m, d.frame, d.part, d.at, d.q, d.sx, d.sy, d.sz);
                }
                if (out != null) mesh.end(buffers);
            }
            if (!beams.isEmpty()) {
                VertexConsumer out = buffers.getBuffer(SoftFx.Sprite.STREAK.add());
                for (float[] b : beams) {
                    Vector3f a = new Vector3f(b[0], b[1], b[2]), c = new Vector3f(b[3], b[4], b[5]);
                    Vector3f view = new Vector3f(a).add(c).mul(-0.5f);
                    SoftFx.streak(out, m, a, c, view, b[6], Float.floatToRawIntBits(b[7]), b[8]);
                }
                InfinityFx.end(buffers, SoftFx.Sprite.STREAK.add());
            }
            kit.flush(buffers);
        }
    }

    /** Draws every dagger skill. */
    public static void render(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, double now, float partial,
            List<GalaxyShockPost.Shock> shocks) {
        ensureLevel();
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        COMBOS.removeIf(c -> now > c.end());
        LEAPS.removeIf(l -> now - l.at > 6000 || l.target < 0 && now - l.at > 800);
        Pen pen = new Pen(new InfinityFx.Kit(m, right, up), buffers, m);
        for (Combo c : COMBOS) {
            Entity e = level.getEntity(c.target);
            if (e instanceof LivingEntity t && t.isAlive()) {
                c.last = t.getPosition(partial);
                c.height = t.getBbHeight();
            } else if (c.marked() && Double.isNaN(c.kill) && now < c.markEnd) {
                // The target died or left: the mark runs out where it was.
                c.markEnd = now;
            }
            if (c.last == null || c.last.distanceToSqr(eye) > 48 * 48) continue;
            combo(pen, frame(c.last, c.face, c.height, eye), c, now, eye);
        }
        for (Leap l : LEAPS) leap(pen, buffers, m, l, level, now, eye, partial);
        pen.flush(buffers, m);
    }

    // ---------------------------------------------------------------- the singularity stab and its mark

    private static void combo(Pen pen, Fr fr, Combo c, double now, Vec3 eye) {
        Matrix4f tf = fr.mesh();
        Vec3 world = new Vec3(eye.x + fr.feet.x, eye.y + fr.feet.y, eye.z + fr.feet.z);
        double t4 = c.n >= 4 ? c.hits[3] : Double.NaN;
        boolean boom = !Double.isNaN(c.kill) && c.yank == null;
        // The nails stay in while the mark lasts.
        double nailsOut = c.marked() ? (boom ? c.kill + 120 : c.markGone() + 80) : c.n > 0 ? c.hits[c.n - 1] + 1400 : 0;
        for (int i = 0; i < c.n; i++) {
            float hit = (float) (now - c.hits[i]);
            if (hit < 0) continue;
            if (now < nailsOut) {
                Quaternionf q = new Quaternionf().rotateX((float) (-Math.PI / 2 + (h32(i, 1, 4) - 0.5) * 0.5)).rotateZ((h32(i, 2, 4) - 0.5f) * 0.7f);
                pen.part(NAILS, tf, "nail" + NAIL_KIND[i], new Vector3f(PTS[i]).add(0, 0, 0.42f), q, 0.9f + (i == 3 ? 0.25f : 0));
            }
            if (hit < 80) {
                float f = 1 - hit / 80;
                pen.glow(fr.at(PTS[i]), (0.5f + 0.6f * f) * fr.k, LILAC, 0.5f * f);
                pen.glow(fr.at(PTS[i]), 0.25f * f * fr.k, WHITE, 0.9f * f);
            }
        }
        // Each stab: the space nailed shatters into debris, thrown at the caster.
        for (int i = 0; i < c.n; i++)
            chips(pen, fr, new Vector3f(PTS[i]).add(0, 0, 0.3f), c.hits[i], now, i == 3 ? 12 : 7, 5 + i * 13, 0.9f, 1, v(0, 0.2f, 1), CHIPS, 420, 1.4f, Double.NaN);
        // Without a mark the nails break out when they go.
        if (!c.marked() && c.n > 0) shards(pen, tf, fr, nailsOut, now, v(0, 1.25f, 0.4f), 8, 41, 1.2f, false);

        // The air behind the target cracks a little with each stab; the fourth tears it into the rift.
        if (c.n > 0) {
            double h0 = c.hits[0], h1 = c.hits[1], h2 = c.hits[2];
            float open;
            if (Double.isNaN(t4) || now < t4) open = 0.06f;
            else {
                double a = now - t4;
                open = a < 40 ? 0.06f + 0.86f * eo(a / 40) : a < 110 ? 0.92f : 0.92f + 0.08f * eo((a - 110) / 80);
            }
            float grow = Double.isNaN(h1) || now < h1 ? 0.34f * eo((now - h0) / 50)
                    : Double.isNaN(h2) || now < h2 ? 0.34f + 0.3f * eo((now - h1) / 50)
                    : Double.isNaN(t4) || now < t4 ? 0.64f + 0.36f * eo((now - h2) / 50) : 1;
            double shutAt = !Double.isNaN(t4) ? t4 + 180 : c.hits[c.n - 1] + 600;
            float shut = now < shutAt ? 0 : eio((now - shutAt) / 260);
            if (now >= h0 && shut < 1) {
                float lip = Double.isNaN(t4) ? 0 : 1 - ei((now - t4 - 180) / 160);
                rift(pen, tf, open * (1 - 0.7f * shut), grow * (1 - shut), Double.isNaN(t4) ? -1 : t4, now, lip);
                // The air around it cracks a wave a stab, the tear a longer burst; they draw back in as it closes.
                float lips = Double.isNaN(t4) || now < t4 ? 0.06f : now < t4 + 40 ? 0.06f + 0.86f * eo((now - t4) / 40) : 0.92f;
                double[] waves = c.hits.clone();
                float airOpen = lips * (1 - 0.7f * shut);
                pen.board(48, 88, g -> InfinityDaggerSkillPixels.airCracks(g, AIR, now, waves, airOpen, shut),
                        fr.at(new Vector3f(RIFT_C).add(0, 0, 0.16f)), new Vector3f(fr.r).mul(1.5f * fr.k), new Vector3f(0, -2.75f * fr.k, 0));
                if (!Double.isNaN(t4) && now >= t4 && now < t4 + 160) {
                    float q = (float) ((now - t4) / 160);
                    pen.glow(fr.at(RIFT_C), 3.4f * (1 - q * 0.4f) * fr.k, LILAC, 0.45f * (1 - q));
                    if (now < t4 + 70) pen.glow(fr.at(RIFT_C), 1.6f * fr.k, WHITE, 0.7f * (1 - (float) (now - t4) / 70));
                }
                if (Double.isNaN(t4) || now < t4) pen.glow(fr.at(RIFT_C), 0.9f * fr.k, LILAC, 0.25f);
            }
            if (!Double.isNaN(t4) && now >= t4 && (c.voiced & 1) == 0) {
                c.voiced |= 1;
                shake(world, eye, 0.035f, 3);
            }
            if (!Double.isNaN(t4) && now >= t4) tear(pen, fr, t4, now);
        }

        if (!c.marked()) return;
        // The mark crystal: condensed out of the closing rift, risen above the head.
        boolean seen = !Double.isNaN(t4) && Math.abs(c.markOn - t4) < 400;
        double born = seen ? c.markOn + 400 : c.markOn;
        float life = (float) (c.markEnd - born), mt = (float) (now - born);
        Vector3f tie = c.n >= 4 ? new Vector3f(PTS[3]).add(0, 0, 0.2f) : new Vector3f(0, 1.2f, 0.34f);
        boolean live = Double.isNaN(c.kill);
        if (mt >= 0 && (c.voiced & 2) == 0 && now < c.markGone()) {
            c.voiced |= 2;
            Vec3 p = new Vec3(world.x, world.y + 2.4 * fr.k, world.z);
            play(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 0.7f);
            play(p, SoundEvents.BEACON_ACTIVATE, 0.3f, 1.9f);
        }
        if (mt >= 0 && now < (live ? c.markEnd - 40 : c.kill)) {
            float upq = seen ? eio((mt - 40) / 220) : 1;
            Vector3f pos = new Vector3f(RIFT_C).lerp(MARK_AT, upq);
            boolean warn = live && mt > life - 500;
            float close = warn ? 1 - eio((mt - (life - 500)) / 260) : 1;
            markCrystal(pen, tf, pos, mt / 1000f * 0.9f, back(mt / 120), mt, close);
            // Born with a pixel ring; three stars orbit it; a bead runs down the thread to the chest.
            Vector3f core = new Vector3f(pos).add(0, 0.5f, 0);
            if (mt < 300) pen.billboard(64, 64, g -> InfinityDaggerSkillPixels.ring(g, mt / 300, 14, false, 1), fr.at(core), fr.k);
            for (int k = 0; k < 3; k++) {
                double a = mt / (1200.0 + 300 * k) * 6.2832 + k * 2.1, tilt = 0.5 + k * 0.35, rr = 0.42 + 0.08 * k;
                pen.vox(fr.at(new Vector3f(core).add((float) (Math.cos(a) * rr), (float) (Math.sin(a) * rr * Math.sin(tilt) * 0.6),
                        (float) (Math.sin(a) * rr * Math.cos(tilt)))), 1.3f / 16 * fr.k, ORBIT[k], mt / 200);
            }
            if (mt > 350 && !warn) {
                float ph = (mt - 350) % 520;
                if (ph < 260) pen.vox(fr.at(new Vector3f(pos).lerp(tie, eio(ph / 260))), 1.5f / 16 * fr.k, ph < 120 ? 0 : 1, 0);
            }
            if (mt < 120) pen.glow(fr.at(new Vector3f(pos).add(0, 0.5f, 0)), 1.4f * fr.k, LILAC, 0.5f * (1 - mt / 120));
            pen.glow(fr.at(new Vector3f(pos).add(0, 0.55f, 0)), 0.9f * fr.k, VIOLET, 0.35f * (0.8f + 0.2f * (float) Math.sin(mt / 260)));
            float th = mt - 260;
            boolean broke = warn && mt > life - 240;
            if (th > 0 && !broke && !(warn && Math.sin(mt / 40) < 0)) {
                Vector3f a = fr.at(pos), b = new Vector3f(a).lerp(fr.at(tie), eo(th / 90));
                pen.beam(a, b, 0.05f * fr.k, LILAC, 0.55f);
                pen.beam(a, b, 0.016f * fr.k, CREAM, 0.9f);
            }
            if (warn && (c.voiced & 4) == 0) {
                c.voiced |= 4;
                play(new Vec3(world.x, world.y + 2.6 * fr.k, world.z), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.5f);
            }
        }
        // Run out: splinters.
        if (live && now >= c.markEnd - 40) {
            if ((c.voiced & 8) == 0) {
                c.voiced |= 8;
                Vec3 p = new Vec3(world.x, world.y + 2.9 * fr.k, world.z);
                play(p, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.5f, 1.4f);
                play(p, SoundEvents.GLASS_BREAK, 0.3f, 1.8f);
            }
            shards(pen, tf, fr, c.markEnd - 40, now, new Vector3f(MARK_AT).add(0, 0.5f, 0), 10, 3, 1.2f, false);
            chips(pen, fr, new Vector3f(MARK_AT).add(0, 0.5f, 0), c.markEnd - 40, now, 14, 61, 1.4f, 1, null, SPLINTERS, 520, 1.4f, Double.NaN);
        }
        if (!boom) return;
        // Spent by a hit: down the thread into the chest, the rift flashing open behind, splinters thrown out.
        float bt = (float) (now - c.kill);
        if (bt >= 0 && bt < 120) {
            float q = ei(bt / 120);
            Vector3f p = new Vector3f(MARK_AT).lerp(new Vector3f(PTS[3]).add(0, 0, 0.3f), q);
            markCrystal(pen, tf, p, bt / 40, 1 - 0.4f * q, 1000, 1);
            pen.beam(fr.at(p), fr.at(tie), 0.06f * fr.k, CREAM, 0.9f);
        }
        float it = bt - 120;
        if (it >= 0 && it < 300) {
            float o = it < 50 ? eo(it / 50) : it < 220 ? 1 : 1 - ei((it - 220) / 80);
            rift(pen, tf, o, 0.7f + 0.3f * o, Double.NaN, now, o);
            if (it < 120) {
                pen.glow(fr.at(PTS[3]), 1.3f * (1 - it / 120) * fr.k, WHITE, 0.9f);
                pen.glow(fr.at(RIFT_C), 3.8f * fr.k, LILAC, 0.5f * (1 - it / 300));
            }
            if (it >= 220) pen.glow(fr.at(RIFT_C), 1.8f * (1 - (it - 220) / 80) * fr.k, CREAM, 0.8f);
        }
        if (it >= 0 && (c.voiced & 16) == 0) {
            c.voiced |= 16;
            Vec3 p = new Vec3(world.x, world.y + 1.3 * fr.k, world.z);
            play(p, SoundEvents.GLASS_BREAK, 0.8f, 0.6f);
            play(p, SoundEvents.AMETHYST_BLOCK_BREAK, 0.7f, 0.6f);
            play(p, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.6f, 1.0f);
            play(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.6f, 0.6f);
            shake(world, eye, 0.06f, 4);
        }
        shards(pen, tf, fr, c.kill + 120, now, new Vector3f(PTS[3]).add(0, 0, 0.2f), 26, 11, 2.8f, false);
        // A pixel shock ring at the chest and one across the ground; debris everywhere.
        if (it >= 0 && it < 320) pen.billboard(64, 64, g -> InfinityDaggerSkillPixels.ring(g, it / 320, 30, false, 2),
                fr.at(new Vector3f(PTS[3]).add(0, 0, 0.25f)), fr.k);
        if (it >= 0 && it < 460) pen.flat(fr, 96, 96, g -> InfinityDaggerSkillPixels.ring(g, it / 460, 44, false, 1), v(0, 0.03f, 0), false);
        chips(pen, fr, new Vector3f(PTS[3]).add(0, 0, 0.2f), c.kill + 120, now, 36, 71, 3, 1, v(0, 0.3f, 0.8f), BLAST, 760, 1.4f, Double.NaN);
    }

    /**
     * The tear at {@code t4}: white-hot debris thrown off the lips, the ground below scorched and
     * cracked, dust drawn into the hole, and as it closes, the deep space squeezed out streaming up
     * to where the mark crystal forms.
     */
    private static void tear(Pen pen, Fr fr, double t4, double now) {
        double t = now - t4;
        for (int i = 0; i < 26; i++) {
            float yy = (h32(i, 1, 77) * 2 - 1) * 34;
            int side = h32(i, 2, 77) < 0.5f ? -1 : 1;
            Vector3f o = new Vector3f(RIFT_C).add(side * 13 * (float) Math.max(0, 1 - Math.pow(Math.abs(yy) / 40, 1.7)) / 16 * 0.92f, yy / 16, 0.1f);
            double tt = t - h32(i, 3, 77) * 30, l = 500 + 300 * h32(i, 4, 77);
            if (tt < 0 || tt > l) continue;
            Vector3f p = InfinityDaggerSkillPixels.fly(o, v(side * (0.5f + 1.5f * h32(i, 5, 77)), (h32(i, 6, 77) - 0.3f) * 1.6f,
                    1.5f + 2 * h32(i, 7, 77)), tt, 4, 1.6f);
            if (tt / l > 0.7 && Math.floorMod((int) Math.floor(tt / 40 + i), 2) == 1) continue;
            pen.vox(fr.at(p), (1 + 1.5f * h32(i, 8, 77)) / 16 * (1 - 0.5f * (float) (tt / l)) * fr.k, LIPS[i % 5], (float) (tt / 100 + i));
        }
        float fade = cl((t - 200) / 500);
        if (fade < 1) pen.flat(fr, 48, 48, g -> InfinityDaggerSkillPixels.groundCracks(g, GROUND_RIFT, 24, 24, now, t4, 30, 80, 5, fade, 0, 3),
                v(RIFT_C.x, 0.02f, RIFT_C.z), false);
        if (t >= 40 && t < 220) {
            for (int i = 0; i < 18; i++) {
                double a = h32(i, 1, 91) * 6.2832, rr = 1.2 + 1.3 * h32(i, 2, 91);
                float q = cl((t - 40 - h32(i, 3, 91) * 60) / (120 + 60 * h32(i, 4, 91)));
                if (q <= 0 || q >= 1) continue;
                Vector3f o = v((float) (Math.cos(a) * rr), 0.05f + 1.6f * h32(i, 5, 91), RIFT_C.z + (float) (Math.sin(a) * rr * 0.6));
                o.lerp(new Vector3f(RIFT_C).add(0, (h32(i, 6, 91) - 0.5f) * 2.4f, 0), ei(q));
                pen.vox(fr.at(o), (1.2f + h32(i, 7, 91)) / 16 * (1 - q * 0.6f) * fr.k, DUST[i % 5], q * 6 + i);
            }
        }
        if (t >= 180 && t < 500) {
            Vector3f dst = new Vector3f(MARK_AT).add(0, 0.5f, 0);
            for (int i = 0; i < 22; i++) {
                float q = cl((t - 180 - h32(i, 1, 55) * 120) / (200 + 80 * h32(i, 2, 55)));
                if (q <= 0 || q >= 1) continue;
                int end = h32(i, 3, 55) < 0.5f ? 1 : -1;
                Vector3f p = new Vector3f(RIFT_C).add(0, end * 2.3f * (1 - eio((t - 180) / 260)), 0).lerp(dst, eio(q));
                double a = q * 5 + h32(i, 4, 55) * 6.28, rr = 0.45 * (1 - q);
                p.add((float) (Math.cos(a) * rr), 0, (float) (Math.sin(a) * rr));
                pen.vox(fr.at(p), (1 + h32(i, 5, 55)) / 16 * fr.k, STREAM[i % 4], q * 8);
            }
        }
    }

    /**
     * The rift at {@link #RIFT_C}, scaled {@code sx} across and {@code sy} up. Its mouth crystals grow
     * one after another from {@code tear}, scaled by {@code lip}; with no tear (NaN or negative) they
     * are all at {@code lip}.
     */
    private static void rift(Pen pen, Matrix4f tf, float sx, float sy, double tear, double now, float lip) {
        if (sx <= 0.002f || sy <= 0.002f) return;
        for (String name : RIFT_BODY) {
            Vector3f p = RIFT.pivot(name);
            if (p != null) pen.part(RIFT, tf, name, new Vector3f(RIFT_C).add(p.x * sx, p.y * sy, p.z), sx, sy, 1);
        }
        for (int k = 0; k < 10; k++) {
            String name = "lipx" + k;
            Vector3f p = RIFT.pivot(name);
            if (p == null) continue;
            float s;
            if (Double.isNaN(tear) || tear < 0) s = lip;
            else {
                double b = tear + 8 + k * 11;
                s = (now < b ? 0 : back((now - b) / 120)) * lip;
            }
            if (s > 0.002f) pen.part(RIFT, tf, name, new Vector3f(RIFT_C).add(p.x * sx, p.y * sy, p.z), sx * s, sy * s, s);
        }
    }

    /** The mark crystal at {@code pos}, turned {@code spin} about its axis, its petals breathing at {@code mt}. */
    private static void markCrystal(Pen pen, Matrix4f tf, Vector3f pos, float spin, float sc, float mt, float close) {
        if (sc <= 0.002f) return;
        Quaternionf turn = new Quaternionf().rotationY(spin);
        pen.part(MARK, tf, "mcore", new Vector3f(pos), new Quaternionf(turn), sc);
        for (int k = 0; k < 4; k++) {
            String name = "petal" + k + "_t";
            Vector3f pivot = MARK.pivot(name);
            if (pivot == null) continue;
            float tilt = PET_TILT[k] * (1 + 0.22f * (float) Math.sin(mt / 260 + k * 1.7f)) * close * cl(mt / 160);
            double yaw = Math.toRadians(PET_YAW[k]);
            Vector3f axis = new Vector3f((float) Math.cos(yaw), 0, (float) -Math.sin(yaw));
            Quaternionf q = new Quaternionf(turn).mul(new Quaternionf().rotationAxis((float) Math.toRadians(tilt - PET_TILT[k]), axis));
            pen.part(MARK, tf, name, new Vector3f(pivot).rotate(turn).mul(sc).add(pos), q, sc);
        }
    }

    /**
     * Debris: voxels of {@code cols} thrown from {@code o} (frame) at {@code t0}, falling and
     * blinking out over about {@code life} ms. {@code clock} (NaN: {@code t}) is the time they live
     * by, so they can hang in stopped time.
     */
    private static void chips(Pen pen, Fr fr, Vector3f o, double t0, double t, int n, int seed, float spd, float up,
            @Nullable Vector3f toward, int[] cols, float life, float size, double clock) {
        double tt = (Double.isNaN(clock) ? t : clock) - t0;
        if (!(tt >= 0)) return;
        for (int i = 0; i < n; i++) {
            float r1 = h32(i, 1, seed), l = life * (0.7f + 0.6f * r1);
            if (tt > l) continue;
            double a = h32(i, 2, seed) * 6.2832;
            float r3 = h32(i, 3, seed), across = spd * (0.4f + 0.8f * r3);
            Vector3f v = new Vector3f((float) Math.cos(a) * across, up * (0.3f + 1.4f * h32(i, 4, seed)), (float) Math.sin(a) * across);
            if (toward != null) v.fma(spd * (0.6f + h32(i, 5, seed)), toward);
            Vector3f p = InfinityDaggerSkillPixels.fly(o, v, tt, 7, 1.6f);
            if (p.y < 0.02f) p.y = 0.02f;
            float q = (float) (tt / l);
            if (q > 0.7f && Math.floorMod((int) Math.floor(tt / 40 + i), 2) == 1) continue;
            pen.vox(fr.at(p), size / 16 * (1 - 0.5f * q) * (0.7f + 0.6f * h32(i, 6, seed)) * fr.k, cols[i % cols.length], (float) (tt / 120 + i));
        }
    }

    /** Splinters: small nails thrown out from {@code origin} at {@code t0}, turning and shrinking as they fly. */
    private static void shards(Pen pen, Matrix4f tf, Fr fr, double t0, double now, Vector3f origin, int n, int seed, float spd,
            boolean gold) {
        float tt = (float) (now - t0);
        if (tt < 0 || tt > 620) return;
        float q = tt / 620, e = eo(q);
        for (int i = 0; i < n; i++) {
            int kind = (seed + i) % 48 % 3 == 2 ? 1 : 0;
            double an = h32(i, 1, seed) * 6.2832;
            float up = 0.2f + h32(i, 2, seed) * 0.9f, vv = spd * (0.6f + 0.6f * h32(i, 3, seed));
            Vector3f p = new Vector3f(origin.x + (float) Math.cos(an) * vv * e * 0.6f, origin.y + up * e * 0.8f - 1.2f * q * q,
                    origin.z + (float) Math.sin(an) * vv * e * 0.6f);
            Quaternionf rot = new Quaternionf().rotateX(tt / 90 + i).rotateY(tt / 120).rotateZ(i);
            pen.part(NAILS, tf, "nail" + kind, p, rot, 0.7f * (1 - q));
            if (q < 0.35f && i % 3 == 0) pen.dot(fr.at(p), 0.05f * fr.k, gold && i % 2 == 1 ? GOLD : CREAM);
        }
    }

    // ---------------------------------------------------------------- the backstab

    private static void leap(Pen pen, MultiBufferSource buffers, Matrix4f m, Leap l, ClientLevel level, double now, Vec3 eye,
            float partial) {
        float g = (float) (now - l.at);
        if (g < 0) return;
        Vector3f travel = new Vector3f((float) (l.to.x - l.from.x), 0, (float) (l.to.z - l.from.z));
        if (travel.lengthSquared() < 1.0E-4f) travel.set(0, 0, 1);
        travel.normalize();
        Entity caster = level.getEntity(l.caster);
        var mc = Minecraft.getInstance();
        boolean ownView = caster == mc.player && InfinityDaggerHands.drawsHand();
        if ((l.voiced & 1) == 0) {
            l.voiced |= 1;
            play(l.from, SoundEvents.ENDERMAN_TELEPORT, 0.45f, 0.6f);
            play(l.from, SoundEvents.GLASS_BREAK, 0.35f, 1.3f);
            play(l.to, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 1.2f);
            play(l.to, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.7f);
        }
        // The gates: where the caster stood (it slides in) and behind where it comes out. Not from inside.
        if (!ownView && l.from.distanceToSqr(eye) < 48 * 48) {
            float oa = g < 80 ? eo(g / 80) : g < 200 ? 1 : 1 - eio((g - 200) / 220);
            if (g < 420 && oa > 0) gate(pen, rel(l.from, eye), travel, 1.65f, 0.35f, new Vector3f(travel).negate(), 0.6f, oa);
            float ob = g < 40 ? eo(g / 40) : 1 - eio((g - 40) / 200);
            if (g < 240 && ob > 0) gate(pen, rel(l.to, eye), travel, 1.4f, 0.3f, travel, 0.45f, ob);
            ghostBody(buffers, m, g, rel(l.from, eye), travel, caster);
            // The departure gate draws the dust around it in.
            if (g < 220) {
                Vector3f c = rel(l.from, eye).add(0, 1.65f, 0).fma(0.35f, travel), side = new Vector3f(0, 1, 0).cross(travel).normalize();
                for (int i = 0; i < 12; i++) {
                    double a = h32(i, 1, 13) * 6.28;
                    float q = cl((g - h32(i, 2, 13) * 60) / (110 + 50 * h32(i, 3, 13)));
                    if (q <= 0 || q >= 1) continue;
                    Vector3f o = new Vector3f(c).fma((float) Math.cos(a) * 1.4f, side).add(0, (h32(i, 4, 13) - 0.5f) * 2.2f, 0)
                            .fma((float) Math.sin(a) * 0.6f, travel);
                    pen.vox(o.lerp(c, ei(q)), 1.2f / 16 * (1 - q * 0.6f), GATE_DUST[i % 4], q * 6);
                }
            }
        }
        // The target: the leap's own, once its hit has come in.
        if (l.target < 0 || l.face == null) return;
        if (level.getEntity(l.target) instanceof LivingEntity t && t.isAlive()) l.last = t.getPosition(partial);
        if (l.last == null || l.last.distanceToSqr(eye) > 48 * 48) return;
        Fr fr = frame(l.last, l.face, l.height, eye);
        Matrix4f tf = fr.mesh();
        Vec3 world = new Vec3(eye.x + fr.feet.x, eye.y + fr.feet.y, eye.z + fr.feet.z);
        // With a mark: the mark crystal yanked down onto the point, shattering gold.
        Combo spent = null;
        for (Combo c : COMBOS) if (c.yank == l) spent = c;
        if (spent != null) {
            if (g < 98) {
                float q = ei(g / 98);
                Vector3f p = new Vector3f(MARK_AT).lerp(new Vector3f(BACK).add(0, 0.15f, 0.4f), q);
                markCrystal(pen, tf, p, g / 30, 1 - 0.5f * q, 1000, 1);
                pen.beam(fr.at(p), fr.at(BACK), 0.04f * fr.k, GOLD, 0.6f * q);
            }
            shards(pen, tf, fr, l.at + 98, now, new Vector3f(BACK).add(0, 0, 0.3f), 14, 21, 1.6f, true);
            chips(pen, fr, new Vector3f(BACK).add(0, 0, 0.3f), l.at + 98, now, 18, 23, 1.8f, 1, null, GOLD_CHIPS, 560, 1.4f, Double.NaN);
            if (g >= 98 && g < 360) pen.billboard(64, 64, gr -> InfinityDaggerSkillPixels.ring(gr, (g - 98) / 260, 18, true, 1),
                    fr.at(new Vector3f(BACK).add(0, 0, 0.35f)), fr.k);
            if (g >= 98 && g < 260) {
                float q = (g - 98) / 160;
                pen.glow(fr.at(BACK), 1.5f * (1 - q * 0.3f) * fr.k, GOLD, 0.55f * (1 - q));
                pen.glow(fr.at(BACK), 0.6f * (1 - q) * fr.k, WHITE, 0.9f * (1 - q));
            }
            if (g >= 98 && (l.voiced & 2) == 0) {
                l.voiced |= 2;
                Vec3 p = new Vec3(world.x, world.y + 1.3 * fr.k, world.z);
                play(p, SoundEvents.GLASS_BREAK, 0.7f, 1.6f);
                play(p, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 1.8f);
                play(p, SoundEvents.BELL_BLOCK, 0.35f, 1.8f);
            }
        }
        // The deep stab.
        if (g >= 98 && g < 180) {
            float q = (g - 98) / 80;
            pen.glow(fr.at(BACK), 0.5f * (1 - q) * fr.k, WHITE, 0.8f);
            pen.glow(fr.at(BACK), 1.1f * fr.k, LILAC, 0.5f * (1 - q));
        }
        if (g >= 98 && (l.voiced & 4) == 0) {
            l.voiced |= 4;
            if (caster == mc.player) shake(world, eye, 0.03f, 3);
        }
        coffin(pen, tf, fr, l, g, world);
    }

    /** A gate: the rift at {@code scale}, standing {@code up} above {@code feet} and {@code ahead} along {@code travel}, its front to {@code front}. */
    private static void gate(Pen pen, Vector3f feet, Vector3f travel, float up, float ahead, Vector3f front, float scale, float o) {
        Vector3f f = new Vector3f(front).normalize(), r = new Vector3f(0, 1, 0).cross(f).normalize();
        Vector3f c = new Vector3f(feet).add(0, up, 0).fma(ahead, travel);
        Matrix4f tf = FxMesh.frame(c, r, UP, f, scale);
        for (String name : RIFT_BODY) {
            Vector3f p = RIFT.pivot(name);
            if (p != null) pen.part(RIFT, tf, name, new Vector3f(p.x * o, p.y, p.z), o, 1, 1);
        }
        for (int k = 0; k < 10; k++) {
            Vector3f p = RIFT.pivot("lipx" + k);
            if (p != null) pen.part(RIFT, tf, "lipx" + k, new Vector3f(p.x * o, p.y, p.z), o, o, o);
        }
        pen.glow(c, 3.2f * scale, LILAC, 0.25f * o);
    }

    /**
     * The crystal coffin, {@code g} ms after the leap. It holds as long as the target's time is
     * stopped (the server's freeze), 1.2 s when the freeze is unknown, then breaks from the stab point.
     */
    private static void coffin(Pen pen, Matrix4f tf, Fr fr, Leap l, float g, Vec3 world) {
        float brk = 1200;
        var freeze = YetiFreezeClientState.all().get(l.target);
        if (freeze != null) brk = com.stardew.craft.port.PortJava.clamp((float) (freeze.end() * 50.0 - l.at), 500f, 4000f);
        float d = brk - 1200;
        if (g < 180 || g > brk + 900) return;
        // The ground cracks out from the stab point; when time runs again the whole net flashes white and fades.
        if (g < brk + 600) {
            float flash = g >= brk - 20 && g < brk + 60 ? 1 - (g - brk + 20) / 80 : 0, fade = cl((g - brk - 60) / 500);
            pen.flat(fr, 128, 128, gr -> InfinityDaggerSkillPixels.groundCracks(gr, GROUND_COFFIN, 64, 58, g, 180, 200, 160, 6, fade, flash, 9),
                    v(0, 0.02f, 0), true);
        }
        if (g >= SEAL && g < SEAL + 380) pen.flat(fr, 96, 96, gr -> InfinityDaggerSkillPixels.ring(gr, (g - SEAL) / 380, 30, false, 1), v(0, 0.03f, 0), true);
        // Each crystal throws soil and crystal chips as it breaks through; they hang while time is stopped.
        double clock = g < SEAL ? g : g < brk ? SEAL : SEAL + (g - brk);
        for (int k = 0; k < 5; k++) {
            chips(pen, fr, new Vector3f(COF_BASE[k]).add(0, 0.05f, 0), COF_AT[k], g, 9, 100 + k * 7, 1.5f, 1.6f, null, SOIL, 900, 3, clock);
            chips(pen, fr, new Vector3f(COF_BASE[k]).add(0, 0.4f, 0), COF_AT[k], g, 5, 140 + k * 7, 1.1f, 1.2f, null, CRYSTAL, 700, 1.4f, clock);
        }
        for (int k = 0; k < 5; k++) {
            float b = COF_AT[k], q = g < b ? 0 : back((g - b) / 130), br = brk + k * 50, sh = g < br ? 1 : 1 - ei((g - br) / 120);
            // White cracks crawl up it in three steps before it breaks.
            int stage = g < br - 300 ? 0 : g < br - 200 ? 1 : g < br - 100 ? 2 : 3;
            pen.part(stage == 0 ? COFFIN : COFFIN_CRACK[stage - 1], tf, COF[k], null, null, q * sh);
            float x = k % 2 == 1 ? -0.4f : 0.4f, z = k < 2 ? 0.5f : k < 4 ? 0 : -0.6f;
            if (g >= br - 40 && g < br + 60) pen.glow(fr.at(v(x, 0.8f + k * 0.25f, z)), 1.1f * fr.k, WHITE, 0.8f * (1 - Math.abs(g - br - 10) / 50));
            if (g >= b && (l.voiced & 8 << k) == 0) {
                l.voiced |= 8 << k;
                Vec3 p = new Vec3(world.x, world.y + 0.6 * fr.k, world.z);
                play(p, SoundEvents.AMETHYST_CLUSTER_PLACE, 0.7f, 0.7f + 0.12f * k);
                if (k == 0) play(p, SoundEvents.AMETHYST_BLOCK_PLACE, 0.6f, 0.5f);
            }
            if (g >= br && (l.voiced & 256 << k) == 0) {
                l.voiced |= 256 << k;
                Vec3 p = new Vec3(world.x, world.y + (0.9 + 0.3 * k) * fr.k, world.z);
                play(p, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 0.9f + 0.08f * k);
                if (k == 0) play(p, SoundEvents.GLASS_BREAK, 0.8f, 1.1f);
            }
            shards(pen, tf, fr, l.at + br, l.at + g, v(x, 0.9f + k * 0.3f, z), 8, 30 + k * 9, 1.4f, false);
            chips(pen, fr, v(x, 0.9f + k * 0.3f, z), br, g, 12, 200 + k * 11, 1.6f, 1, null, GLASS, 620, 1.4f, Double.NaN);
        }
        for (int k = 0; k < 7; k++) {
            float b = 205 + k * 14, q = g < b ? 0 : back((g - b) / 100), s0 = 1180 + d + k * 30, sh = g < s0 ? 1 : 1 - ei((g - s0) / 100);
            pen.part(COFFIN, tf, "small" + k, null, null, q * sh);
        }
        for (int k = 0; k < 4; k++) {
            float b = 195 + k * 20, q = g < b ? 0 : eo((g - b) / 110), s0 = 1240 + d, sh = g < s0 ? 1 : 1 - ei((g - s0) / 100);
            pen.part(COFFIN, tf, "root" + k, null, null, q * sh);
        }
        // Held: a star glints in the crystal now and then.
        if (g > 400 && g < brk) {
            pen.glow(fr.at(v(0, 1.2f, 0)), 2.4f * fr.k, VIOLET, 0.22f + 0.06f * (float) Math.sin(g / 180));
            int k = (int) Math.floor(g / 170);
            float ph = (g % 170) / 170;
            if (ph < 0.35f) pen.dot(fr.at(v((h32(k, 1, 8) - 0.5f) * 1.1f, 0.5f + 1.8f * h32(k, 2, 8), (h32(k, 3, 8) - 0.5f) * 1.1f)),
                    0.06f * fr.k, CREAM);
            if ((l.voiced & 8192) == 0) {
                l.voiced |= 8192;
                play(new Vec3(world.x, world.y + 1.2 * fr.k, world.z), SoundEvents.BEACON_DEACTIVATE, 0.45f, 1.6f);
            }
        }
        if (g < 330) pen.glow(fr.at(v(0, 0.3f, 0)), 2.6f * fr.k, LILAC, 0.35f * (1 - (g - 180) / 150));
    }

    @Nullable private static net.minecraft.client.model.PlayerModel<net.minecraft.world.entity.player.Player> ghostWide, ghostSlim;

    /**
     * The caster's own body (its skin, its model) where it leapt from, cast violet and see-through,
     * sliding into the gate and squeezed thin as it goes.
     */
    private static void ghostBody(MultiBufferSource buffers, Matrix4f m, float g, Vector3f p0, Vector3f travel, @Nullable Entity caster) {
        if (!(caster instanceof net.minecraft.client.player.AbstractClientPlayer player)) return;
        float e = eo(cl((g - 20) / 220));
        if (e >= 0.98f) return;
        var skin = com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player);
        boolean slim = skin.model() == com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var model = slim ? ghostSlim : ghostWide;
        if (model == null) {
            model = new net.minecraft.client.model.PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(
                    slim ? net.minecraft.client.model.geom.ModelLayers.PLAYER_SLIM : net.minecraft.client.model.geom.ModelLayers.PLAYER), slim);
            if (slim) ghostSlim = model;
            else ghostWide = model;
        }
        model.young = false;
        model.setAllVisible(true);
        var ps = new com.mojang.blaze3d.vertex.PoseStack();
        ps.last().pose().set(m);
        ps.translate(p0.x + travel.x * 0.35f * e, p0.y, p0.z + travel.z * 0.35f * e);
        float yaw = (float) Math.toDegrees(Math.atan2(-travel.x, travel.z));
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - yaw));
        // Squeezed thin across, about the gate's middle.
        ps.translate(0, 1.05f, 0);
        ps.scale(1 - 0.96f * e, 1 - 0.12f * e, 1 - 0.7f * e);
        ps.translate(0, -1.05f, 0);
        ps.scale(-1, -1, 1);
        ps.translate(0, -1.501f, 0);
        var type = net.minecraft.client.renderer.RenderType.entityTranslucentEmissive(skin.texture());
        int alpha = Math.round(190 * (1 - e));
        // PORT(1.20.1): float RGBA instead of a packed ARGB int.
        model.renderToBuffer(ps, buffers.getBuffer(type), 0xF000F0, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                (170 + Math.round(85 * e)) / 255F, (130 + Math.round(110 * e)) / 255F, 1F, alpha / 255F);
        InfinityFx.end(buffers, type);
    }

    // ---------------------------------------------------------------- sounds and shakes

    private static void shake(Vec3 at, Vec3 eye, float strength, int ticks) {
        if (at.distanceTo(eye) < 16) CameraShakeState.kick(strength, ticks, 0);
    }

    private static void play(Vec3 at, SoundEvent sound, float volume, float pitch) {
        var level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }
}
