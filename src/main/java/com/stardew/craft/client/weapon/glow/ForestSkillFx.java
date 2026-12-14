package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.ForestSwordHands;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The forest blessing: a few small leaves stay with the caster for its four seconds. They pop off
 * the sword one by one and settle into an orbit about the waist and chest, each at its own height
 * and pace, rocking as they go. Each heal the server confirms draws the leaf nearest the caster's
 * front into the chest, where it breaks into motes ({@link HealBoard}), and a new leaf grows in its
 * place. Late in the blessing the leaves turn; when it ends they stop and tumble down, browning, and
 * are gone. A hit with the cut brings seven brighter leaves and two at each heal. Presentation
 * only: every heal, and when it ends, is the server's.
 */
public final class ForestSkillFx {
    private static final FxMesh LEAF = new FxMesh("forest_leaf");
    private static final FxMesh BRIGHT = new FxMesh("forest_leaf", "forest_leaf_bright");
    private static final FxMesh AUTUMN = new FxMesh("forest_leaf", "forest_leaf_autumn");
    /** A model leaf is half a block long; drawn at 0.4. */
    private static final float SIZE = 0.8f, RADIUS = 0.7f;
    private static final float ORBIT_MS = 2500, POP_MS = 220, FLY_MS = 170, REGROW_MS = 300, GROW_MS = 140;
    /** The first leaf leaves the sword this long after the blessing starts; the last, this much later. */
    private static final float POP_AT = 90, POP_SPREAD = 260;
    private static final float TAU = (float) (Math.PI * 2);

    private static final Map<Integer, Blessing> ACTIVE = new HashMap<>();
    private static final List<Flyer> FLYING = new ArrayList<>();
    private static final List<Faller> FALLING = new ArrayList<>();
    private static final List<HealBoard> BOARDS = new ArrayList<>();
    /** Pollen and dust: one pixel each, left behind by the leaves. */
    private static final List<Mote> MOTES = new ArrayList<>();
    /** Light where a leaf met the chest. */
    private static final List<Pulse> PULSES = new ArrayList<>();
    /** The ground light dying out after the blessing. */
    private static final List<Afterglow> AFTERGLOWS = new ArrayList<>();
    /** Lime, the leaves' light; butter and cream for heals; gold once they turn. */
    private static final int LIME = 0xB8E070, BUTTER = 0xF3E996, CREAM = 0xFFFCE4, GOLD = 0xE8C060, SPRING = 0x86C858;

    private ForestSkillFx() {}

    private static final class Slot {
        final int index;
        /** When this slot's leaf starts to show; a regrown leaf grows in place instead of popping off the sword. */
        double born;
        boolean popped = true;

        Slot(int index, double born) {
            this.index = index;
            this.born = born;
        }
    }

    private static final class Blessing {
        final int caster, seed;
        final long castTick;
        final double start, length;
        final double[] lastMote;
        final boolean empowered;
        final Slot[] slots;
        @Nullable Vec3 centre;
        float yaw;
        boolean popSound;
        int heals;

        Blessing(int caster, long castTick, double start, double length, boolean empowered) {
            this.caster = caster;
            this.castTick = castTick;
            this.start = start;
            this.length = length;
            this.empowered = empowered;
            this.seed = caster * 977 + (int) (start / 50);
            int n = empowered ? 7 : 5;
            slots = new Slot[n];
            for (int i = 0; i < n; i++) slots[i] = new Slot(i, start + POP_AT + POP_SPREAD * i / (n - 1));
            lastMote = new double[n];
        }

        boolean autumn(double now) {
            return now >= start + length - 800;
        }

        /** 0..1: the ground light fading in over the first 300 ms. */
        float shown(double now) {
            return (float) Math.max(0, Math.min(1, (now - start) / 300));
        }

        float phase(int i) {
            return TAU * i / slots.length + 0.5f * (h32(i, seed, 1) - 0.5f);
        }

