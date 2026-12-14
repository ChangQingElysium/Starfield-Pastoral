package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The insect head's two 3D bodies (昆虫头/设计.md, "mantis arm"), both built in Blockbench.
 * <ul>
 * <li>{@code insect_scythe}, a mantis's raptorial foreleg: coxa, a spined femur, the knee, and a spined tibia with a
 * hook that swings about the knee. The eye stance raises a pair at the caster's shoulders, folded like praying, and
 * they tremble until the stance ends or is spent; in first person they rise from the bottom corners. The empowered hit
 * throws a pair onto the target from either side: the tibiae swing open, then snap shut in 70 ms over it (in the flash
 * texture), hold, and open a little as they fade.</li>
 * <li>{@code insect_wing}, one side's wing: a hard elytron over a translucent membrane wing. A dash spreads a pair at
 * the dasher's back: the elytra lift, the membranes open and buzz; they follow the dasher for the dash's five ticks,
 * then stay, fold and fade. In first person only the membranes show, swept forward so they buzz at the edges of the
 * view.</li>
 * </ul>
 * Presentation only: the server owns the stance, the dash and every hit.
 */
public final class InsectSkillFx {
    private static final DendriteMesh SCYTHE = new DendriteMesh("insect_scythe", "insect_scythe_paint", "insect_scythe_flash");
    private static final DendriteMesh WING = new DendriteMesh("insect_wing", "insect_wing_paint");
    private static final float RAISE = 200, FOLD = 250, STANCE_CAP = 1600;
    private static final float STRIKE_MS = 620, WING_HOLD = 250, WING_FADE = 320;
    private static final Map<Integer, Stance> STANCES = new HashMap<>();
    private static final List<Strike> STRIKES = new ArrayList<>();
    private static final List<Wings> WINGS = new ArrayList<>();

    private static final class Stance {
        final double start;
        double end = -1;

        Stance(double start) {
            this.start = start;
        }
    }

    private record Strike(Supplier<Vec3> anchor, double start, float reach) {}

    private static final class Wings {
        final Supplier<Vec3> at;
        final double start;
        final Vector3f dir;
        final float size;
        final boolean own;
        @Nullable Vec3 fixed;

        Wings(Supplier<Vec3> at, double start, Vector3f dir, float size, boolean own) {
            this.at = at;
            this.start = start;
            this.dir = dir;
            this.size = size;
            this.own = own;
        }
    }

    private InsectSkillFx() {}

    /** The eye stance began: raise the caster's scythes. */
    public static void raise(int caster, double nowMs) {
        STANCES.put(caster, new Stance(nowMs));
    }

    /** The stance ended or was spent: fold them away. */
    public static void lower(int caster, double nowMs) {
        Stance s = STANCES.get(caster);
        if (s != null && s.end < 0) s.end = nowMs;
    }

    /** Scythes closing on {@code anchor} (the camera-facing side of the box) at {@code nowMs}; {@code reach} in blocks. */
    public static void strike(Supplier<Vec3> anchor, double nowMs, float reach) {
        if (STRIKES.size() > 8) com.stardew.craft.port.PortJava.removeFirst(STRIKES);
        STRIKES.add(new Strike(anchor, nowMs, reach));
    }

    /** A dash's wings at {@code at} (the dasher's feet), flying along {@code dir}; {@code own} for the local first-person dasher. */
    public static void wings(Supplier<Vec3> at, double nowMs, Vector3f dir, float size, boolean own) {
        if (WINGS.size() > 8) com.stardew.craft.port.PortJava.removeFirst(WINGS);
        WINGS.add(new Wings(at, nowMs, dir, size, own));
    }

    public static void clear() {
        STANCES.clear();
        STRIKES.clear();
        WINGS.clear();
    }

