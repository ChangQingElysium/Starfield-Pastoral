package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.ElfBladeHands;
import com.stardew.craft.client.weapon.firstperson.ElfPixels;
import com.stardew.craft.entity.projectile.ElfBladeLeafEntity;
import java.util.ArrayDeque;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The elf blade's "moon-dew firefly blade": three slender jade leaves, each with a moon-white midrib
 * and a firefly bulb at its stalk, circle their caster (the server's {@link ElfBladeLeafEntity}s).
 *
 * <ul>
 * <li><b>Release:</b> the leaves wait in the blade while it is raised, then leave its point with a
 * moon-white flash at the push and swing out to their places on the orbit.</li>
 * <li><b>Orbit:</b> each leaf lies along its path, tipped and rocking a little, under a soft mint
 * light; its bulb glows yellow, blinking to its own beat; behind it a short dotted line of moonlight
 * pixels; now and then a firefly lifts off it.</li>
 * <li><b>Firing</b> (a basic hit sends one off): a flash where it leaves, then the leaf brightens and
 * spins along its flight, trailing a longer, brighter line and a streak of light.</li>
 * <li><b>End</b> (time out or cancel): the leaves left shrink and break into fireflies.</li>
 * </ul>
 *
 * <p>Presentation only: the server owns the leaves, their paths and their hits. The leaf bodies are
 * drawn even with special effects off; their light, trails and fireflies are not.
 */
public final class ElfLeafFx {
    private static final FxMesh LEAF = new FxMesh("elf_leaf"), LIT = new FxMesh("elf_leaf", "elf_leaf_lit");
    /** A leaf model block in world blocks: the leaf is about 0.4 long. */
    private static final float SIZE = 0.65f;
    /** The blade is pushed this long after the summon starts; then the leaves take this long to reach the orbit. */
    private static final double RELEASE_MS = 185, EMERGE_MS = 380;
    private static final int MOON = 0xFFFDF0, PALE = 0xE2F4D6, MINT = 0xAEE2B0, JADE = 0x72C69A, MINT_LIGHT = 0xC8F0C0,
            FIREFLY = 0xF6EE8A, FIREFLY_GREEN = 0xBFE268;

    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    /** When each caster's summon began (ms), for the release from the blade. */
    private static final Map<Integer, Double> CASTS = new HashMap<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    /** Where leaves hit lately: a leaf gone near one of these was spent, not dismissed. */
    private static final List<Hit> HITS = new ArrayList<>();
    private static double lastEndSound = -1e9;

    private ElfLeafFx() {}

    private static final class Track {
        final int id, index;
        final double born;
        final ArrayDeque<Point> trail = new ArrayDeque<>();
        Vec3 last;
        boolean orbiting = true;
        double seen, nextMote, launched = -1e9;
        /** Drawn this much above where the server has it (your own orbit in first person); eased away once fired. */
        double lift;
        @Nullable Vec3 from;

        Track(int id, int index, double born) {
            this.id = id;
            this.index = index;
            this.born = born;
            this.nextMote = born + 300 + 90 * index;
        }
    }

    private record Point(Vec3 at, double ms) {}

    /** A firefly: blinks to its own beat, drifts up and sideways, shrinking from a cross to a point. */
    private record Mote(Vec3 at, double born, double life, int i, double rise, double drift, double ph) {}

    /** A flash and a ring of light: a release, a launch or a leaf's end. */
    private record Burst(Vec3 at, double start, float size, boolean ring) {}

    private record Hit(Vec3 at, double ms) {}

    /** The summon of {@code caster} began: its leaves wait in the blade, then leave it. */
    public static void cast(int caster, double now) {
        CASTS.put(caster, now);
    }

    /** A leaf hit lands here: a leaf vanishing near it was spent. */
    public static void leafHit(Vec3 at, double now) {
        HITS.add(new Hit(at, now));
        if (HITS.size() > 16) com.stardew.craft.port.PortJava.removeFirst(HITS);
    }

    public static void clear() {
        TRACKS.clear();
        CASTS.clear();
        MOTES.clear();
        BURSTS.clear();
        HITS.clear();
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now, float partial, boolean effects) {
        var mc = Minecraft.getInstance();
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f view = new Vector3f(camera.getLookVector()).negate();
        Matrix4f m0 = pose.last().pose();
        List<Matrix4f> jade = new ArrayList<>(), lit = new ArrayList<>();
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>(), ring = new ArrayList<>(), streak = new ArrayList<>();
        List<Runnable> pixels = new ArrayList<>();
        VertexConsumer[] out = new VertexConsumer[1];
        CASTS.values().removeIf(t -> now - t > 1500);
        HITS.removeIf(h -> now - h.ms > 300);

        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof ElfBladeLeafEntity leaf) || !leaf.isAlive() || leaf.distanceToSqr(cam) > 48 * 48) continue;
            Track tr = TRACKS.computeIfAbsent(leaf.getId(), id -> new Track(id, leaf.getOrbitIndex(), now));
            tr.seen = now;
            LivingEntity owner = leaf.getOwner() instanceof LivingEntity o ? o : null;
            boolean orbiting = leaf.isOrbiting() && owner != null;
            Vec3 head, dir;
            if (orbiting) {
                // Your own orbit, seen from the eye, would run along the very bottom edge of the view: draw it a little higher.
                tr.lift = owner == mc.player && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == owner
                        ? owner.getEyeHeight() - 0.36 - owner.getBbHeight() * 0.6 : 0;
                Vec3 centre = owner.getPosition(partial).add(0, owner.getBbHeight() * 0.6 + tr.lift, 0);
                double time = level.getGameTime() - 1 + partial;
                head = centre.add(ElfBladeLeafEntity.orbitOffset(time, leaf.getOrbitIndex()));
                dir = centre.add(ElfBladeLeafEntity.orbitOffset(time + 0.25, leaf.getOrbitIndex())).subtract(head);
            } else {
                head = leaf.getPosition(partial).add(0, tr.lift * Math.max(0, 1 - (now - tr.launched) / 200), 0);
                dir = tr.last != null && head.distanceToSqr(tr.last) > 1.0E-6 ? head.subtract(tr.last) : leaf.getDeltaMovement();
            }
            // Fired: a flash where it leaves the orbit
            if (tr.orbiting && !orbiting) {
                tr.launched = now;
                BURSTS.add(new Burst(head, now, 0.3f, true));
                level.playLocalSound(head.x, head.y, head.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45f, 1.7f, false);
                level.playLocalSound(head.x, head.y, head.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.18f, 1.9f, false);
            }
            tr.orbiting = orbiting;
            // The release: hidden in the blade until the push, then swung out to the orbit
            Double cast = owner == null ? null : CASTS.get(owner.getId());
            float grow = 1;
            if (cast != null && tr.born - cast < 500 && now - cast < RELEASE_MS + EMERGE_MS) {
                double since = now - cast - RELEASE_MS;
                if (since < 0) {
                    tr.last = head;
                    continue;
                }
                if (tr.from == null) {
                    tr.from = bladeTip(owner, camera, now, partial);
                    if (tr.index == 0) BURSTS.add(new Burst(tr.from, now, 0.35f, false));
                }
                float q = (float) (since / EMERGE_MS), ease = easeOutBack(q);
                Vec3 from = tr.from;
                Vec3 to = head;
                // An arc: out and a little up, not a straight line
                double lift = Math.sin(Math.PI * Math.min(1, q)) * 0.25;
                head = from.add(to.subtract(from).scale(ease)).add(0, lift, 0);
                dir = to.subtract(from).add(0, 0.2, 0);
                grow = 0.4f + 0.6f * Math.min(1, q * 2);
            }
            tr.last = head;
            if (dir.lengthSqr() < 1.0E-8) dir = new Vec3(1, 0, 0);
            Vector3f along = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z).normalize();
            double life = now - tr.born;
            float pitch, roll;
            if (orbiting) {
                pitch = 0.18f + 0.08f * (float) Math.sin(life / 420 + tr.index * 2.1);
                roll = 0.35f * (float) Math.sin(life / 300 + tr.index * 1.7) - 0.4f;
            } else {
                pitch = 0;
                roll = (float) ((now - tr.launched) / 1000 * Math.PI * 4); // two turns a second about its length
            }
            Vector3f at = rel(head, cam);
            // A leaf brushing past the eye shrinks instead of filling the view
            grow *= 0.2f + 0.8f * near(at);
            Matrix4f frame = frame(at, along, pitch, roll, SIZE * grow);
            (orbiting ? jade : lit).add(frame);
            // Trail points: a short dotted moonlight line (longer and brighter once fired)
            tr.trail.addFirst(new Point(head, now));
            double keep = orbiting ? 240 : 320;
            while (!tr.trail.isEmpty() && now - tr.trail.getLast().ms > keep) tr.trail.removeLast();
            if (!effects) continue;
            // Where the bulb is: the stalk end of the leaf
            Vector3f bulb = new Vector3f(along).mul(-0.28f * SIZE * grow).add(at);
            boolean on = ElfPixels.lit(life, tr.id, 11);
            float g = orbiting ? 1 : 1.5f;
            float nearAt = near(at);
            glow.add(() -> SoftFx.billboard(out[0], m0, at, right, up, 0.36f * g, 0, MINT_LIGHT, 0.24f * g * nearAt));
            if (on) glow.add(() -> SoftFx.billboard(out[0], m0, bulb, right, up, 0.16f, 0, FIREFLY, 0.6f * nearAt));
            if (!orbiting) {
                Vector3f tail = new Vector3f(along).mul(-0.9f).add(at);
                streak.add(() -> SoftFx.streak(out[0], m0, tail, at, view, 0.16f, MINT_LIGHT, 0.5f * nearAt));
            }
            Vec3 prev = null;
            for (Point p : tr.trail) {
                if (prev != null && p.at.distanceToSqr(prev) < 0.07 * 0.07) continue;
                prev = p.at;
                float q = (float) ((now - p.ms) / keep);
                if (q < 0.08f) continue;
                int col = q < 0.3f ? (orbiting ? PALE : MOON) : q < 0.6f ? MINT : JADE;
                Vector3f c = rel(p.at, cam);
                float size = (orbiting ? 0.05f : 0.0625f) * (q < 0.6f ? 1 : 0.75f) * near(c);
                if (size < 0.01f) continue;
                pixels.add(() -> PixelCanvas.square(buffers, m0, c, right, up, size, col));
            }
            // Now and then a firefly lifts off an orbiting leaf
            if (orbiting && now >= tr.nextMote && MOTES.size() < 48) {
                tr.nextMote = now + 380 + 260 * PixelNoise.h32(tr.id, (int) (now / 50), 5);
                Vec3 b = head.add(bulb.x - at.x, bulb.y - at.y, bulb.z - at.z);
                MOTES.add(new Mote(b, now, 620 + 240 * PixelNoise.h32(tr.id, (int) now, 6), tr.id, 0.35, 0.18 * (PixelNoise.h32(tr.id, (int) now, 7) - 0.5),
                        PixelNoise.h32(tr.id, (int) now, 8) * 6.28));
            }
        }

        // Leaves that are gone: spent on a hit (that has its own burst) or dismissed — those break into fireflies
        Iterator<Track> it = TRACKS.values().iterator();
        while (it.hasNext()) {
            Track tr = it.next();
            if (tr.seen == now) continue;
            Entity e = level.getEntity(tr.id);
            if (e != null && !e.isRemoved()) {
                if (now - tr.seen > 5000) it.remove();
                continue;
            }
            it.remove();
            if (tr.last == null || now - tr.seen > 400) continue;
            boolean spent = !tr.orbiting && HITS.stream().anyMatch(h -> h.at.distanceToSqr(tr.last) < 2.5 * 2.5);
            if (spent) continue;
            BURSTS.add(new Burst(tr.last, now, 0.22f, false));
            for (int i = 0; i < 3; i++) {
                MOTES.add(new Mote(tr.last, now + 30 * i, 700 + 200 * PixelNoise.h32(tr.id, i, 9), tr.id * 7 + i, 0.45,
                        0.3 * (PixelNoise.h32(tr.id, i, 10) - 0.5), i * 2.1));
            }
            if (now - lastEndSound > 200) {
                lastEndSound = now;
                level.playLocalSound(tr.last.x, tr.last.y, tr.last.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.3f, 1.4f, false);
            }
        }

        // Leaf bodies first, by texture
        Matrix4f m = pose.last().pose();
        for (int k = 0; k < 2; k++) {
            List<Matrix4f> frames = k == 0 ? jade : lit;
            if (frames.isEmpty()) continue;
            FxMesh mesh = k == 0 ? LEAF : LIT;
            VertexConsumer o = mesh.begin(buffers);
            for (Matrix4f f : frames) mesh.part(o, m, f, "leaf", null, null, 1, 1, 1);
            mesh.end(buffers);
        }
        if (!effects) return;

        BURSTS.removeIf(b -> now - b.start > 260);
        for (Burst b : BURSTS) {
            double a = now - b.start;
            if (a < 0) continue;
            Vector3f c = rel(b.at, cam);
            float q = (float) (a / 260), nb = near(c);
            if (nb <= 0) continue;
            glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, b.size * 1.6f, 0, MINT_LIGHT, 0.45f * (1 - q) * nb));
            if (a < 90) flash.add(() -> SoftFx.billboard(out[0], m0, c, right, up, b.size, 0, MOON, 0.85f * (float) (1 - a / 90) * nb));
            if (b.ring) ring.add(() -> SoftFx.billboard(out[0], m0, c, right, up, b.size * (0.5f + 1.4f * q), 0, MINT, 0.55f * (1 - q) * nb));
        }
        MOTES.removeIf(mo -> now - mo.born > mo.life);
        for (Mote mo : MOTES) {
            double a = now - mo.born;
            if (a < 0 || !ElfPixels.lit(a, mo.i, 13)) continue;
            float q = (float) (a / mo.life);
            double s = 1 - Math.pow(1 - q, 1.6);
            Vec3 p = mo.at.add(mo.drift * q + Math.sin(a / 160 + mo.ph) * 0.06 * q, mo.rise * s, 0);
            Vector3f c = rel(p, cam);
            float nm = near(c), px = 0.0625f * nm;
            if (px < 0.01f) continue;
            int col = q < 0.7f ? FIREFLY : FIREFLY_GREEN;
            glow.add(() -> SoftFx.billboard(out[0], m0, c, right, up, 0.13f, 0, FIREFLY, 0.45f * (1 - q) * nm));
            pixels.add(() -> PixelCanvas.square(buffers, m0, c, right, up, px, col));
            if (q < 0.4f) {
                Vector3f dx = new Vector3f(right).mul(px), dy = new Vector3f(up).mul(px);
                for (Vector3f d : new Vector3f[] {dx, new Vector3f(dx).negate(), dy, new Vector3f(dy).negate()}) {
                    Vector3f cc = new Vector3f(c).add(d);
                    pixels.add(() -> PixelCanvas.square(buffers, m0, cc, right, up, px, FIREFLY_GREEN));
                }
            }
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

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }

    /** Where the blade's point is: the drawn tip in first person, else raised before the face. */
    private static Vec3 bladeTip(LivingEntity owner, Camera camera, double now, float partial) {
        var mc = Minecraft.getInstance();
        if (owner == mc.player && ElfBladeHands.drawsHand()) {
            Vector3f v = ElfBladeHands.tipView(now);
            if (v != null) {
                Vector3f w = camera.rotation().transform(v);
                return camera.getPosition().add(w.x, w.y, w.z);
            }
        }
        double yaw = Math.toRadians(owner.getViewYRot(partial));
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        return owner.getPosition(partial).add(fx * 0.5 - fz * 0.2, owner.getBbHeight() * 0.78, fz * 0.5 + fx * 0.2);
    }

    /** The leaf's frame: its length along {@code along} tipped up by {@code pitch}, rolled {@code roll} about itself. */
    private static Matrix4f frame(Vector3f pos, Vector3f along, float pitch, float roll, float scale) {
        Vector3f x0 = new Vector3f(along).normalize(), up = new Vector3f(0, 1, 0);
        if (Math.abs(x0.y) > 0.98f) up = new Vector3f(1, 0, 0);
        Vector3f side = new Vector3f(x0).cross(up).normalize();
        Vector3f y0 = new Vector3f(side).cross(x0).normalize();
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        Vector3f x = new Vector3f(x0).mul(cp).add(new Vector3f(y0).mul(sp));
        Vector3f y = new Vector3f(y0).mul(cp).sub(new Vector3f(x0).mul(sp));
        Vector3f z = new Vector3f(x).cross(y);
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
        Vector3f y2 = new Vector3f(y).mul(cr).add(new Vector3f(z).mul(sr));
        Vector3f z2 = new Vector3f(x).cross(y2);
        return FxMesh.frame(pos, x, y2, z2, scale);
    }

    /** Light and pixels give way right at the eye, so nothing passing the camera covers the view. */
    private static float near(Vector3f fromEye) {
        return (float) Math.max(0, Math.min(1, (fromEye.length() - 0.45) / 0.8));
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }

    private static float easeOutBack(float q) {
        q = Math.max(0, Math.min(1, q));
        float c = 1.4f;
        return 1 + (c + 1) * (float) Math.pow(q - 1, 3) + c * (float) Math.pow(q - 1, 2);
    }
}