        float pace(int i) {
            return 0.92f + 0.16f * h32(i, seed, 2);
        }

        /** Feet to leaf: waist to chest, spread so neighbours differ. */
        float height(int i) {
            return 0.8f + 0.55f * (float) ((i * 0.618 + 0.1 * h32(i, seed, 4)) % 1.0);
        }

        float angle(int i, double now) {
            return phase(i) + TAU * (float) ((now - start) / ORBIT_MS) * pace(i);
        }

        Vec3 orbit(int i, double now) {
            float th = angle(i, now), r = RADIUS + 0.06f * (h32(i, seed, 3) - 0.5f);
            double bob = 0.06 * Math.sin(now / 1000 * TAU * 0.7 + i * 1.3);
            return centre.add(r * Math.cos(th), height(i) + bob, r * Math.sin(th));
        }

        /** The blessing turns autumn leaf by leaf over its last 0.8 s. */
        FxMesh mesh(int i, double now) {
            double turn = start + length - 800 + 700 * h32(i, seed, 5);
            return now >= turn ? AUTUMN : empowered ? BRIGHT : LEAF;
        }
    }

    /** A leaf drawn into the chest at a heal. */
    private record Flyer(int caster, Vec3 from, double start, FxMesh mesh, float spin, boolean sound, boolean empowered,
            float scale) {}

    private record Mote(Vec3 at, double born, double life, boolean gold, float drift) {}

    private record Pulse(int caster, double start, boolean empowered) {}

    private record Afterglow(Vec3 centre, double start, boolean gold, boolean empowered) {}

    /** A leaf falling after the blessing ends. */
    private record Faller(Vec3 from, double start, double life, Vector3f out, float phase, float spin, float yaw) {}

    // ---------------------------------------------------------------- events

    /** The blessing began for {@code caster}: {@code lengthMs} long, {@code empowered} when its cut struck. */
    public static void start(int caster, long castTick, boolean empowered, double lengthMs, double now) {
        Blessing old = ACTIVE.remove(caster);
        if (old != null) drop(old, now, true);
        if (ACTIVE.size() >= 32) return;
        ACTIVE.put(caster, new Blessing(caster, castTick, now, lengthMs, empowered));
    }

    /** A heal landed: the leaf (two when empowered) nearest the caster's front flies into the chest. */
    public static void heal(int caster, boolean empowered, double now) {
        Blessing b = ACTIVE.get(caster);
        if (b == null || b.centre == null) return;
        int want = b.empowered || empowered ? 2 : 1;
        double fx = -Math.sin(Math.toRadians(b.yaw)), fz = Math.cos(Math.toRadians(b.yaw));
        float front = (float) Math.atan2(fz, fx);
        boolean sound = true;
        for (int k = 0; k < want; k++) {
            Slot best = null;
            float bestD = Float.MAX_VALUE;
            for (Slot s : b.slots) {
                if (now < s.born + (s.popped ? POP_MS : GROW_MS)) continue;
                float d = Math.abs(wrap(b.angle(s.index, now) - front));
                if (d < bestD) {
                    bestD = d;
                    best = s;
                }
            }
            if (best == null) break;
            FLYING.add(new Flyer(caster, b.orbit(best.index, now), now, b.mesh(best.index, now),
                    (h32(b.heals, best.index, b.seed) - 0.5f) * 14, sound, b.empowered || empowered, 1));
            if (sound) {
                BOARDS.add(new HealBoard(caster, now + FLY_MS, b.seed + b.heals * 31, b.empowered || empowered));
                PULSES.add(new Pulse(caster, now + FLY_MS, b.empowered || empowered));
            }
            sound = false;
            best.born = now + FLY_MS + REGROW_MS;
            best.popped = false;
        }
        b.heals++;
    }