    private static int node(DendriteMesh mesh, String name) {
        for (int i = 0; i < mesh.nodeCount(); i++) if (mesh.nodeName(i).equals(name)) return i;
        return -1;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, float partial,
            double nowMs) {
        if (STANCES.isEmpty() && STRIKES.isEmpty() && WINGS.isEmpty()) return;
        Vec3 eye = camera.getPosition();
        Matrix4f m = pose.last().pose();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        var mc = Minecraft.getInstance();
        Vector3f worldUp = new Vector3f(0, 1, 0);
        // The eye stance: two folded scythes at the shoulders, trembling
        for (Iterator<Map.Entry<Integer, Stance>> it = STANCES.entrySet().iterator(); it.hasNext();) {
            var en = it.next();
            Stance s = en.getValue();
            Entity e = level.getEntity(en.getKey());
            double t = nowMs - s.start;
            if (s.end < 0 && t > STANCE_CAP) s.end = s.start + STANCE_CAP;
            double gone = s.end < 0 ? 0 : (nowMs - s.end) / FOLD;
            if (e == null || gone >= 1) {
                it.remove();
                continue;
            }
            Matrix4f[] base = SCYTHE.pose("idle", 0);
            if (base == null || t < 0) continue;
            boolean own = e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            double rise = Math.min(1, t / RAISE);
            rise = 1 - (1 - rise) * (1 - rise);
            float lift = (float) (rise * (1 - gone));
            double yaw = Math.toRadians(e.getViewYRot(partial));
            Vector3f fwd = new Vector3f((float) -Math.sin(yaw), 0, (float) Math.cos(yaw));
            Vector3f side = new Vector3f(fwd).cross(worldUp).normalize().negate();
            Vec3 feet = e.getPosition(partial);
            float sc = (own ? 0.024f : 0.03f) * (0.4f + 0.6f * lift);
            for (int k = -1; k <= 1; k += 2) {
                // First person: low in the corner, raised up and in; third person: at the shoulder, raised before the chest
                // first person: out at the bottom corners; third person: raised beside the shoulders so they show from behind too
                float out = own ? 0.54f : 0.44f, ahead = own ? 0.45f : 0.02f, high = own ? e.getEyeHeight() - 0.64f : e.getBbHeight() * 0.62f;
                float pitch = (float) Math.toRadians(own ? 60 : 70) * lift, inward = (float) Math.toRadians(own ? 10 : 4);
                Vector3f f = new Vector3f(fwd).mul((float) Math.cos(pitch)).add(new Vector3f(worldUp).mul((float) Math.sin(pitch)))
                        .add(new Vector3f(side).mul(-k * (float) Math.sin(inward))).normalize();
                Vector3f r = new Vector3f(worldUp).cross(f).normalize(), u = new Vector3f(f).cross(r).normalize();
                double tremble = 0.012 * Math.sin(t / 37.0 + k) * lift;
                Vec3 root = feet.add(side.x * k * out, high - 0.25 * (1 - lift) + tremble, side.z * k * out)
                        .add(fwd.x * ahead, 0, fwd.z * ahead);
                Matrix4f[] p = base.clone();
                SCYTHE.draw(buffers, 0, m, FxMesh.frame(rel(root, eye), r, u, f, sc), p, i -> true, 0xFFFFFF, (int) (255 * Math.min(1, lift * 1.5f)));
            }
        }
        // The empowered hit: a pair thrown onto the target, tibiae snapping shut
        int tibia = node(SCYTHE, "tibia");
        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext();) {
            Strike st = it.next();
            float t = (float) (nowMs - st.start);
            Vec3 a = t > STRIKE_MS ? null : st.anchor().get();
            if (a == null) {
                it.remove();
                continue;
            }
            Matrix4f[] base = SCYTHE.pose("idle", 0);
            if (base == null || t < 0) continue;
            // Thrown in 90 ms with the tibia wide; it snaps shut in 70 ms, holds, then opens a little as it fades
            float open;
            if (t < 90) open = 100;
            else if (t < 160) open = 100 * (1 - (t - 90) / 70f) * (1 - (t - 90) / 70f) - 6 * (float) Math.sin(Math.PI * (t - 90) / 70);
            else if (t < 380) open = 0;
            else open = 25 * (t - 380) / (STRIKE_MS - 380);
            float in = Math.min(1, t / 90f);
            int alpha = t < 380 ? 255 : (int) (255 * (1 - (t - 380) / (STRIKE_MS - 380)));
            float sc = st.reach() / 19f;
            Vector3f at = rel(a, eye);
            for (int k = -1; k <= 1; k += 2) {
                // From up and out to the side, reaching down and in past the target like a Λ; the spined side faces in
                Vector3f root = new Vector3f(at).add(new Vector3f(right).mul(k * st.reach() * (1.0f + 0.5f * (1 - in))))
                        .add(new Vector3f(up).mul(st.reach() * (0.85f + 0.4f * (1 - in))));
                Vector3f aim = new Vector3f(at).sub(new Vector3f(up).mul(st.reach() * 0.3f));
                Vector3f f = new Vector3f(aim).sub(root).normalize();
                Vector3f inside = new Vector3f(at).add(new Vector3f(up).mul(st.reach() * 0.2f)).sub(root);
                Vector3f u = inside.sub(new Vector3f(f).mul(inside.dot(f))).normalize().negate();
                Vector3f r = new Vector3f(u).cross(f).normalize();
                Matrix4f[] p = base.clone();
                if (tibia >= 0) p[tibia] = new Matrix4f(base[tibia]).rotateX((float) Math.toRadians(-open));
                SCYTHE.draw(buffers, t >= 90 && t < 260 ? 1 : 0, m, FxMesh.frame(root, r, u, f, sc), p, i -> true, 0xFFFFFF, alpha);
            }
        }
        // A dash: elytra lifted, membranes buzzing; they follow the dasher, then stay, fold and fade
        int shell = node(WING, "shell"), mem = node(WING, "mem");
        for (Iterator<Wings> it = WINGS.iterator(); it.hasNext();) {
            Wings w = it.next();
            float t = (float) (nowMs - w.start);
            if (t > WING_HOLD + WING_FADE) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            Vec3 p = w.fixed;
            if (p == null) {
                p = w.at.get();
                if (p == null) {
                    it.remove();
                    continue;
                }
                if (t >= WING_HOLD) w.fixed = p;
            }
            Matrix4f[] base = WING.pose("idle", 0);
            if (base == null) continue;
            float fade = t < WING_HOLD ? 1 : 1 - (t - WING_HOLD) / WING_FADE;
            float spread = Math.min(1, t / 80f) * (0.55f + 0.45f * fade);
            boolean own = w.own && t < WING_HOLD && mc.options.getCameraType().isFirstPerson();
            Vector3f lateral = new Vector3f(w.dir).cross(worldUp).normalize();
            float sc = (own ? 0.5f : 1.15f) * w.size / 27f * (0.5f + 0.5f * spread);
            double period = 60 / w.size;
            float buzz = (float) (Math.sin(t / period * 2 * Math.PI) * Math.toRadians(28) * fade);
            for (int k = -1; k <= 1; k += 2) {
                // Swept back and up from the shoulders; in first person swept forward into the edges of the view
                float sweep = (float) Math.toRadians(own ? -55 : 28);
                Vector3f r = new Vector3f(lateral).mul(k * (float) Math.cos(sweep)).add(new Vector3f(w.dir).mul(-(float) Math.sin(sweep)))
                        .add(0, own ? 0.18f : 0.36f, 0).normalize();
                Vector3f f = new Vector3f(w.dir).negate();
                f.sub(new Vector3f(r).mul(f.dot(r))).normalize();
                Vector3f u = new Vector3f(f).cross(r).normalize().mul(k);
                // first person: out at the sides and low, so the wings come in from the edges instead of filling the view
                double out = own ? 0.42 : 0.14, ahead = own ? 0.45 : -0.12;
                Vec3 root = p.add(lateral.x * k * out, own ? 1.05 : 1.25, lateral.z * k * out).add(w.dir.x * ahead, 0, w.dir.z * ahead);
                Matrix4f[] q = base.clone();
                if (shell >= 0) q[shell] = new Matrix4f(base[shell]).rotateZ((float) Math.toRadians(32) * spread).rotateY((float) Math.toRadians(-14) * spread);
                if (mem >= 0) q[mem] = new Matrix4f(base[mem]).rotateZ(buzz).rotateY((float) Math.toRadians(-8) * (1 - spread));
                // first person shows only the membranes: the elytra that close would be heavy blocks at the edges of the view
                WING.draw(buffers, 0, m, FxMesh.frame(rel(root, eye), r, u, f, sc), q, i -> !own || i != shell, 0xFFFFFF,
                        (int) (255 * Math.min(1, fade * 1.4f)));
            }
        }
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }
}
