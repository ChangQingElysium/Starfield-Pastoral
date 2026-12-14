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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The iron dirk's shadow-fold thrust. Where the caster stood, a cut-out of their shadow in the lunge, dirk raised
 * ({@code iron_fold}, hand-painted, two zero-thickness halves, cold steel rim light) stands a moment, then folds shut down its middle like a book, towards the target, and
 * closes into a bright line that goes out. Where the caster lands behind the target, a V is pressed into the ground,
 * its point towards the target: two creases of white and steel with a dark line under each (ground texels), and a
 * few iron filings kicked up.
 */
public final class IronDirkFx {
    private static final DendriteMesh FOLD_MESH = new DendriteMesh("iron_fold", "iron_fold_paint");
    /** Filings kicked up on landing, hand-set: (out, up) speeds in hundredths of a block a tick, and a heading in eighths of a turn. */
    private static final int[][] KICK = {{5, 9, 0}, {3, 11, 3}, {6, 7, 5}, {4, 10, 1}, {5, 8, 6}, {3, 12, 4}, {6, 9, 2}};
    private static final float T = 1 / 16f;
    private static final double HOLD = 240, FOLD = 230, LINE = 120, SCRATCH_LIFE = 620;

    private record Fold(Vec3 at, Vector3f back, Vector3f right, double start) {}
    /** One texel of the V: ground point, the crease's direction on the ground, how far along its arm. */
    private record Mark(float x, float y, float z, float dx, float dz, float along, boolean under) {}
    private record Vee(List<Mark> marks, double start) {}
    private record Score(float x, float y, float z, float dx, float dz, double born, boolean under) {}

    /** The line a dash scores into the ground behind the dasher, laid as it goes, each texel cooling from when it was cut. */
    private static final class Scratch {
        final int caster;
        final double start;
        final List<Score> marks = new ArrayList<>();
        Vec3 last;
        double groundY = Double.NaN;
        int step;
        boolean open = true;

        Scratch(int caster, Vec3 from, double start) {
            this.caster = caster;
            this.last = from;
            this.start = start;
        }

        void follow(net.minecraft.world.level.Level level, Vec3 to, double now) {
            Vec3 seg = new Vec3(to.x - last.x, 0, to.z - last.z);
            double len = seg.horizontalDistance();
            if (len < T) return;
            Vec3 dir = seg.scale(1 / len), under = new Vec3(-dir.z, 0, dir.x);
            Entity actor = level.getEntity(caster);
            int n = (int) (len / T);
            for (int i = 0; i < n && marks.size() < 900; i++) {
                Vec3 p = last.add(dir.scale(i * T));
                if (step++ % 4 == 0) {
                    var hit = actor == null ? null : WeaponGroundContact.find(level, actor, p.add(0, 0.6, 0));
                    groundY = hit == null ? Double.NaN : hit.getLocation().y;
                }
                if (Double.isNaN(groundY) || Math.abs(groundY - p.y) > 1.2) continue;
                float y = (float) groundY + 0.03f;
                double born = now - 50 * (1 - (double) i / n);
                marks.add(new Score((float) p.x, y, (float) p.z, (float) dir.x, (float) dir.z, born, false));
                Vec3 q = p.add(under.scale(T));
                marks.add(new Score((float) q.x, y - 0.002f, (float) q.z, (float) dir.x, (float) dir.z, born, true));
            }
            last = last.add(dir.scale(n * T));
        }
    }

    private static final List<Scratch> SCRATCHES = new ArrayList<>();
    private record Filing(Vec3 at, Vec3 v, double born, double life) {}

    private static final List<Fold> FOLDS = new ArrayList<>();
    private static final List<Vee> VEES = new ArrayList<>();
    private static final List<Filing> FILINGS = new ArrayList<>();

    private IronDirkFx() {}

    public static void clear() {
        FOLDS.clear();
        VEES.clear();
        FILINGS.clear();
    }

    /** The blink: the shadow at {@code from}, the V at {@code to}; the caster faced along from → to. */
    /** The dash leaves: the shadow stands at the origin facing the target, and a scratch starts following the dasher. */
    public static void dash(int caster, Vec3 from, Vec3 target, double now) {
        Vec3 d = new Vec3(target.x - from.x, 0, target.z - from.z);
        if (d.lengthSqr() < 1e-4) return;
        d = d.normalize();
        Vector3f fwd = new Vector3f((float) d.x, 0, (float) d.z);
        Vector3f right = new Vector3f(fwd).cross(0, 1, 0).normalize();
        // A step behind where the caster stood, so the dasher leaving does not hide it
        FOLDS.add(new Fold(from.subtract(d.scale(0.35)), new Vector3f(fwd).negate(), right, now));
        if (FOLDS.size() > 6) com.stardew.craft.port.PortJava.removeFirst(FOLDS);
        SCRATCHES.removeIf(s -> s.caster == caster);
        SCRATCHES.add(new Scratch(caster, from, now));
    }