    /** The blessing cast at {@code castTick} ended; before its time the leaves fall faster. */
    public static void end(int caster, long castTick, double now) {
        Blessing b = ACTIVE.get(caster);
        if (b == null || b.castTick != castTick) return;
        ACTIVE.remove(caster);
        drop(b, now, now < b.start + b.length - 150);
    }

    private static void drop(Blessing b, double now, boolean cut) {
        if (b.centre == null) return;
        boolean any = false;
        for (Slot s : b.slots) {
            if (now < s.born + 40) continue;
            int i = s.index;
            float th = b.angle(i, now);
            Vector3f out = new Vector3f((float) Math.cos(th), 0, (float) Math.sin(th));
            double life = (cut ? 450 : 900) * (0.8 + 0.4 * h32(i, b.seed, 7));
            FALLING.add(new Faller(b.orbit(i, now), now, life, out, h32(i, b.seed, 8) * TAU,
                    (h32(i, b.seed, 9) - 0.5f) * 9, th));
            any = true;
            // A puff of dust as it lets go
            Vec3 at = b.orbit(i, now);
            for (int k = 0; k < 3; k++) {
                MOTES.add(new Mote(at.add((h32(i, k, b.seed + 21) - 0.5) * 0.15, (h32(i, k, b.seed + 22) - 0.5) * 0.1,
                        (h32(i, k, b.seed + 23) - 0.5) * 0.15), now + 30 * k, 420, true, 0.25f));
            }
        }
        AFTERGLOWS.add(new Afterglow(b.centre, now, b.autumn(now), b.empowered));
        var mc = Minecraft.getInstance();
        if (any && mc.level != null && mc.player != null && mc.player.position().distanceToSqr(b.centre) < 32 * 32) {
            mc.level.playLocalSound(b.centre.x, b.centre.y + 1, b.centre.z, SoundEvents.AZALEA_LEAVES_BREAK,
                    SoundSource.PLAYERS, 0.4f, cut ? 1.0f : 1.2f, false);
        }
    }

    public static void clear() {
        ACTIVE.clear();
        FLYING.clear();
        FALLING.clear();
        BOARDS.forEach(KnifeBoard::close);
        BOARDS.clear();
        MOTES.clear();
        PULSES.clear();
        AFTERGLOWS.clear();
    }


    // ---------------------------------------------------------------- drawing

