package com.stardew.craft.client.weapon.glow;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The wind spire's wind-trace thrust, in the world. The dash carries a wind lance before the caster's chest
 * ({@code wind_lance}, two crossed fins of wind lines, hand-painted, turning about the line of the dash), a broken ring
 * of wind opening at the start; on arrival the lance flashes and its fins open out and thin away. When the dash leaves, two puffs of dust are kicked back from the
 * caster's feet. Behind the dasher the ground is scored with a wind lane: rows of short dashes along the path, white
 * where just cut, cooling to mint and sea-glass, the middle rows long and the outer rows short (ground texels). At
 * waist height two streams chase the dasher on either side, drawing in behind them. While Gale lasts (three seconds
 * after a hit) thin streams run off the heels as the caster moves.
 */
public final class WindSpireFx {
    private static final float T = 1 / 16f;
    private static final double LANE_LIFE = 700, CHASE_LIFE = 260, DUST_LIFE = 520, GALE_LIFE = 300;
    /** Lateral offsets of the lane's rows, in blocks, and how much of each 8-texel cell their dash fills. */
    private static final double[] ROWS = {-0.42, -0.21, 0, 0.21, 0.42};
    private static final int[] FILL = {3, 5, 7, 5, 3};

    private record Score(float x, float y, float z, float dx, float dz, double born, int row, boolean under) {}
    private record Puff(Vec3 at, Vec3 v, double born, double life, int tone, float size) {}
    private record Wisp(Vec3 at, double born, int tone, Vec3 in) {}

    /** One dash: the lane it scores and the two streams chasing it. */
    private static final class Dash {
        final int caster;
        final double start;
        final List<Score> lane = new ArrayList<>();
        final List<Wisp> chase = new ArrayList<>();
        Vec3 last;
        double groundY = Double.NaN;
        double along;
        int step;
        boolean open = true;

        Dash(int caster, Vec3 from, double start) {
            this.caster = caster;
            this.last = from;
            this.start = start;
        }

        void follow(Level level, Vec3 to, double now) {
            Vec3 seg = new Vec3(to.x - last.x, 0, to.z - last.z);
            double len = seg.horizontalDistance();
            if (len < T) return;
            Vec3 dir = seg.scale(1 / len), side = new Vec3(-dir.z, 0, dir.x);
            Entity actor = level.getEntity(caster);
            int n = (int) (len / T);
            for (int i = 0; i < n && lane.size() < 2400; i++) {
                Vec3 p = last.add(dir.scale(i * T));
                double born = now - 50 * (1 - (double) i / n);
                if (step++ % 4 == 0) {
                    var hit = actor == null ? null : WeaponGroundContact.find(level, actor, p.add(0, 0.6, 0));
                    groundY = hit == null ? Double.NaN : hit.getLocation().y;
                }
                int cell = (int) (along / T) % 8;
                along += T;
                // The two streams: one wisp every other texel, half a block out either side, at waist height
                if (i % 2 == 0 && chase.size() < 400) {
                    chase.add(new Wisp(p.add(side.scale(0.45)).add(0, 0.85, 0), born, 0, side.scale(-1)));
                    chase.add(new Wisp(p.add(side.scale(-0.45)).add(0, 0.95, 0), born, 1, side));
                }
                if (Double.isNaN(groundY) || Math.abs(groundY - p.y) > 1.2) continue;
                float y = (float) groundY + 0.03f;
                for (int r = 0; r < ROWS.length; r++) {
                    // Rows are staggered so the dashes do not line up across the lane
                    int c = (cell + r * 3) % 8;
                    if (c >= FILL[r]) continue;
                    Vec3 q = p.add(side.scale(ROWS[r]));
                    lane.add(new Score((float) q.x, y, (float) q.z, (float) dir.x, (float) dir.z, born, r, false));
                    if (r == 2 && c < 4) {
                        Vec3 u = q.add(side.scale(T));
                        lane.add(new Score((float) u.x, y - 0.002f, (float) u.z, (float) dir.x, (float) dir.z, born, r, true));
                    }
                }
            }
            last = last.add(dir.scale(n * T));
        }
    }

