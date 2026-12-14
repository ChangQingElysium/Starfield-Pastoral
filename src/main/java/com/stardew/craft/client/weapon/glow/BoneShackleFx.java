package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Bone fracture's shackle, "bone shackle" (骨剑/设计.md): a ring of bone ({@code bone_shackle}, built in Blockbench)
 * that locks round the weakened target's feet while the fracture holds.
 * <ul>
 * <li>It lands open, its two halves swung 70° out from the hinge at the back, and claps shut in 0.2 s with a little
 * overshoot: a bone clack, a ring of chalk, a cold flash at the feet. It is sized to the target's box, its clasp
 * toward the one who saw it land, and goes where the target goes.</li>
 * <li>Shut, its cracks show ({@code bone_shackle_crack}). Each time the server says the fracture still holds it
 * tightens a little, glints cold at the clasp, creaks and sheds a few grains of chalk.</li>
 * <li>When the fracture ends (or the target is gone) the halves burst open, sink and shrink, and it breaks into
 * hand-drawn bone chips ({@link BoneArt#CHIPS}).</li>
 * </ul>
 * Presentation only: the server owns the fracture, its target and how long it holds.
 */
public final class BoneShackleFx {
    private static final DendriteMesh MESH = new DendriteMesh("bone_shackle", "bone_shackle_paint", "bone_shackle_crack");
    private static final double CLOSE = 200, CRACK = 320, PULSE = 170, BREAK = 480;
    private static final float OPEN = 70, PX = 1 / 32f;
    private static final Map<Integer, Lock> ACTIVE = new LinkedHashMap<>();
    private static final List<Mote> MOTES = new ArrayList<>();

    private static final class Lock {
        final UUID target;
        final double start;
        final int seed;
        double end, pulse = Double.NEGATIVE_INFINITY, broke = Double.NaN, yaw = Double.NaN;
        boolean clapped, pulseHeard, shattered;
        Vec3 last;
        float width = 0.6f;

        Lock(UUID target, double start, double end, int seed) {
            this.target = target;
            this.start = start;
            this.end = end;
            this.seed = seed;
        }
    }

    private record Mote(Vec3 at, Vec3 v, double start, double life, int chip, int chalk) {}

    private BoneShackleFx() {}

    /** The fracture holds on {@code target} from {@code startMs} until at least {@code endMs}. */
    public static void hold(LivingEntity target, double startMs, double endMs, double nowMs) {
        Lock l = ACTIVE.get(target.getId());
        if (l == null || !l.target.equals(target.getUUID()) || !Double.isNaN(l.broke)) {
            ACTIVE.put(target.getId(), new Lock(target.getUUID(), startMs, endMs, target.getId() * 31 + (int) (startMs / 50)));
            while (ACTIVE.size() > 32) ACTIVE.remove(ACTIVE.keySet().iterator().next());
            return;
        }
        l.end = Math.max(l.end, endMs);
        if (nowMs > l.start + CRACK) {
            l.pulse = nowMs;
            l.pulseHeard = false;
        }
    }

    /** The fracture on this target is over: the shackle breaks. */
    public static void release(int targetId, double nowMs) {
        Lock l = ACTIVE.get(targetId);
        if (l != null && Double.isNaN(l.broke)) l.broke = Math.max(nowMs, l.start + CLOSE);
    }

    public static void clear() {
        ACTIVE.clear();
        MOTES.clear();
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            float partial, double now) {
        if (ACTIVE.isEmpty() && MOTES.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        List<float[]> glow = new ArrayList<>();
        for (Iterator<Map.Entry<Integer, Lock>> it = ACTIVE.entrySet().iterator(); it.hasNext();) {
            var en = it.next();
            Lock l = en.getValue();
            if (now < l.start) continue;
            Entity e = level.getEntity(en.getKey());
            boolean here = e instanceof LivingEntity le && le.isAlive() && le.getUUID().equals(l.target);
            if (here) {
                l.last = e.getPosition(partial);
                l.width = e.getBbWidth();
            } else if (Double.isNaN(l.broke)) l.broke = Math.max(now, l.start + CLOSE);
            if (Double.isNaN(l.broke) && now > l.end + 500) l.broke = now;
            if (l.last == null || !Double.isNaN(l.broke) && now - l.broke > BREAK) {
                it.remove();
                continue;
            }
            if (Double.isNaN(l.yaw)) {
                Vec3 d = l.last.subtract(eye);
                l.yaw = Math.atan2(d.x, d.z);
            }
            Vec3 feet = l.last;
            double t = now - l.start;
            float sc = Math.max(0.035f, l.width * 1.3f / 12);
            float open;
            if (t < CLOSE) {
                double q = t / CLOSE;
                open = (float) (OPEN * (1 - backOut(q)));
            } else open = 0;
            float squeeze = 1;
            if (!l.clapped && t >= CLOSE) {
                l.clapped = true;
                level.playLocalSound(feet.x, feet.y, feet.z, SoundEvents.BONE_BLOCK_PLACE, SoundSource.PLAYERS, 0.8f, 1.3f, false);
                for (int k = 0; k < 12; k++) {
                    double a = k * Math.PI * 2 / 12 + h32(k, 1, l.seed);
                    Vec3 d = new Vec3(Math.sin(a), 0, Math.cos(a));
                    MOTES.add(new Mote(feet.add(d.scale(sc * 9)).add(0, 0.08, 0), d.scale(1.1).add(0, 0.5 + 0.6 * h32(k, 2, l.seed), 0), now,
                            420, -1, k % BoneArt.CHALK.length()));
                }
            }
            if (t >= CLOSE && t < CLOSE + 120) glow.add(new float[] {(float) feet.x, (float) feet.y + 0.15f, (float) feet.z,
                    (float) (0.28 * (1 - (t - CLOSE) / 120)), 0.9f});
            double since = now - l.pulse;
            if (since >= 0 && since < PULSE && Double.isNaN(l.broke)) {
                squeeze = (float) (1 - 0.07 * Math.sin(Math.PI * since / PULSE));
                if (!l.pulseHeard) {
                    l.pulseHeard = true;
                    level.playLocalSound(feet.x, feet.y, feet.z, SoundEvents.BONE_BLOCK_HIT, SoundSource.PLAYERS, 0.35f, 0.6f, false);
                    for (int k = 0; k < 3; k++) {
                        double a = h32(k, (int) (now / 50), l.seed) * Math.PI * 2;
                        MOTES.add(new Mote(feet.add(Math.sin(a) * sc * 8, 0.12, Math.cos(a) * sc * 8),
                                new Vec3(Math.sin(a) * 0.3, 0.4, Math.cos(a) * 0.3), now, 380, -1, (k + 1) % BoneArt.CHALK.length()));
                    }
                }
            }
            float sink = 0, shrink = 1;
            if (!Double.isNaN(l.broke)) {
                double bt = now - l.broke, k = bt / BREAK;
                open = (float) (85 * (1 - (1 - Math.min(1, bt / 260)) * (1 - Math.min(1, bt / 260))));
                sink = (float) (0.35 * k * k);
                shrink = (float) (1 - 0.6 * k);
                if (!l.shattered) {
                    l.shattered = true;
                    level.playLocalSound(feet.x, feet.y, feet.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 0.8f, 1.0f, false);
                    for (int c = 0; c < 10; c++) {
                        double a = c * Math.PI * 2 / 10 + h32(c, 3, l.seed);
                        Vec3 d = new Vec3(Math.sin(a), 0, Math.cos(a));
                        MOTES.add(new Mote(feet.add(d.scale(sc * 8)).add(0, 0.12, 0), d.scale(1.8 + h32(c, 4, l.seed)).add(0, 2.2, 0), now, 520,
                                c % BoneArt.CHIPS.length, -1));
                    }
                }
            }
            if (shrink <= 0.05f) continue;
            drawShackle(buffers, m, eye, feet.add(0, 0.02 - sink, 0), l.yaw, sc * squeeze * shrink, open, t >= CRACK ? 1 : 0);
            // the cold glint at the clasp each time the fracture is renewed
            if (since >= 0 && since < 110 && Double.isNaN(l.broke)) {
                Vec3 clasp = feet.add(Math.sin(l.yaw) * -sc * 9, 0.25, Math.cos(l.yaw) * -sc * 9);
                sprite(buffers, m, rel(clasp, eye), right, up, PX, BoneArt.GLINT);
            }
            if (Double.isNaN(l.broke)) glow.add(new float[] {(float) feet.x, (float) feet.y + 0.1f, (float) feet.z, 0.05f, 0.7f});
        }
        MOTES.removeIf(mo -> now - mo.start() > mo.life());
        for (Mote mo : MOTES) {
            double k = (now - mo.start()) / 1000;
            if (k < 0) continue;
            Vec3 p = mo.at().add(mo.v().scale(k)).add(0, -(mo.chip() >= 0 ? 9 : 2.5) * k * k, 0);
            Vector3f c = rel(p, eye);
            if (mo.chip() >= 0) sprite(buffers, m, c, right, up, PX, BoneArt.CHIPS[mo.chip()]);
            else PixelCanvas.square(buffers, m, c, right, up, PX,
                    BoneArt.COL[BoneArt.KEYS.indexOf(BoneArt.CHALK.charAt(mo.chalk()))]);
        }
        buffers.endBatch(PixelCanvas.squares());
        if (!glow.isEmpty()) {
            var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            for (float[] g : glow)
                SoftFx.billboard(out, m, new Vector3f((float) (g[0] - eye.x), (float) (g[1] - eye.y), (float) (g[2] - eye.z)), right, up, g[4], 0,
                        0xDCEFFF, g[3]);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
    }

    /** The shackle at {@code feet}, its clasp toward {@code yaw}'s back, its halves {@code open} degrees out. */
    private static void drawShackle(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vec3 feet, double yaw, float sc, float open, int tex) {
        Matrix4f[] base = MESH.pose("idle", 0);
        if (base == null) return;
        Vector3f f = new Vector3f((float) Math.sin(yaw), 0, (float) Math.cos(yaw)), u = new Vector3f(0, 1, 0), r = new Vector3f(u).cross(f);
        Matrix4f frame = FxMesh.frame(rel(feet, eye), r, u, f, sc);
        Matrix4f[] pose = new Matrix4f[base.length];
        float a = (float) Math.toRadians(open);
        for (int i = 0; i < base.length; i++) {
            String n = MESH.nodeName(i);
            pose[i] = "left".equals(n) ? new Matrix4f(base[i]).rotateY(a) : "right".equals(n) ? new Matrix4f(base[i]).rotateY(-a) : base[i];
        }
        MESH.draw(buffers, tex, m, frame, pose, i -> true, 0xFFFFFF, 255);
    }

    private static void sprite(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f r, Vector3f u, float p, String[] g) {
        Vector3f q = new Vector3f();
        int h = g.length;
        for (int y = 0; y < h; y++) {
            int w = g[y].length();
            for (int x = 0; x < w; x++) {
                char ch = g[y].charAt(x);
                if (ch == '.') continue;
                q.set(c).add(new Vector3f(r).mul((x + 0.5f - w / 2f) * p)).add(new Vector3f(u).mul((h / 2f - y - 0.5f) * p));
                PixelCanvas.square(buffers, m, q, r, u, p, BoneArt.COL[BoneArt.KEYS.indexOf(ch)]);
            }
        }
    }

    private static double backOut(double t) {
        double c = 1.4, s = t - 1;
        return 1 + (c + 1) * s * s * s + c * s * s;
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }
}