    private record Draw(FxMesh mesh, Matrix4f frame, int tint) {}

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now, float partial) {
        var mc = Minecraft.getInstance();
        Vec3 cam = camera.getPosition();
        List<Draw> draws = new ArrayList<>();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(camera.getLookVector()).negate();
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), ring = new ArrayList<>(), streak = new ArrayList<>();
        Matrix4f m0 = pose.last().pose();
        VertexConsumer[] out = new VertexConsumer[1];
        Iterator<Blessing> it = ACTIVE.values().iterator();
        while (it.hasNext()) {
            Blessing b = it.next();
            Entity caster = level.getEntity(b.caster);
            if (caster != null && caster.isAlive()) {
                b.centre = caster.getPosition(partial);
                b.yaw = caster.getViewYRot(partial);
            }
            // No end heard (the caster left, or the packet was lost): let them fall anyway.
            if (now > b.start + b.length + 150 || caster == null || !caster.isAlive()) {
                it.remove();
                drop(b, now, false);
                continue;
            }
            if (b.centre == null || b.centre.distanceToSqr(cam) > 48 * 48) continue;
            // The ground: a ring spreading as the blessing takes, then a lime pool underfoot that brightens at heals
            Vector3f feet = rel(b.centre.add(0, 0.03, 0), cam);
            double since = now - b.start;
            int tone = b.autumn(now) ? GOLD : LIME;
            if (since < 380) {
                float q = (float) (since / 380), rr = 0.3f + 1.0f * (1 - (1 - q) * (1 - q));
                ring.add(() -> SoftFx.quad(out[0], m0, feet, new Vector3f(rr, 0, 0), new Vector3f(0, 0, rr), LIME, 0.55f * (1 - q)));
            }
            float boost = heat(b.caster, now);
            float pool = (b.empowered ? 0.24f : 0.17f) * b.shown(now) + 0.3f * boost;
            float breathe = 1 + 0.08f * (float) Math.sin(now / 1000 * TAU * 0.6);
            glow.add(() -> SoftFx.quad(out[0], m0, feet, new Vector3f(1.0f * breathe, 0, 0), new Vector3f(0, 0, 1.0f * breathe), tone, pool));
            ring.add(() -> SoftFx.quad(out[0], m0, feet, new Vector3f(RADIUS + 0.12f, 0, 0), new Vector3f(0, 0, RADIUS + 0.12f), tone,
                    (0.16f + 0.25f * boost) * b.shown(now)));
            if (!b.popSound && now >= b.start + POP_AT) {
                b.popSound = true;
                level.playLocalSound(b.centre.x, b.centre.y + 1.2, b.centre.z, SoundEvents.AZALEA_LEAVES_PLACE,
                        SoundSource.PLAYERS, 0.35f, 1.4f, false);
            }
            for (Slot s : b.slots) {
                double age = now - s.born;
                if (age < 0) continue;
                int i = s.index;
                Vec3 at = b.orbit(i, now);
                float scale = 1;
                if (s.popped && age < POP_MS) {
                    float q = easeOutBack((float) (age / POP_MS));
                    Vec3 from = swordAt(caster, camera, now, partial);
                    at = from.add(at.subtract(from).scale(q));
                    scale = 0.35f + 0.65f * Math.min(1.05f, q);
                    // Off the sword: a flash there and a streak of light behind the leaf
                    Vector3f sword = rel(from, cam), leaf = rel(at, cam);
                    float fl = (float) Math.max(0, 1 - age / 120), st = (float) (1 - age / POP_MS);
                    if (fl > 0) flash.add(() -> SoftFx.billboard(out[0], m0, sword, right, up, 0.16f, 0, CREAM, 0.8f * fl));
                    streak.add(() -> SoftFx.streak(out[0], m0, sword, leaf, view, 0.05f, BUTTER, 0.55f * st));
                } else if (!s.popped && age < GROW_MS) {
                    scale = Math.max(0, easeOutBack((float) (age / GROW_MS)));
                }
                float th = b.angle(i, now);
                Vector3f tangent = new Vector3f((float) -Math.sin(th), 0, (float) Math.cos(th));
                // Each leaf glows faintly and sheds pollen along its path
                Vector3f lp = rel(at, cam);
                float gs = 0.2f * scale, ga = (b.empowered ? 0.42f : 0.32f) * (0.85f + 0.15f * (float) Math.sin(now / 140 + i * 2.3));
                int gc = b.mesh(i, now) == AUTUMN ? GOLD : LIME;
                glow.add(() -> SoftFx.billboard(out[0], m0, lp, right, up, gs, 0, gc, ga));
                if (now - b.lastMote[i] > 85 && MOTES.size() < 400) {
                    b.lastMote[i] = now;
                    int k = (int) (now / 85);
                    MOTES.add(new Mote(at.add((h32(i, k, b.seed + 11) - 0.5) * 0.08, (h32(i, k, b.seed + 12) - 0.5) * 0.08,
                            (h32(i, k, b.seed + 13) - 0.5) * 0.08), now, 380 + 160 * h32(i, k, b.seed + 14), gc == GOLD, 0.12f));
                }
                float pitch = 0.25f * (float) Math.sin(now * 0.0041 + i), roll = 0.5f * (float) Math.sin(now * 0.0069 + i * 1.7);
                draws.add(new Draw(b.mesh(i, now), frame(rel(at, cam), tangent, pitch, roll, SIZE * scale), 0xFFFFFF));
            }
        }
        // Leaves flying in
        Iterator<Flyer> fl = FLYING.iterator();
        while (fl.hasNext()) {
            Flyer f = fl.next();
            float q = (float) ((now - f.start) / FLY_MS);
            Entity caster = level.getEntity(f.caster);
            if (q >= 1 || caster == null) {
                if (f.sound && caster != null && mc.player != null && caster.distanceToSqr(mc.player) < 32 * 32) {
                    Vec3 p = caster.position();
                    level.playLocalSound(p.x, p.y + 1.1, p.z, SoundEvents.AZALEA_LEAVES_FALL, SoundSource.PLAYERS, 0.5f, 1.2f, false);
                    level.playLocalSound(p.x, p.y + 1.1, p.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.12f,
                            f.empowered ? 1.9f : 1.6f, false);
                }
                fl.remove();
                continue;
            }
            Vec3 to = contact(caster, camera, partial);
            float e = q * q;
            Vec3 at = f.from.add(to.subtract(f.from).scale(e));
            Vector3f dir = rel(to, cam).sub(rel(f.from, cam));
            if (dir.lengthSquared() < 1e-6f) dir.set(1, 0, 0);
            dir.y = 0;
            if (dir.lengthSquared() < 1e-6f) dir.set(1, 0, 0);
            dir.normalize();
            draws.add(new Draw(f.mesh, frame(rel(at, cam), dir, 0.4f * q, f.spin * q, SIZE * (1 - 0.45f * q)), 0xFFFFFF));
            Vector3f head = rel(at, cam), tail = rel(f.from.add(to.subtract(f.from).scale(Math.max(0, e - 0.35f))), cam);
            float self = firstPersonSelf(caster) ? 0.5f : 1;
            streak.add(() -> SoftFx.streak(out[0], m0, tail, head, view, 0.07f * self, BUTTER, 0.7f));
            glow.add(() -> SoftFx.billboard(out[0], m0, head, right, up, 0.2f * self, 0, LIME, 0.5f));
        }
        // Leaves falling
        Iterator<Faller> fa = FALLING.iterator();
        while (fa.hasNext()) {
            Faller f = fa.next();
            float q = (float) ((now - f.start) / f.life);
            if (q >= 1) {
                fa.remove();
                continue;
            }
            if (f.from.distanceToSqr(cam) > 48 * 48) continue;
            float sec = (float) ((now - f.start) / 1000);
            float sway = 0.12f * (float) Math.sin(sec * 9 + f.phase);
            Vector3f tangent = new Vector3f(-f.out.z, 0, f.out.x);
            Vec3 at = f.from.add(f.out.x * 0.25 * sec + tangent.x * sway, -(0.45 * sec + 0.35 * sec * sec),
                    f.out.z * 0.25 * sec + tangent.z * sway);
            // Shrinks away in three steps over its last fifth
            float scale = q < 0.8f ? 1 : q < 0.87f ? 0.66f : q < 0.94f ? 0.33f : 0;
            if (scale <= 0) continue;
            Vector3f head = new Vector3f(tangent).rotateY(f.spin * sec * 0.3f);
            int tint = lerpRgb(0xFFFFFF, 0x9C7A5A, Math.min(1, q * 1.3f));
            draws.add(new Draw(AUTUMN, frame(rel(at, cam), head, 1.0f * (float) Math.sin(sec * 5 + f.phase), f.spin * sec,
                    SIZE * scale), tint));
            Vector3f fp = rel(at, cam);
            float fallGlow = 0.3f * (1 - q);
            glow.add(() -> SoftFx.billboard(out[0], m0, fp, right, up, 0.18f, 0, GOLD, fallGlow));
        }
        // Heal pulses: a warm flash where the leaf met the chest, a ring opening from it
        PULSES.removeIf(p -> now - p.start > 400);
        for (Pulse p : PULSES) {
            double a = now - p.start;
            Entity caster = level.getEntity(p.caster);
            if (a < 0 || caster == null) continue;
            boolean self = firstPersonSelf(caster);
            float k = self ? 0.4f : 1;
            Vector3f c = rel(contact(caster, camera, partial), cam);
            float q = (float) (a / 300), big = p.empowered ? 1.2f : 1;
            glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.5f * k * big, 0, BUTTER, 0.75f * (float) Math.exp(-a / 110)));
            if (a < 90) flash.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.22f * k * big, 0, CREAM, 0.9f * (float) (1 - a / 90)));
            if (q < 1) ring.add(() -> SoftFx.billboard(out[0], m0, c, right, up, (0.12f + 0.5f * q) * k * big, 0, LIME,
                    0.6f * (1 - q)));
        }
        // The ground light after the end
        AFTERGLOWS.removeIf(g -> now - g.start > 450);
        for (Afterglow g : AFTERGLOWS) {
            float q = (float) ((now - g.start) / 450);
            Vector3f feet = rel(g.centre.add(0, 0.03, 0), cam);
            int tone = g.gold ? GOLD : LIME;
            float a = (g.empowered ? 0.24f : 0.17f) * (1 - q);
            glow.add(() -> SoftFx.quad(out[0], m0, feet, new Vector3f(1.0f, 0, 0), new Vector3f(0, 0, 1.0f), tone, a));
        }
        if (!draws.isEmpty()) {
            Matrix4f m = pose.last().pose();
            for (FxMesh mesh : new FxMesh[] {LEAF, BRIGHT, AUTUMN}) {
                VertexConsumer o = null;
                for (Draw d : draws) {
                    if (d.mesh != mesh) continue;
                    if (o == null) o = mesh.begin(buffers);
                    mesh.part(o, m, d.frame, "leaf", null, null, 1, 1, 1, d.tint);
                }
                if (o != null) mesh.end(buffers);
            }
        }
        batch(buffers, SoftFx.Sprite.GLOW, glow, out);
        batch(buffers, SoftFx.Sprite.RING, ring, out);
        batch(buffers, SoftFx.Sprite.STREAK, streak, out);
        batch(buffers, SoftFx.Sprite.FLASH, flash, out);
        // Pollen: hard pixels drifting down, cream to butter to lime (or straw to ochre once turned)
        MOTES.removeIf(mo -> now - mo.born > mo.life);
        if (!MOTES.isEmpty()) {
            for (Mote mo : MOTES) {
                double a = now - mo.born;
                if (a < 0 || mo.at.distanceToSqr(cam) > 48 * 48) continue;
                float q = (float) (a / mo.life);
                Vector3f c = rel(mo.at.add(0, -mo.drift * a / 1000, 0), cam);
                int col = mo.gold ? (q < 0.4f ? 0xF3E996 : q < 0.75f ? 0xDCCB6A : 0xB5973E)
                        : (q < 0.3f ? CREAM : q < 0.65f ? BUTTER : 0xCFE06C);
                PixelCanvas.square(buffers, m0, c, right, up, q < 0.6f ? 0.0625f : 0.04f, col);
            }
            buffers.endBatch(PixelCanvas.squares());
        }
        KnifeBoard.renderWorld(BOARDS, pose, buffers, camera, now, false);
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }

    /** 0..1: how lately a heal of {@code caster} landed. */
    private static float heat(int caster, double now) {
        float h = 0;
        for (Pulse p : PULSES) {
            double a = now - p.start;
            if (p.caster == caster && a >= 0 && a < 400) h = Math.max(h, (float) Math.exp(-a / 140));
        }
        return h;
    }

    /** The leaf's frame: its length along {@code along} tipped up by {@code pitch}, rolled {@code roll} about itself. */
    private static Matrix4f frame(Vector3f pos, Vector3f along, float pitch, float roll, float scale) {
        Vector3f x0 = new Vector3f(along).normalize(), up = new Vector3f(0, 1, 0);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        Vector3f x = new Vector3f(x0).mul(cp).add(new Vector3f(up).mul(sp));
        Vector3f y = new Vector3f(up).mul(cp).sub(new Vector3f(x0).mul(sp));
        Vector3f z = new Vector3f(x).cross(y);
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
        Vector3f y2 = new Vector3f(y).mul(cr).add(new Vector3f(z).mul(sr));
        Vector3f z2 = new Vector3f(x).cross(y2);
        return FxMesh.frame(pos, x, y2, z2, scale);
    }

    /** Where the sword is: the drawn tip in first person, else held upright before the chest. */
    private static Vec3 swordAt(@Nullable Entity caster, Camera camera, double now, float partial) {
        var mc = Minecraft.getInstance();
        if (caster == mc.player && ForestSwordHands.drawsHand()) {
            Vector3f view = ForestSwordHands.tipView(now);
            if (view != null) {
                Vector3f w = camera.rotation().transform(view);
                return camera.getPosition().add(w.x, w.y, w.z);
            }
        }
        if (caster == null) return camera.getPosition();
        double yaw = Math.toRadians(caster.getViewYRot(partial));
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        return caster.getPosition(partial).add(fx * 0.45 - fz * 0.15, 1.25, fz * 0.45 + fx * 0.15);
    }

    /**
     * Where a leaf meets the chest. Your own chest is out of sight in first person, so there the
     * leaf comes to the lower middle of the view instead.
     */
    static Vec3 contact(@Nullable Entity caster, Camera camera, float partial) {
        var mc = Minecraft.getInstance();
        if (caster == null) return camera.getPosition();
        if (firstPersonSelf(caster)) {
            Vector3f look = camera.getLookVector(), up = camera.getUpVector();
            return camera.getPosition().add(look.x * 1.05 - up.x * 0.42, look.y * 1.05 - up.y * 0.42, look.z * 1.05 - up.z * 0.42);
        }
        double yaw = Math.toRadians(caster.getViewYRot(partial));
        return caster.getPosition(partial).add(-Math.sin(yaw) * 0.25, 1.1, Math.cos(yaw) * 0.25);
    }

    static boolean firstPersonSelf(Entity caster) {
        var mc = Minecraft.getInstance();
        return caster == mc.player && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == caster;
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    private static float wrap(float a) {
        a %= TAU;
        if (a > Math.PI) a -= TAU;
        if (a < -Math.PI) a += TAU;
        return a;
    }

    private static float easeOutBack(float q) {
        q = Math.max(0, Math.min(1, q));
        float c = 1.6f;
        return 1 + (c + 1) * (float) Math.pow(q - 1, 3) + c * (float) Math.pow(q - 1, 2);
    }

    private static int lerpRgb(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    // ---------------------------------------------------------------- the motes

    /**
     * Where a leaf meets the chest it breaks into motes: a cream diamond flashes at the contact, three
     * leaf shards spring off and brighten away, and six motes (nine when empowered) rise about a
     * block, fast then slow, swaying, from a 2×2 cream-and-butter grain to one butter texel to one
     * lime, some blinking once on the way.
     *
     * <p>Mirrors {@code paintForestHeal} in {@code build/work/weapon-vfx-craft/preview/forest_paint.js};
     * its 32² board sits in the middle of this 64² one.
     */
    static final class HealBoard extends KnifeBoard {
        private static final int CX = 32, CY = 40;
        private static final String[][] SHARD = {{"23", ".4"}, {".3", "24"}, {"32", "4."}};
        private final int caster, seed;
        private final boolean empowered;
        private final List<double[]> motes = new ArrayList<>(), shards = new ArrayList<>();
        @Nullable private Vec3 lastOrigin;
        private float scale = 1;

        HealBoard(int caster, double start, int seed, boolean empowered) {
            super(start, false);
            this.caster = caster;
            this.seed = seed;
            this.empowered = empowered;
            int[] c = {0};
            java.util.function.DoubleSupplier r = () -> h32(seed, c[0]++, 171);
            for (int i = 0; i < (empowered ? 9 : 6); i++) {
                double x = (r.getAsDouble() - 0.5) * 14, rise = 8 + 10 * r.getAsDouble(), born = 20 + 60 * r.getAsDouble(),
                        life = 380 + 260 * r.getAsDouble(), sw = 1.5 + 2 * r.getAsDouble(), ph = r.getAsDouble() * 6.3;
                double blink = r.getAsDouble() < 0.4 ? 0.3 + 0.4 * r.getAsDouble() : -1;
                motes.add(new double[] {x, rise, born, life, sw, ph, blink});
            }
            for (int i = 0; i < 3; i++) {
                double an = -Math.PI / 2 + (i - 1) * 1.1 + (r.getAsDouble() - 0.5) * 0.4;
                double d = 4 + 2 * r.getAsDouble(), k = Math.floor(r.getAsDouble() * 3);
                shards.add(new double[] {Math.cos(an), Math.sin(an), d, k});
            }
        }

        @Override
        @Nullable
        Vec3 origin() {
            var mc = Minecraft.getInstance();
            Entity e = mc.level == null ? null : mc.level.getEntity(caster);
            if (e == null) return lastOrigin;
            Camera camera = mc.gameRenderer.getMainCamera();
            float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
            boolean self = firstPersonSelf(e);
            scale = self ? 0.4f : 1;
            Vec3 at = contact(e, camera, partial);
            // The contact is 8 texels under the board's middle.
            Vector3f up = self ? camera.getUpVector() : new Vector3f(0, 1, 0);
            double lift = 0.5 * scale;
            return lastOrigin = at.add(up.x * lift, up.y * lift, up.z * lift);
        }

        @Override
        float scale() {
            return scale;
        }

        @Override
        Vector3f cut() {
            return new Vector3f(1, 0, 0);
        }

        @Override
        float lifeMs() {
            return 740;
        }

        @Override
        int[] palette() {
            return com.stardew.craft.client.weapon.firstperson.ForestPixels.PAL;
        }

        @Override
        void paint(PixelGrid g, int t, double cutx, double cuty) {
            if (t < 60) {
                int r = t < 40 ? 1 : 0;
                for (int dy = -r; dy <= r; dy++) {
                    for (int dx = -r; dx <= r; dx++) {
                        if (Math.abs(dx) + Math.abs(dy) <= r) ForestHitBurst.put(g, CX + dx, CY + dy, dx != 0 || dy != 0 ? 1 : 0);
                    }
                }
            }
            if (t < 100) {
                double q = t / 100.0, e = 1 - Math.pow(1 - q, 2);
                for (double[] s : shards) {
                    double x = CX + s[0] * s[2] * e, y = CY + s[1] * s[2] * e;
                    String[] S = SHARD[(int) s[3]];
                    for (int r = 0; r < 2; r++) {
                        for (int c = 0; c < 2; c++) {
                            char ch = S[r].charAt(c);
                            if (ch == '.') continue;
                            ForestHitBurst.put(g, x + c, y + r, Math.max(0, ch - '0' - (int) Math.floor(q * 3)));
                        }
                    }
                }
            }
            for (double[] m : motes) {
                double ms = t - m[2];
                if (ms < 0 || ms >= m[3]) continue;
                double q = ms / m[3];
                if (m[6] > 0 && Math.abs(q - m[6]) < 0.035) continue;
                double y = CY - 1 - m[1] * (1 - Math.pow(1 - q, 2)), x = CX + m[0] + Math.sin(ms / 110 + m[5]) * m[4] * q;
                if (q < 0.3) {
                    ForestHitBurst.put(g, x, y, 0);
                    ForestHitBurst.put(g, x + 1, y, 1);
                    ForestHitBurst.put(g, x, y + 1, 1);
                    ForestHitBurst.put(g, x + 1, y + 1, 2);
                } else {
                    ForestHitBurst.put(g, x, y, q < 0.75 ? 1 : 2);
                }
            }
        }
    }
}
