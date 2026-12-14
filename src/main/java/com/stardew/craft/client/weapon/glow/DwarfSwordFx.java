package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.client.weapon.firstperson.RunePixels;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The dwarf sword's skill bodies. The rune guard raises a round dwarven shield before the caster for the shelter's
 * two and a half seconds ({@code dwarf_shield}, 3D, its ring of carved runes filling with molten gold). The fortress
 * raises four rune pillars out of the ground at the corners of the cast ({@code dwarf_pillar}, 3D); every reactive shock
 * fills the next pillar's carved runes with molten gold, so the pillars count the four shocks; the echo throws all four
 * apart in their three pieces, and a fortress that ends short of it lets them sink back. Every shock lays a square rune
 * floor on the sampled ground (pixel texels), three bands lighting from the inside out and cooling gold to copper.
 */
public final class DwarfSwordFx {
    private static final DendriteMesh SHIELD = new DendriteMesh("dwarf_shield", "dwarf_shield_paint", "dwarf_shield_lit");
    private static final FxMesh PILLAR = new FxMesh("dwarf_pillar"),
            PILLAR_LIT = new FxMesh("dwarf_pillar", "dwarf_pillar_lit");
    private static final float T = 1 / 16f;
    /** Server values: the shelter's 50 ticks, the fortress's 80. */
    public static final float GUARD_MS = 2500, FORTRESS_MS = 4000;
    private static final float CORNER = 1.7f;
    /** Molten gold cooling, hot to cold. */
    private static final int[] GOLD = {0xFFFFFF, 0xFFF2B0, 0xF7CF5A, 0xE39A2B, 0xB5542A, 0x7A3420};
    private static final int[] SPARK = {0xFFFFFF, 0xFFF2B0, 0xF7CF5A, 0xE39A2B, 0xB5542A, 0x7A3420};
    private static final int[] STONE = {0xB8B2B8, 0x8C8794, 0x6F6C78};

    private record Guard(Supplier<Vec3> at, double start, int seed) {}
    private record Spark(Vec3 at, Vec3 v, double born, double life, boolean stone) {}
    /** One band of a rune floor: its texel columns around the square, each with its ground point and side. */
    private record Band(float[] xs, float[] ys, float[] zs, int[] side, int[] col, double lit) {}
    private record Floor(double start, boolean echo, List<Band> bands) {}

    private static final class Fortress {
        final int caster;
        final double start;
        final Vec3[] corners = new Vec3[4];
        final double[] litAt = {-1, -1, -1, -1};
        final float yaw;
        int lit;
        double endAt = -1, burstAt = -1;
        boolean shockSeen;

        Fortress(int caster, double start, float yaw) {
            this.caster = caster;
            this.start = start;
            this.yaw = yaw;
        }
    }

    private static final List<Guard> GUARDS = new ArrayList<>();
    private static final List<Fortress> FORTS = new ArrayList<>();
    private static final List<Floor> FLOORS = new ArrayList<>();
    private static final List<Spark> SPARKS = new ArrayList<>();

    private DwarfSwordFx() {}

    public static void clear() {
        GUARDS.clear();
        FORTS.clear();
        FLOORS.clear();
        SPARKS.clear();
    }

    public static void guard(Supplier<Vec3> at, double nowMs, int seed) {
        GUARDS.removeIf(g -> g.seed == seed);
        GUARDS.add(new Guard(at, nowMs, seed));
        if (GUARDS.size() > 8) com.stardew.craft.port.PortJava.removeFirst(GUARDS);
    }