    private static final DendriteMesh LANCE = new DendriteMesh("wind_lance", "wind_lance_paint", "wind_lance_lit");
    private static final double BURST = 220, RING_LIFE = 320;
    /** Dust kicked back, hand-set per puff: speed and lift in tenths of their range. */
    private static final int[][] DUST = {{3, 6}, {8, 2}, {5, 9}, {1, 4}, {9, 7}, {6, 1}, {2, 8}, {7, 5}, {4, 3}, {10, 6}, {0, 9}, {6, 4}};

    /** The wind lance riding before a dasher, from the dash until it bursts on arrival. */
    private static final class Lance {
        final int caster;
        final Vec3 from;
        final Vector3f dir;
        final double start;
        double arrived = -1;

        Lance(int caster, Vec3 from, Vector3f dir, double start) {
            this.caster = caster;
            this.from = from;
            this.dir = dir;
            this.start = start;
        }
    }

    private static final List<Lance> LANCES = new ArrayList<>();
    private static final List<Dash> DASHES = new ArrayList<>();
    private static final List<Puff> PUFFS = new ArrayList<>();
    private static final List<Wisp> GALE = new ArrayList<>();

    private WindSpireFx() {}

    /** The dash leaves {@code from} towards {@code toward}: dust kicked back, and a lane starts following the dasher. */
    public static void dash(int caster, Vec3 from, Vec3 toward, double now) {
        Vec3 d = new Vec3(toward.x - from.x, 0, toward.z - from.z);
        if (d.lengthSqr() < 1e-4) return;
        d = d.normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 12 && PUFFS.size() < 160; i++) {
                int[] q = DUST[(i + (s + 1) * 5 + Math.floorMod(caster, 12)) % DUST.length];
                double h = q[0] / 10.0, k = q[1] / 10.0;
                Vec3 v = d.scale(-(0.05 + 0.04 * h)).add(side.scale(s * (0.03 + 0.03 * k))).add(0, 0.03 + 0.04 * k, 0);
                Vec3 at = from.add(side.scale(s * 0.18)).add(0, 0.08, 0);
                PUFFS.add(new Puff(at, v, now + i * 7, DUST_LIFE * (0.6 + 0.4 * h), i < 5 ? 0 : i < 9 ? 1 : 2,
                        i < 4 ? 4.0f : i < 8 ? 3.0f : 2.0f));
            }
        }
        DASHES.removeIf(x -> x.caster == caster);
        DASHES.add(new Dash(caster, from, now));
        LANCES.removeIf(l -> l.caster == caster);
        LANCES.add(new Lance(caster, from, new Vector3f((float) d.x, 0, (float) d.z), now));
    }

    /** The dash has arrived at {@code at}: the lane and the streams stop growing and cool off. */
    public static void arrive(int caster, Vec3 at, double now) {
        var level = Minecraft.getInstance().level;
        for (Dash x : DASHES) {
            if (x.caster != caster || !x.open) continue;
            if (level != null) x.follow(level, at, now);
            x.open = false;
        }
        for (Lance l : LANCES) if (l.caster == caster && l.arrived < 0) l.arrived = now;
    }

    public static boolean dashing(int caster) {
        for (Dash x : DASHES) if (x.caster == caster && x.open) return true;
        return false;
    }

    /** One tick of Gale on a moving caster: a wisp off each heel. */
    public static void gale(Entity caster, double now) {
        Vec3 v = caster.getDeltaMovement();
        if (v.horizontalDistanceSqr() < 0.002 || GALE.size() > 200) return;
        float yaw = (float) Math.toRadians(caster.getYRot());
        Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)).scale(0.2);
        Vec3 feet = caster.position().add(back);
        GALE.add(new Wisp(feet.add(side.scale(0.15)).add(0, 0.12, 0), now, 0, Vec3.ZERO));
        GALE.add(new Wisp(feet.add(side.scale(-0.15)).add(0, 0.12, 0), now, 1, Vec3.ZERO));
    }

    public static void tick(double now) {
        var level = Minecraft.getInstance().level;
        for (Dash x : DASHES) {
            if (x.open && now - x.start > 700) x.open = false;
            Entity actor = x.open && level != null ? level.getEntity(x.caster) : null;
            if (actor != null) x.follow(level, actor.position(), now);
        }
        DASHES.removeIf(x -> !x.open && (x.lane.isEmpty() || now - com.stardew.craft.port.PortJava.getLast(x.lane).born > LANE_LIFE)
                && (x.chase.isEmpty() || now - com.stardew.craft.port.PortJava.getLast(x.chase).born > CHASE_LIFE));
        for (Lance l : LANCES) if (l.arrived < 0 && now - l.start > 700) l.arrived = now;
        LANCES.removeIf(l -> l.arrived >= 0 && now - l.arrived > BURST && now - l.start > RING_LIFE);
        PUFFS.removeIf(p -> now - p.born > p.life);
        GALE.removeIf(w -> now - w.born > GALE_LIFE);
    }

    public static void clear() {
        DASHES.clear();
        LANCES.clear();
        PUFFS.clear();
        GALE.clear();
    }

    /**
     * The lance: before the caster's chest, point along the dash, turning fast about its length; on arrival it flashes
     * and its fins open out wide and thin away. The ring at the start opens out round the line of the dash. In our own
     * eye it rides low before the view, so it is seen from behind as a turning cross.
     */
    private static void lance(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Lance l, double now) {
        Matrix4f[] base = LANCE.pose("idle", 0);
        if (base == null) return;
        int fins = -1, ring = -1;
        for (int i = 0; i < LANCE.nodeCount(); i++) {
            if ("fins".equals(LANCE.nodeName(i))) fins = i;
            if ("ring".equals(LANCE.nodeName(i))) ring = i;
        }
        final int fi = fins, ri = ring;
        Vector3f f = l.dir, u = new Vector3f(0, 1, 0), r = new Vector3f(u).cross(f).normalize();
        double age = now - l.start;
        if (age < 0) return;
        var mc = Minecraft.getInstance();
        // The ring, left at the start
        if (age < RING_LIFE && ri >= 0) {
            double k = age / RING_LIFE;
            Vector3f at = new Vector3f((float) (l.from.x - eye.x), (float) (l.from.y + 0.9 - eye.y), (float) (l.from.z - eye.z));
            float sc = (float) (0.04 + 0.08 * (1 - (1 - k) * (1 - k)));
            LANCE.draw(buffers, k < 0.3 ? 1 : 0, m, FxMesh.frame(at, r, u, f, sc), base, i -> i == ri, 0xFFFFFF, 255);
        }
        double after = l.arrived < 0 ? -1 : now - l.arrived;
        if (after > BURST || fi < 0) return;
        Entity e = mc.level == null ? null : mc.level.getEntity(l.caster);
        if (e == null) return;
        float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        Vec3 p = e.getPosition(partial);
        boolean own = e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        // On the sword side, so it is not hidden behind the caster from a camera behind them
        double ahead = own ? 0.85 : 0.45, high = own ? e.getEyeHeight() - 0.4 : e.getBbHeight() * 0.62, side = own ? 0.12 : 0.38;
        Vector3f at = new Vector3f((float) (p.x + f.x * ahead - r.x * side - eye.x), (float) (p.y + high - eye.y),
                (float) (p.z + f.z * ahead - r.z * side - eye.z));
        float in = (float) Math.min(1, age / 90);
        float sc = (own ? 0.045f : 0.066f) * (0.5f + 0.5f * in);
        Matrix4f[] pose = base.clone();
        // Turning about its length, faster as it bursts; bursting, the fins open out wide and short
        double spin = age / 1000 * 14 + (after > 0 ? after / 1000 * 20 : 0);
        float open = after > 0 ? (float) (1 + 1.6 * after / BURST) : 1, shorten = after > 0 ? (float) (1 - 0.7 * after / BURST) : 1;
        pose[fi] = new Matrix4f(base[fi]).rotateZ((float) spin).scale(open, open, shorten);
        int tex = after >= 0 && after < 90 ? 1 : 0;
        LANCE.draw(buffers, tex, m, FxMesh.frame(at, r, u, f, sc), pose, i -> i == fi, 0xFFFFFF, 255);
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        if (DASHES.isEmpty() && PUFFS.isEmpty() && GALE.isEmpty() && LANCES.isEmpty()) return;
        for (Lance l : LANCES) lance(buffers, pose.last().pose(), camera.getPosition(), l, now);
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Dash x : DASHES) {
            for (Score k : x.lane) {
                double age = now - k.born;
                if (age < 0 || age > LANE_LIFE) continue;
                // The outer rows cool and go first
                double edge = Math.abs(k.row - 2) / 2.0;
                if (age > LANE_LIFE * (1 - 0.35 * edge)) continue;
                int c = k.under ? (age < 300 ? 0x3F95A0 : 0x2A6478)
                        : age < 80 && edge < 1 ? 0xFFFFFF : age < 220 ? (edge < 1 ? 0xE6F6F2 : 0xC2EAE3)
                        : age < 420 ? (edge < 1 ? 0xC2EAE3 : 0x94D6CC) : 0x94D6CC;
                flat(out, m, k.x - eye.x, k.y - eye.y, k.z - eye.z, k.dx, k.dz, c);
            }
            // The chasing streams: each wisp lives a quarter second, white, then foam, mint, gone, drawing in
            // towards the path as it ages, so the two streams close behind the dasher.
            for (Wisp w : x.chase) {
                double age = now - w.born;
                if (age < 0 || age > CHASE_LIFE) continue;
                double k = age / CHASE_LIFE;
                Vec3 p = w.at.add(w.in.scale(0.3 * k));
                int c = k < 0.2 ? (w.tone == 0 ? 0xFFFFFF : 0xE6F6F2) : k < 0.5 ? 0xE6F6F2 : k < 0.8 ? 0xC2EAE3 : 0x94D6CC;
                square(out, m, p.subtract(eye), right, up, k < 0.5 ? 1.0f : 0.8f, c);
            }
        }
        for (Puff p : PUFFS) {
            double age = now - p.born;
            if (age < 0) continue;
            double t = age / 50;
            Vec3 at = p.at.add(p.v.scale(t * (1 - 0.03 * t))).add(0, -0.0012 * t * t, 0);
            float shrink = (float) (age > p.life * 0.6 ? 1 - (age - p.life * 0.6) / (p.life * 0.4) : 1);
            int c = p.tone == 0 ? 0xE2DCCD : p.tone == 1 ? 0xBDB4A2 : 0x8E8676;
            square(out, m, at.subtract(eye), right, up, p.size * Math.max(0.3f, shrink), c);
        }
        for (Wisp w : GALE) {
            double age = now - w.born;
            if (age < 0) continue;
            double k = age / GALE_LIFE;
            int c = k < 0.3 ? 0xE6F6F2 : k < 0.65 ? 0xC2EAE3 : 0x94D6CC;
            square(out, m, w.at.add(0, 0.12 * k, 0).subtract(eye), right, up, k < 0.5 ? 1.4f : 1.0f, c);
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
    }

    private static void flat(VertexConsumer out, Matrix4f m, double px, double py, double pz, float dx, float dz, int rgb) {
        float nx = -dz, nz = dx, h = T / 2 + 0.003f;
        float cx = (float) px, cy = (float) py, cz = (float) pz;
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        PortVertex.of(out).addVertex(m, cx - dx * h - nx * h, cy, cz - dz * h - nz * h).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, cx - dx * h + nx * h, cy, cz - dz * h + nz * h).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, cx + dx * h + nx * h, cy, cz + dz * h + nz * h).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, cx + dx * h - nx * h, cy, cz + dz * h - nz * h).setColor(r, g, b, 255).endVertex();
    }

    private static void square(VertexConsumer out, Matrix4f m, Vec3 p, Vector3f r, Vector3f u, float k, int rgb) {
        float h = T * 0.5f * k, x = (float) p.x, y = (float) p.y, z = (float) p.z;
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255;
        PortVertex.of(out).addVertex(m, x - r.x * h - u.x * h, y - r.y * h - u.y * h, z - r.z * h - u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x + r.x * h - u.x * h, y + r.y * h - u.y * h, z + r.z * h - u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x + r.x * h + u.x * h, y + r.y * h + u.y * h, z + r.z * h + u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x - r.x * h + u.x * h, y - r.y * h + u.y * h, z - r.z * h + u.z * h).setColor(cr, cg, cb, 255).endVertex();
    }
}
