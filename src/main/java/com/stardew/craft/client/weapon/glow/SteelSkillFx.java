package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.CameraShakeState;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.combat.skill.handler.LightCounterSkillHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The steel smallsword's light counter, "a circle, then a line" (钢制轻剑/设计.md):
 * <ul>
 * <li>Guard: six ghost smallswords ({@code steel_ring}, built and animated in Blockbench) fan out from the held
 * sword's angle into an upright ring before the caster, hilts in, points out and leaning forward, the hole in the
 * middle framing whatever comes. The ring turns slowly (the circular parry) while a sheen runs up one blade after
 * another. If the window closes with nothing caught, each blade folds back into the middle.</li>
 * <li>Parry: the ring snaps a third of a turn and recoils, the guard-side blade flashes white, a spark star
 * ({@link SteelArt#STAR}) pops on it and sparks run off round the rim; hot sparks fly and fall.</li>
 * <li>Riposte: the six blades turn their points forward and close into one, which runs straight to the target,
 * leaving a thin steel line ({@link SteelArt#LINE_MID}); a touché mark where it went in.</li>
 * </ul>
 * Light only supports: a faint cold glow in the ring, a white-then-warm flash on the parry, a white flash at the touché.
 * Presentation only: the server owns the window, the parry and the hit.
 */
public final class SteelSkillFx {
    private static final DendriteMesh RING = new DendriteMesh("steel_ring", "steel_ring_paint", "steel_ring_flash");
    private static final double WINDOW = LightCounterSkillHandler.WINDOW_TICKS * 50.0;
    /** Model unit in blocks: one texel to the world's pixel, as the pixel layer. */
    private static final float S = 1 / 16f, U = 1 / 16f;
    private static final double OPEN = 200, FOLD = 220, PARRY = 240, CONVERGE_AT = 140, CONVERGE = 120, THRUST = 100,
            GIVE_UP = 700, LINE_LIFE = 380;
    /** The blade the parry lands on: the one up-left, on the guard side (geo.py slot 1, at 150°). */
    private static final int GUARD_SIDE = 1;
    /** Order the sheen runs the blades in, and how long it takes each. */
    private static final int[] SHEEN = {0, 1, 2, 3, 4, 5};
    private static final double SHEEN_MS = 120;
    private static final int COLD = 0xD6E4F4, WARM = 0xFFB458, WHITE = 0xF4F8FC;

    private static final class Guard {
        final int caster;
        final double born;
        double parry = -1, thrustAt = -1;
        @Nullable Vec3 target;
        Vec3 centre = Vec3.ZERO, look = new Vec3(0, 0, 1);
        boolean folded, sparked;

        Guard(int caster, double born) {
            this.caster = caster;
            this.born = born;
        }
    }

    private record Line(Vec3 from, Vec3 to, double born) {}

    private record Mark(Vec3 at, double born) {}

    private record Spark(Vector3f o, Vector3f v, double born, double life, String cols) {}

    private static final Map<Integer, Guard> GUARDS = new HashMap<>();
    private static final List<Line> LINES = new ArrayList<>();
    private static final List<Mark> MARKS = new ArrayList<>();
    private static final List<Spark> SPARKS = new ArrayList<>();

    private SteelSkillFx() {}

    public static void clear() {
        GUARDS.clear();
        LINES.clear();
        MARKS.clear();
        SPARKS.clear();
    }

    /** The guard opens. */
    public static void guard(int caster, double now) {
        GUARDS.put(caster, new Guard(caster, now));
        var mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(caster);
        if (e != null) mc.level.playLocalSound(e.getX(), e.getEyeY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.6f, 1.7f, false);
    }

    /** Something was caught: the parry. */
    public static void parry(ClientLevel level, int caster, double now) {
        Guard g = GUARDS.get(caster);
        if (g == null || g.folded || now - g.born > WINDOW + 300) {
            g = new Guard(caster, now - OPEN);
            GUARDS.put(caster, g);
        }
        g.parry = now;
        Entity e = level.getEntity(caster);
        if (e == null) return;
        g.centre = centre(e, 1);
        g.look = e.getViewVector(1);
        Vec3 at = g.centre;
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.9f, false);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.7f, 1.5f, false);
        if (e == Minecraft.getInstance().player) CameraShakeState.kick(0.05f, 3, 0);
    }

    /** The riposte lands on {@code point} at {@code at}. */
    public static void riposte(ClientLevel level, Vec3 point, @Nullable Entity caster, double at) {
        Guard g = caster == null ? null : GUARDS.get(caster.getId());
        if (g == null || g.parry < 0) {
            // seen without the parry (joined late, or effects toggled): just the line and the mark
            Vec3 from = caster != null ? caster.getEyePosition().add(0, -0.3, 0) : point.add(0, 0, 1);
            LINES.add(new Line(from, point, at));
        } else {
            g.target = point;
            g.thrustAt = at;
        }
        MARKS.add(new Mark(point, at));
        level.playLocalSound(point.x, point.y, point.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.5f, 1.6f, false);
        level.playLocalSound(point.x, point.y, point.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.7f, 2.0f, false);
        Vector3f o = new Vector3f((float) point.x, (float) point.y, (float) point.z);
        int seed = (int) at;
        for (int i = 0; i < 3; i++) {
            double a = h32(i, seed, 15) * Math.PI * 2;
            SPARKS.add(new Spark(o, new Vector3f((float) Math.cos(a) * 1.4f, 0.8f + (float) h32(i, seed, 16), (float) Math.sin(a) * 1.4f),
                    at, 360 + 160 * h32(i, seed, 17), "WISM"));
        }
    }

    /** A crit blade hit: two steel chips knocked off the point, thrown up and out, then falling. */
    public static void hitChips(Vec3 point, double at, int seed) {
        Vector3f o = new Vector3f((float) point.x, (float) point.y, (float) point.z);
        for (int i = 0; i < 2; i++) {
            double a = h32(i, seed, 21) * Math.PI * 2;
            SPARKS.add(new Spark(o, new Vector3f((float) Math.cos(a) * 1.6f, 1.2f + (float) h32(i, seed, 22), (float) Math.sin(a) * 1.6f),
                    at, 420 + 140 * h32(i, seed, 23), "WISM"));
        }
    }

    /** The ring's middle: before the caster's eyes and a little low, so the hole frames what is in front. */
    private static Vec3 centre(Entity e, float partial) {
        Vec3 eye = e.getEyePosition(partial), look = e.getViewVector(partial);
        boolean fp = e == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        // seen from behind, further out and at eye height, so the body does not cover it
        return eye.add(look.scale(fp ? 1.5 : 1.9)).add(0, fp ? -0.12 : -0.05, 0);
    }

    /** Model space to camera-relative blocks: north face towards the caster, turned {@code spin} radians about the look. */
    private static Matrix4f frame(Vec3 at, Vec3 look, double spin, Vec3 eye, float scale) {
        Vector3f f = new Vector3f((float) look.x, (float) look.y, (float) look.z).normalize();
        Vector3f up = new Vector3f(0, 1, 0);
        if (Math.abs(f.dot(up)) > 0.98f) up.set(0, 0, 1);
        up.sub(new Vector3f(f).mul(f.dot(up))).normalize();
        up.rotateAxis((float) spin, f.x, f.y, f.z);
        Vector3f r = new Vector3f(f).cross(up);
        return FxMesh.frame(new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z)), r, up, f, scale);
    }

    /** A point on blade {@code k}, {@code x} model units out from its pommel (its node's origin), through the frame. */
    private static Vector3f onBlade(Matrix4f frame, Matrix4f[] pose, int k, float x) {
        return new Matrix4f(frame).mul(pose[2 + 2 * k]).transformPosition(new Vector3f(x, 0, 0));
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        List<Runnable> glow = new ArrayList<>(), pix = new ArrayList<>();
        var it = GUARDS.values().iterator();
        while (it.hasNext()) {
            Guard g = it.next();
            if (!ring(g, level, m, buffers, eye, right, up, now, partial, glow, pix)) it.remove();
        }
        // the riposte lines
        LINES.removeIf(l -> now - l.born > LINE_LIFE);
        VertexConsumer lightOut = null;
        for (Mark k : MARKS) {
            double age = now - k.born;
            if (age >= 0 && age < 70) halo(lightOut, m, rel(k.at, eye), right, up, 0.3f, WHITE, 0.4f * (1 - (float) (age / 70)));
        }
        for (Line l : LINES) {
            double age = now - l.born;
            if (age < 0 || age > 140) continue;
            float a = 0.18f * (1 - (float) (age / 140));
            for (int i = 1; i < 4; i++) halo(lightOut, m, rel(l.from.lerp(l.to, i / 4.0), eye), right, up, 0.14f, COLD, a);
        }
        glow.forEach(Runnable::run);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        // hot sparks: falling voxels, white to ember
        SPARKS.removeIf(s -> now - s.born > s.life);
        VertexConsumer vox = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        Quaternionf q = new Quaternionf();
        for (Spark s : SPARKS) {
            double age = now - s.born;
            if (age < 0) continue;
            Vector3f p = fly(s.o, s.v, age).sub((float) eye.x, (float) eye.y, (float) eye.z);
            int step = Math.min(3, (int) (age / s.life * 4));
            q.identity().rotateY((float) (age / 90));
            cube(vox, m, p, q, U * (step < 2 ? 0.8f : 0.55f), SteelArt.COL[SteelArt.KEYS.indexOf(s.cols.charAt(step))]);
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        // the pixel layer, facing the camera
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE);
        pix.forEach(Runnable::run);
        for (Line l : LINES) line(out, m, l, now, eye, camera);
        MARKS.removeIf(k -> now - k.born > SteelArt.TOUCHE_MS[3]);
        for (Mark k : MARKS) {
            double age = now - k.born;
            if (age < 0) continue;
            int f = age < SteelArt.TOUCHE_MS[1] ? 0 : age < SteelArt.TOUCHE_MS[2] ? 1 : 2;
            // just off the target, towards the camera
            Vector3f c = rel(k.at, eye);
            c.mul(Math.max(0.2f, c.length() - 0.3f) / Math.max(1e-3f, c.length()));
            board(out, m, c, right, up, SteelArt.TOUCHE[f], U, false);
        }
        buffers.endBatch(WeaponEffectRenderTypes.IMPACT_EDGE);
    }

    /** One caster's ring this frame; false once it is over. */
    private static boolean ring(Guard g, ClientLevel level, Matrix4f m, MultiBufferSource.BufferSource buffers, Vec3 eye, Vector3f right,
            Vector3f up, double now, float partial, List<Runnable> glow, List<Runnable> pix) {
        double age = now - g.born;
        if (age < 0) return true;
        Entity e = level.getEntity(g.caster);
        if (e == null || age > WINDOW + 1500) return false;
        boolean parried = g.parry >= 0;
        double pAge = parried ? now - g.parry : -1;
        // follow the caster until the parry; from then the ring holds where it caught the blow
        if (!parried) {
            g.centre = centre(e, partial);
            g.look = e.getViewVector(partial);
        }
        double spin = Math.toRadians(50) * Math.min(age, parried ? age - pAge : age) / 1000;
        String anim;
        double t;
        boolean fold = false;
        if (!parried) {
            if (age > WINDOW) {
                fold = true;
                if (!g.folded) {
                    g.folded = true;
                    level.playLocalSound(g.centre.x, g.centre.y, g.centre.z, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.3f,
                            1.5f, false);
                }
                if (age > WINDOW + FOLD) return false;
                anim = "fold";
                t = age - WINDOW;
            } else if (age < OPEN) {
                anim = "open";
                t = age;
            } else {
                anim = "idle";
                t = (age - OPEN) % 1000;
            }
        } else if (g.thrustAt < 0 && pAge > GIVE_UP) {
            // the riposte never came (the attacker was gone): fold away
            if (pAge > GIVE_UP + FOLD) return false;
            anim = "fold";
            t = pAge - GIVE_UP;
        } else if (pAge < CONVERGE_AT) {
            anim = "parry";
            t = pAge;
        } else {
            anim = "converge";
            t = Math.min(CONVERGE, pAge - CONVERGE_AT);
        }
        Matrix4f[] p = RING.pose(anim, (float) (t / 1000));
        if (p == null) return true;
        // the thrust: the closed blades run from the ring to the target, arriving when the riposte lands
        Vec3 at = g.centre, look = g.look;
        if (g.thrustAt >= 0 && g.target != null) {
            double start = Math.max(g.parry + CONVERGE_AT + CONVERGE, g.thrustAt - THRUST);
            double k = (now - start) / Math.max(1, g.thrustAt - start);
            Vec3 dir = g.target.subtract(g.centre);
            if (dir.lengthSqr() > 1e-4) look = dir.normalize();
            if (k >= 0) {
                if (!g.sparked) {
                    g.sparked = true;
                    LINES.add(new Line(g.centre, g.target, g.thrustAt));
                    level.playLocalSound(g.centre.x, g.centre.y, g.centre.z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.4f,
                            1.7f, false);
                }
                if (k > 1.25) return false;
                at = g.centre.add(dir.scale(Math.min(1.15, k)));
            }
        }
        Matrix4f frame = frame(at, look, spin, eye, S);
        boolean flash = parried && pAge < 130;
        RING.draw(buffers, 0, m, frame, p, i -> !flash || i < 2 + 2 * GUARD_SIDE || i > 3 + 2 * GUARD_SIDE, 0xFFFFFF, 255);
        if (flash) RING.draw(buffers, 1, m, frame, p, i -> i == 2 + 2 * GUARD_SIDE || i == 3 + 2 * GUARD_SIDE, 0xFFFFFF, 255);
        Vector3f c = rel(at, eye);
        // light: a faint cold glow in the ring; on the parry a white flash, then warm
        if (!parried && !fold) glow.add(() -> halo(null,
                m, c, right, up, 0.6f, COLD, 0.1f * (float) Math.min(1, age / OPEN)));
        if (parried && pAge < 240) {
            Vector3f hit = onBlade(frame, p, GUARD_SIDE, 6);
            float a = pAge < 80 ? 0.45f * (1 - (float) (pAge / 80)) : 0, w = pAge < 80 ? 0 : 0.3f * (1 - (float) ((pAge - 80) / 160));
            glow.add(() -> {
                VertexConsumer o = null;
                if (a > 0) halo(o, m, hit, right, up, 0.45f, WHITE, a);
                if (w > 0) halo(o, m, hit, right, up, 0.35f, WARM, w);
            });
        }
        // hot sparks off the parry, once
        if (parried && !g.sparked && g.thrustAt < 0 && pAge < 60 && SPARKS.stream().noneMatch(s -> s.born == g.parry)) {
            Vector3f hit = onBlade(frame, p, GUARD_SIDE, 6).add((float) eye.x, (float) eye.y, (float) eye.z);
            for (int i = 0; i < 7; i++) {
                double a = h32(i, (int) g.parry, 5) * Math.PI * 2, sp = 2.2 + 2.6 * h32(i, (int) g.parry, 6);
                Vector3f v = new Vector3f(right).mul((float) (Math.cos(a) * sp)).add(new Vector3f(up).mul((float) (Math.abs(Math.sin(a)) * sp * 0.8 + 0.8)));
                SPARKS.add(new Spark(hit, v, g.parry, 300 + 220 * h32(i, (int) g.parry, 7), "YORB"));
            }
        }
        // pixel layer
        if (!parried && !fold && age > OPEN) {
            double s = (age - OPEN) % (SHEEN.length * SHEEN_MS);
            int k = SHEEN[(int) (s / SHEEN_MS)];
            double along = (s % SHEEN_MS) / SHEEN_MS;
            Vector3f at2 = onBlade(frame, p, k, 4.5f + 9 * (float) along);
            int f = along < 0.25 ? 0 : along < 0.8 ? 1 : 2;
            pix.add(() -> board(Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE), m, at2,
                    right, up, SteelArt.GLINT[f], U, false));
        }
        if (parried && pAge < SteelArt.STAR_MS[3]) {
            int f = pAge < SteelArt.STAR_MS[1] ? 0 : pAge < SteelArt.STAR_MS[2] ? 1 : 2;
            Vector3f hit = onBlade(frame, p, GUARD_SIDE, 6);
            pix.add(() -> board(Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE), m, hit,
                    right, up, SteelArt.STAR[f], U, false));
            // sparks running off round the rim, both ways, half a turn in 200 ms
            if (pAge < 220) {
                Matrix4f still = frame(at, look, spin, eye, S);
                double k = pAge / 200;
                int rf = Math.min(2, (int) (k * 3));
                for (int side = -1; side <= 1; side += 2) {
                    double a = Math.toRadians(150) + side * Math.PI * k;
                    float rr = 15.5f;
                    Vector3f pt = still.transformPosition(new Vector3f((float) (Math.cos(a) * rr), (float) (Math.sin(a) * rr), 0));
                    pix.add(() -> board(Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE), m,
                            pt, right, up, SteelArt.RUN[rf], U, false));
                }
            }
        }
        return true;
    }

    /** The riposte's line, from the ring to the target: goes out from the caster's end, the sides before the core. */
    private static void line(VertexConsumer out, Matrix4f m, Line l, double now, Vec3 eye, Camera camera) {
        double age = now - l.born;
        if (age < 0) return;
        Vector3f a = rel(l.from, eye), b = rel(l.to, eye);
        Vector3f along = new Vector3f(b).sub(a);
        float len = along.length();
        if (len < 0.1f) return;
        along.div(len);
        Vector3f view = new Vector3f(a).add(b).mul(0.5f).normalize();
        Vector3f across = new Vector3f(view).cross(along);
        if (across.lengthSquared() < 1e-6) return;
        across.normalize();
        if (across.y < 0) across.negate();
        int n = Math.max(14, Math.round(len / U));
        String[] tail = SteelArt.LINE_TAIL, head = SteelArt.LINE_HEAD;
        int rows = SteelArt.LINE_MID.length;
        double gone = Math.max(0, (age - 60) / (LINE_LIFE - 60));
        for (int col = 0; col < n; col++) {
            double pos = col / (double) n;
            for (int r = 0; r < rows; r++) {
                char ch;
                if (col < tail[0].length()) ch = tail[r].charAt(col);
                else if (col >= n - head[0].length()) ch = head[r].charAt(col - (n - head[0].length()));
                else ch = SteelArt.LINE_MID[r].charAt(0);
                if (ch == '.') continue;
                boolean core = ch == 'W';
                double cut = gone * 1.25 - (core ? 0.18 : 0) + 0.06 * h32(col / 2, r, 41);
                if (pos < cut) continue;
                Vector3f p = new Vector3f(a).add(new Vector3f(along).mul((col + 0.5f) * len / n))
                        .add(new Vector3f(across).mul((rows / 2f - r - 0.5f) * U));
                quad(out, m, p, along, across, U / 2, SteelArt.COL[SteelArt.KEYS.indexOf(ch)]);
            }
        }
    }

    /** A hand-drawn sprite centred on {@code c}, one cell = {@code cell} blocks. */
    private static void board(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, String[] g, float cell, boolean mirror) {
        for (int r = 0; r < g.length; r++) {
            for (int k = 0; k < g[r].length(); k++) {
                int i = SteelArt.KEYS.indexOf(g[r].charAt(k));
                if (i < 0) continue;
                float x = (k - g[r].length() / 2f + 0.5f) * cell * (mirror ? -1 : 1), y = (g.length / 2f - r - 0.5f) * cell;
                quad(out, m, new Vector3f(c).add(new Vector3f(right).mul(x)).add(new Vector3f(up).mul(y)), right, up, cell / 2, SteelArt.COL[i]);
            }
        }
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    private static Vector3f fly(Vector3f o, Vector3f v, double ms) {
        float g = 14, k = 2.4f;
        double t = ms / 1000, e = (1 - Math.exp(-k * t)) / k;
        return new Vector3f((float) (o.x + v.x * e), (float) (o.y + v.y * e - g * (t - e) / k), (float) (o.z + v.z * e));
    }

    /** Soft round light (the shared glow sprite, added). */
    private static void halo(VertexConsumer unused, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float size, int rgb, float a) {
        SoftFx.billboard(Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(SoftFx.Sprite.GLOW.add()), m, c, right, up, size,
                0, rgb, a);
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float h, int argb) {
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float rx = right.x * h, ry = right.y * h, rz = right.z * h, ux = up.x * h, uy = up.y * h, uz = up.z * h;
        PortVertex.of(out).addVertex(m, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz).setColor(r, g, b, a).endVertex();
    }

    /** A voxel turned {@code q}: top full, sides 80/60 %, bottom half. */
    private static void cube(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float size, int argb) {
        float h = size / 2;
        Vector3f[] v = new Vector3f[8];
        for (int i = 0; i < 8; i++) v[i] = q.transform(new Vector3f((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h)).add(c);
        int[][] faces = {{2, 3, 7, 6}, {0, 4, 5, 1}, {0, 1, 3, 2}, {4, 6, 7, 5}, {1, 5, 7, 3}, {0, 2, 6, 4}};
        float[] shade = {1f, 0.5f, 0.8f, 0.8f, 0.6f, 0.6f};
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        for (int f = 0; f < 6; f++) {
            int cr = Math.round(r * shade[f]), cg = Math.round(g * shade[f]), cb = Math.round(b * shade[f]);
            for (int k : faces[f]) PortVertex.of(out).addVertex(m, v[k].x, v[k].y, v[k].z).setColor(cr, cg, cb, 255).endVertex();
        }
    }
}