    /** The fortress began: pillars at the corners of the cast, square to where the caster faced. */
    public static void fortress(int caster, Vec3 origin, float yaw, double nowMs) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        FORTS.removeIf(f -> f.caster == caster);
        Fortress f = new Fortress(caster, nowMs, yaw);
        Entity actor = mc.level.getEntity(caster);
        if (actor == null) actor = mc.player;
        double r = Math.toRadians(yaw), fx = -Math.sin(r), fz = Math.cos(r);
        float[][] at = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        for (int i = 0; i < 4; i++) {
            double side = at[i][0] * CORNER, ahead = at[i][1] * CORNER;
            Vec3 p = origin.add(-fz * side + fx * ahead, 0.6, fx * side + fz * ahead);
            var hit = actor == null ? null : WeaponGroundContact.find(mc.level, actor, p);
            f.corners[i] = hit == null ? new Vec3(p.x, origin.y, p.z) : hit.getLocation();
            burst(f.corners[i], 6, nowMs + 40 * i, 0.07, i * 17 + caster, true);
        }
        FORTS.add(f);
        if (FORTS.size() > 6) com.stardew.craft.port.PortJava.removeFirst(FORTS);
    }

    /** A shock: a rune floor, and for a fortress the next pillar lit, or every pillar thrown apart on the echo. */
    public static void shock(int caster, Vec3 center, float radius, boolean echo, double nowMs) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity actor = mc.level.getEntity(caster);
        if (actor == null) actor = mc.player;
        if (actor != null) FLOORS.add(floor(actor, center, radius, echo, nowMs));
        if (FLOORS.size() > 8) com.stardew.craft.port.PortJava.removeFirst(FLOORS);
        for (Fortress f : FORTS) {
            if (f.caster != caster) continue;
            if (echo) {
                f.burstAt = nowMs;
                for (int i = 0; i < 4; i++) burst(f.corners[i].add(0, 0.9, 0), 14, nowMs, 0.14, i * 7 + caster, false);
            } else if (!f.shockSeen && nowMs - f.start < 400) {
                f.shockSeen = true;
            } else if (f.lit < 4) {
                f.litAt[f.lit] = nowMs;
                burst(f.corners[f.lit].add(0, 1.55, 0), 9, nowMs, 0.08, f.lit * 5 + caster, false);
                mc.level.playLocalSound(f.corners[f.lit].x, f.corners[f.lit].y + 1, f.corners[f.lit].z,
                        net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 0.7f, false);
                f.lit++;
            }
        }
    }

    /** The local player's fortress was cancelled early: let the pillars sink. */
    public static void endFortress(int caster, double nowMs) {
        for (Fortress f : FORTS) if (f.caster == caster && f.endAt < 0 && f.burstAt < 0) f.endAt = nowMs;
    }

    private static Floor floor(Entity actor, Vec3 c, float radius, boolean echo, double now) {
        var level = Minecraft.getInstance().level;
        List<Band> bands = new ArrayList<>();
        float[] rs = {radius / 3, radius * 2 / 3, radius};
        for (int b = 0; b < 3; b++) {
            float r = rs[b];
            int per = Math.round(r * 2 / T);
            int n = per * 4;
            float[] xs = new float[n], ys = new float[n], zs = new float[n];
            int[] side = new int[n], col = new int[n];
            double lastY = Double.NaN;
            for (int i = 0; i < n; i++) {
                int sd = i / per;
                float t = (i % per + 0.5f) * T - r;
                float lx = switch (sd) { case 0 -> t; case 1 -> r; case 2 -> -t; default -> -r; };
                float lz = switch (sd) { case 0 -> -r; case 1 -> t; case 2 -> r; default -> -t; };
                Vec3 p = c.add(lx, 0.6, lz);
                // Sample the ground every fourth column and hold it between
                if (i % 4 == 0 || Double.isNaN(lastY)) {
                    var hit = WeaponGroundContact.find(level, actor, p);
                    lastY = hit == null ? Double.NaN : hit.getLocation().y;
                }
                xs[i] = (float) p.x;
                zs[i] = (float) p.z;
                ys[i] = Double.isNaN(lastY) || Math.abs(lastY - c.y) > 1.6 ? Float.NaN : (float) lastY + 0.03f + b * 0.002f;
                side[i] = sd;
                col[i] = i % per;
            }
            bands.add(new Band(xs, ys, zs, side, col, now + b * (echo ? 90 : 70)));
        }
        return new Floor(now, echo, bands);
    }

    private static void burst(Vec3 at, int n, double now, double speed, int seed, boolean stone) {
        for (int i = 0; i < n && SPARKS.size() < 500; i++) {
            double a = h32(i, 3, seed) * Math.PI * 2, up = 0.5 + 0.7 * h32(i, 5, seed), v = speed * (0.5 + 0.7 * h32(i, 7, seed));
            SPARKS.add(new Spark(at, new Vec3(Math.cos(a) * v * 0.6, up * v, Math.sin(a) * v * 0.6), now + i * 5,
                    300 + 200 * h32(i, 9, seed), stone && i % 2 == 0));
        }
    }

    public static void tick(double now) {
        var mc = Minecraft.getInstance();
        GUARDS.removeIf(g -> now - g.start > GUARD_MS + 300 || g.at.get() == null);
        FLOORS.removeIf(f -> now - f.start > (f.echo ? 1200 : 900));
        SPARKS.removeIf(s -> now - s.born > s.life);
        FORTS.removeIf(f -> f.burstAt >= 0 ? now - f.burstAt > 900
                : (f.endAt >= 0 && now - f.endAt > 500) || now - f.start > FORTRESS_MS + 2500);
        for (Fortress f : FORTS) {
            // Ended without the echo: sink a moment after the server's eighty ticks
            if (f.endAt < 0 && f.burstAt < 0 && now - f.start > FORTRESS_MS + 250) {
                f.endAt = now;
                if (mc.level != null) mc.level.playLocalSound(f.corners[0].x, f.corners[0].y, f.corners[0].z,
                        net.minecraft.sounds.SoundEvents.STONE_PLACE, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 0.5f, false);
                for (Vec3 c : f.corners) burst(c, 5, now, 0.05, (int) c.x * 13, true);
            }
        }
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        if (GUARDS.isEmpty() && FORTS.isEmpty() && FLOORS.isEmpty() && SPARKS.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        VertexConsumer body = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Floor f : FLOORS) floorTexels(body, m, eye, f, now);
        for (Spark s : SPARKS) {
            double age = now - s.born;
            if (age < 0) continue;
            double t = age / 1000;
            Vec3 p = s.at.add(s.v.scale(age / 50)).add(0, -4.5 * t * t, 0);
            int c = s.stone ? STONE[Math.min(2, (int) (age / s.life * 3))] : SPARK[Math.min(5, (int) (age / s.life * 6))];
            square(body, m, p.subtract(eye), right, up, s.stone ? 1.6f : age < s.life * 0.5 ? 1.3f : 1f, c);
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Guard g : GUARDS) shield(buffers, m, eye, g, now);
        if (!FORTS.isEmpty()) {
            VertexConsumer out = PILLAR.begin(buffers);
            for (Fortress f : FORTS) pillars(out, m, eye, f, now, false);
            PILLAR.end(buffers);
            out = PILLAR_LIT.begin(buffers);
            for (Fortress f : FORTS) pillars(out, m, eye, f, now, true);
            PILLAR_LIT.end(buffers);
        }
    }

    /**
     * The rune shield: a round dwarven shield ({@code dwarf_shield}) before the caster, its carved face to the world;
     * it comes in growing, the ring of runes fills with molten gold, it rocks a little for the shelter's two and a half
     * seconds, then the runes cool and it shrinks away. In first person it sits low on the left, its runes to us.
     */
    private static void shield(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Guard g, double now) {
        Vec3 at = g.at.get();
        if (at == null) return;
        double age = now - g.start;
        if (age < 0) return;
        float in = (float) Math.min(1, age / 180), outT = (float) Math.max(0, (age - GUARD_MS) / 300);
        if (outT >= 1) return;
        Matrix4f[] pose = SHIELD.pose("idle", 0);
        if (pose == null) return;
        var mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(g.seed);
        float yaw = e == null ? 0 : e.getViewYRot(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        boolean own = e != null && e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        double yr = Math.toRadians(yaw);
        Vector3f fwd = new Vector3f((float) -Math.sin(yr), 0, (float) Math.cos(yr)), up = new Vector3f(0, 1, 0);
        Vector3f left = new Vector3f(up).cross(fwd).normalize();
        float grow = (0.3f + 0.7f * (1 - (1 - in) * (1 - in))) * (1 - outT * outT);
        float ahead = own ? 0.55f : 0.5f, side = own ? 0.4f : 0.05f, high = own && e != null ? e.getEyeHeight() - 0.45f : 1.0f;
        // Held like a shield, the carved face out to the world; in our own eye the ward turns its runes to us instead, a
        // little toward the middle, since from behind it would be only planks. It rocks gently.
        float turn = (float) Math.toRadians((own ? -24 : 0) + 4 * Math.sin(age / 260.0));
        Vector3f f = (own ? new Vector3f(fwd) : new Vector3f(fwd).negate()).rotateY(-turn);
        Vector3f r = new Vector3f(up).cross(f).normalize(), u = new Vector3f(f).cross(r).normalize();
        Vector3f pos = new Vector3f((float) (at.x - eye.x), (float) (at.y + high * (0.6f + 0.4f * in) - eye.y), (float) (at.z - eye.z))
                .add(new Vector3f(fwd).mul(ahead)).add(new Vector3f(left).mul(side));
        int tex = age > 150 && outT < 0.4f ? 1 : 0;
        SHIELD.draw(buffers, tex, m, FxMesh.frame(pos, r, u, f, (own ? 0.028f : 0.058f) * grow), pose, i -> true, 0xFFFFFF, 255);
    }

    /** The four pillars rising, standing, sinking or flying apart; {@code litPass} draws only the lit ones. */
    private static void pillars(VertexConsumer out, Matrix4f m, Vec3 eye, Fortress f, double now, boolean litPass) {
        double age = now - f.start;
        if (age < 0) return;
        float r = (float) Math.toRadians(f.yaw);
        Vector3f fx = new Vector3f((float) -Math.sin(r), 0, (float) Math.cos(r)), up = new Vector3f(0, 1, 0);
        Vector3f side = new Vector3f(fx).cross(up);
        for (int i = 0; i < 4; i++) {
            boolean lit = f.litAt[i] >= 0 && now >= f.litAt[i];
            if (lit != litPass) continue;
            double rise = Math.min(1, Math.max(0, (age - 60 * i) / 260));
            if (rise <= 0) continue;
            double ease = 1 - Math.pow(1 - rise, 3);
            double sink = f.endAt >= 0 && f.burstAt < 0 ? Math.max(0, Math.min(1, (now - f.endAt) / 450)) : 0;
            float y = (float) (-1.6 * (1 - ease) - 1.6 * sink * sink);
            Vec3 c = f.corners[i];
            Vector3f base = new Vector3f((float) (c.x - eye.x), (float) (c.y - eye.y) + y, (float) (c.z - eye.z));
            if (f.burstAt >= 0 && now >= f.burstAt) {
                double t = (now - f.burstAt) / 1000;
                if (t > 0.8) continue;
                float kk = (float) Math.max(0, Math.min(1, (0.8 - t) / 0.3));
                // Out from the middle of the fortress, up, and tumbling; the base stays lower and slower
                Vector3f outDir = new Vector3f(base).sub(centre(f, eye)).setComponent(1, 0).normalize();
                String[] parts = {"base", "mid", "top"};
                for (int k = 0; k < 3; k++) {
                    float sp = 1.2f + 1.4f * k, lift = 2.5f + 2.2f * k;
                    Vector3f at = new Vector3f(outDir).mul((float) (sp * t)).add(0, (float) (lift * t - 9 * t * t), 0);
                    Quaternionf q = new Quaternionf().rotateAxis((float) (t * (4 + 3 * k) * (i % 2 == 0 ? 1 : -1)),
                            new Vector3f(outDir).cross(up).normalize());
                    Matrix4f frame = FxMesh.frame(new Vector3f(base).add(at), side, up, fx, 1);
                    Vector3f pv = (lit ? PILLAR_LIT : PILLAR).pivot(parts[k]);
                    (lit ? PILLAR_LIT : PILLAR).part(out, m, frame, parts[k], pv, q, kk, kk, kk, 0xFFFFFF, 255);
                }
                continue;
            }
            Matrix4f frame = FxMesh.frame(base, side, up, fx, 1);
            FxMesh mesh = lit ? PILLAR_LIT : PILLAR;
            // A pillar just lit swells a moment
            float pop = lit && now - f.litAt[i] < 160 ? (float) (1 + 0.08 * Math.sin((now - f.litAt[i]) / 160 * Math.PI)) : 1;
            for (String part : new String[] {"base", "mid", "top"}) mesh.part(out, m, frame, part, null, null, pop, pop, pop);
        }
    }

    private static Vector3f centre(Fortress f, Vec3 eye) {
        Vec3 c = f.corners[0].add(f.corners[2]).scale(0.5);
        return new Vector3f((float) (c.x - eye.x), (float) (c.y - eye.y), (float) (c.z - eye.z));
    }

    /**
     * A floor band: one rune strip five texels deep inside a gold edge line. It lights a moment after the band inside it
     * and cools gold to copper to dark; the echo burns longer.
     */
    private static void floorTexels(VertexConsumer out, Matrix4f m, Vec3 eye, Floor f, double now) {
        for (int b = 0; b < f.bands.size(); b++) {
            Band band = f.bands.get(b);
            double age = now - band.lit;
            double life = f.echo ? 800 : 560;
            if (age < 0 || age > life) continue;
            double heat = 1 - age / life;
            int hot = heat > 0.85 ? 0 : heat > 0.7 ? 1 : heat > 0.5 ? 2 : heat > 0.32 ? 3 : heat > 0.16 ? 4 : 5;
            // Draw on from the middle of each side outwards in the first 120 ms
            double reach = Math.min(1, age / 120);
            int per = band.xs.length / 4;
            for (int i = 0; i < band.xs.length; i++) {
                if (Float.isNaN(band.ys[i])) continue;
                int colI = band.col[i];
                if (Math.abs(colI - per / 2.0) > per / 2.0 * reach + 1) continue;
                int sd = band.side[i];
                // Inward direction for this side
                float ix = switch (sd) { case 1 -> -1; case 3 -> 1; default -> 0; };
                float iz = switch (sd) { case 0 -> 1; case 2 -> -1; default -> 0; };
                float dx = iz == 0 ? 0 : -iz, dz = ix == 0 ? 0 : ix;
                Vec3 p = new Vec3(band.xs[i] - eye.x, band.ys[i] - eye.y, band.zs[i] - eye.z);
                // Edge line
                flat(out, m, p, dx, dz, 0, GOLD[Math.min(5, hot)]);
                // Rune strip: rows 1..5 of a glyph, glyph every seven columns, two texels in from the edge
                int glyph = colI / 7 + sd * 3 + b, gc = colI % 7;
                if (gc >= 5) continue;
                for (int row = 0; row < 5; row++) {
                    if (!RunePixels.ink(glyph, gc, row + 1)) continue;
                    if (heat < 0.4 && h32(colI, row, b) < (0.4 - heat) * 2.2) continue;
                    int c = GOLD[Math.min(5, hot + (row == 0 ? 0 : 1))];
                    Vec3 q = p.add(ix * (row + 2) * T, 0, iz * (row + 2) * T);
                    flat(out, m, q, dx, dz, 0, c);
                }
            }
        }
    }

    private static void flat(VertexConsumer out, Matrix4f m, Vec3 p, float dx, float dz, float lift, int rgb) {
        float nx = -dz, nz = dx, h = T / 2;
        if (dx == 0 && dz == 0) {
            dx = 1;
            nz = 1;
            nx = 0;
        }
        float cx = (float) p.x, cy = (float) p.y + lift, cz = (float) p.z;
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        PortVertex.of(out).addVertex(m, cx - dx * h - nx * h, cy, cz - dz * h - nz * h).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, cx - dx * h + nx * h, cy, cz - dz * h + nz * h).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, cx + dx * h + nx * h, cy, cz + dz * h + nz * h).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, cx + dx * h - nx * h, cy, cz + dz * h - nz * h).setColor(r, g, b, 255).endVertex();
    }

    private static void square(VertexConsumer out, Matrix4f m, Vec3 p, Vector3f r, Vector3f u, float k, int rgb) {
        float h = T * 0.6f * k;
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255;
        float x = (float) p.x, y = (float) p.y, z = (float) p.z;
        PortVertex.of(out).addVertex(m, x - r.x * h - u.x * h, y - r.y * h - u.y * h, z - r.z * h - u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x + r.x * h - u.x * h, y + r.y * h - u.y * h, z + r.z * h - u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x + r.x * h + u.x * h, y + r.y * h + u.y * h, z + r.z * h + u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x - r.x * h + u.x * h, y - r.y * h + u.y * h, z - r.z * h + u.z * h).setColor(cr, cg, cb, 255).endVertex();
    }
}