    public static boolean scratching(int caster) {
        for (Scratch s : SCRATCHES) if (s.caster == caster && s.open) return true;
        return false;
    }

    /** The dash lands: the scratch stops and the V is pressed in. */
    public static void blink(int caster, Vec3 from, Vec3 to, double now) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        if (d.lengthSqr() < 1e-4) return;
        d = d.normalize();
        for (Scratch s : SCRATCHES) if (s.caster == caster) { s.follow(mc.level, to, now); s.open = false; }
        Entity actor = mc.level.getEntity(caster);
        if (actor == null) actor = mc.player;
        if (actor != null) VEES.add(vee(actor, to, d, now + 40));
        if (VEES.size() > 6) com.stardew.craft.port.PortJava.removeFirst(VEES);
        for (int i = 0; i < KICK.length && FILINGS.size() < 120; i++) {
            int[] k = KICK[(i + Math.floorMod(caster, 7)) % KICK.length];
            double a = (k[2] + 0.5) * Math.PI / 4, v = k[0] / 100.0;
            FILINGS.add(new Filing(to.add(0, 0.1, 0), new Vec3(Math.cos(a) * v, k[1] / 100.0, Math.sin(a) * v), now + 40 + i * 6, 380 + 20 * k[0]));
        }
    }

    /** Two arms from 0.95 blocks either side, 0.35 behind the landing, meeting 0.9 ahead of it towards the target. */
    private static Vee vee(Entity actor, Vec3 land, Vec3 d, double now) {
        var level = Minecraft.getInstance().level;
        Vec3 toTarget = d.scale(-1), side = new Vec3(-toTarget.z, 0, toTarget.x);
        Vec3 tip = land.add(toTarget.scale(0.9));
        List<Mark> marks = new ArrayList<>();
        for (int s = -1; s <= 1; s += 2) {
            Vec3 end = land.add(side.scale(0.95 * s)).add(toTarget.scale(-0.35));
            Vec3 arm = tip.subtract(end);
            double len = arm.horizontalDistance();
            Vec3 dir = arm.scale(1 / len);
            Vec3 under = new Vec3(-dir.z, 0, dir.x).scale(s > 0 ? 1 : -1);
            double groundY = Double.NaN;
            int n = (int) (len / T);
            for (int i = 0; i <= n; i++) {
                Vec3 p = end.add(dir.scale(i * T));
                if (i % 4 == 0) {
                    var hit = WeaponGroundContact.find(level, actor, p.add(0, 0.6, 0));
                    groundY = hit == null ? Double.NaN : hit.getLocation().y;
                }
                if (Double.isNaN(groundY) || Math.abs(groundY - land.y) > 1.2) continue;
                float y = (float) groundY + 0.03f;
                marks.add(new Mark((float) p.x, y, (float) p.z, (float) dir.x, (float) dir.z, (float) i / n, false));
                Vec3 q = p.add(under.scale(T));
                marks.add(new Mark((float) q.x, y - 0.002f, (float) q.z, (float) dir.x, (float) dir.z, (float) i / n, true));
            }
        }
        return new Vee(marks, now);
    }

    public static void tick(double now) {
        var level = Minecraft.getInstance().level;
        for (Scratch s : SCRATCHES) {
            if (s.open && now - s.start > 700) s.open = false;
            Entity actor = s.open && level != null ? level.getEntity(s.caster) : null;
            if (actor != null) s.follow(level, actor.position(), now);
        }
        SCRATCHES.removeIf(s -> !s.open && (s.marks.isEmpty() || now - com.stardew.craft.port.PortJava.getLast(s.marks).born > SCRATCH_LIFE));
        FOLDS.removeIf(f -> now - f.start > HOLD + FOLD + LINE + 50);
        VEES.removeIf(v -> now - v.start > 900);
        FILINGS.removeIf(f -> now - f.born > f.life);
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        if (FOLDS.isEmpty() && VEES.isEmpty() && FILINGS.isEmpty() && SCRATCHES.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        VertexConsumer body = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Vee v : VEES) veeTexels(body, m, eye, v, now);
        for (Scratch s : SCRATCHES) scratchTexels(body, m, eye, s, now);
        for (Filing f : FILINGS) {
            double age = now - f.born;
            if (age < 0) continue;
            double t = age / 1000;
            Vec3 p = f.at.add(f.v.scale(age / 50)).add(0, -5 * t * t, 0);
            square(body, m, p.subtract(eye), right, up, 1.2f, age < f.life * 0.4 ? 0xC6CED8 : age < f.life * 0.75 ? 0x98A2AF : 0x6E7A8C);
        }
        for (Fold f : FOLDS) {
            double age = now - f.start - HOLD - FOLD;
            if (age < 0 || age > LINE) continue;
            // The closed sheet: one bright line, the height of the shadow, thinning out
            Vector3f base = new Vector3f((float) (f.at.x - eye.x), (float) (f.at.y - eye.y), (float) (f.at.z - eye.z));
            float w = (float) (1.6 * (1 - age / LINE)) + 0.6f;
            for (int i = 2; i < 27; i++) {
                int c = i < 5 || i > 24 ? 0xC6CED8 : 0xFFFFFF;
                square(body, m, base.x, base.y + i * T * 0.9f, base.z, right, up, w, c);
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        if (FOLDS.isEmpty()) return;
        Matrix4f[] base0 = FOLD_MESH.pose("idle", 0);
        if (base0 == null) return;
        int nl = -1, nr = -1;
        for (int i = 0; i < FOLD_MESH.nodeCount(); i++) {
            if ("left".equals(FOLD_MESH.nodeName(i))) nl = i;
            if ("right".equals(FOLD_MESH.nodeName(i))) nr = i;
        }
        for (Fold f : FOLDS) {
            double age = now - f.start;
            if (age < 0 || age > HOLD + FOLD) continue;
            double k = age < HOLD ? 0 : (age - HOLD) / FOLD;
            float ang = (float) (Math.PI / 2 * k * k);
            Vector3f base = new Vector3f((float) (f.at.x - eye.x), (float) (f.at.y - eye.y), (float) (f.at.z - eye.z));
            float pop = age < 60 ? (float) (0.85 + 0.15 * age / 60) : 1;
            Matrix4f[] fp = base0.clone();
            if (nl >= 0) fp[nl] = new Matrix4f(base0[nl]).rotateY(-ang);
            if (nr >= 0) fp[nr] = new Matrix4f(base0[nr]).rotateY(ang);
            Matrix4f frame = FxMesh.frame(base, f.right, new Vector3f(0, 1, 0), f.back, 0.056f * pop);
            FOLD_MESH.draw(buffers, 0, m, frame, fp, i -> true, 0xFFFFFF, 255);
        }
    }

    /** The V: pressed in from the tip outwards in 90 ms, white turning steel, then the arms fade in from their ends. */
    private static void veeTexels(VertexConsumer out, Matrix4f m, Vec3 eye, Vee v, double now) {
        double age = now - v.start;
        if (age < 0 || age > 900) return;
        double reach = Math.min(1, age / 90);
        double gone = age > 500 ? (age - 500) / 400 : 0;
        for (Mark k : v.marks) {
            double fromTip = 1 - k.along;
            if (fromTip > reach || k.along < gone) continue;
            int c;
            if (k.under) c = age < 400 ? 0x4C5466 : 0x343947;
            else c = age < 120 ? 0xFFFFFF : age < 300 ? (k.along > 0.4 ? 0xFFFFFF : 0xE9EEF4) : age < 550 ? 0xC6CED8 : 0x98A2AF;
            flat(out, m, k.x - eye.x, k.y - eye.y, k.z - eye.z, k.dx, k.dz, c);
        }
    }

    /** Each texel of the scratch: white as it is cut, steel, then grey, and gone after {@link #SCRATCH_LIFE}. */
    private static void scratchTexels(VertexConsumer out, Matrix4f m, Vec3 eye, Scratch s, double now) {
        for (Score k : s.marks) {
            double age = now - k.born;
            if (age < 0 || age > SCRATCH_LIFE) continue;
            int c = k.under ? (age < 300 ? 0x4C5466 : 0x343947)
                    : age < 90 ? 0xFFFFFF : age < 240 ? 0xE9EEF4 : age < 420 ? 0xC6CED8 : 0x98A2AF;
            flat(out, m, k.x - eye.x, k.y - eye.y, k.z - eye.z, k.dx, k.dz, c);
        }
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
        square(out, m, (float) p.x, (float) p.y, (float) p.z, r, u, k, rgb);
    }

    private static void square(VertexConsumer out, Matrix4f m, float x, float y, float z, Vector3f r, Vector3f u, float k, int rgb) {
        float h = T * 0.5f * k;
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255;
        PortVertex.of(out).addVertex(m, x - r.x * h - u.x * h, y - r.y * h - u.y * h, z - r.z * h - u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x + r.x * h - u.x * h, y + r.y * h - u.y * h, z + r.z * h - u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x + r.x * h + u.x * h, y + r.y * h + u.y * h, z + r.z * h + u.z * h).setColor(cr, cg, cb, 255).endVertex();
        PortVertex.of(out).addVertex(m, x - r.x * h + u.x * h, y - r.y * h + u.y * h, z - r.z * h + u.z * h).setColor(cr, cg, cb, 255).endVertex();
    }
}
