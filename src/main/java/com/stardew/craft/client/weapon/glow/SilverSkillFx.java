package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The silver saber's foldback, "rewind" (银刀/设计.md): a silver pocket watch whose second hand sweeps the window.
 * <ul>
 * <li>The blink out: dial ticks laid across the way on the ground like a rule's graduations, lighting one after another and dying
 * ({@link SilverArt#TICK_MAJOR}); a cold flash where the caster lands.</li>
 * <li>The window: a silver pocket watch ({@code silver_watch}, built and animated in Blockbench) hangs above and to the
 * right of where the caster landed, its face turned back toward where they stood; the lid springs open and the second hand jumps round once in twelve
 * ticks over the window, each tick heard; a short chain sways from the bow.</li>
 * <li>Coming home (a blink back onto the mark): ticks run along the way back, the hand spins back to twelve, the lid
 * snaps shut with a white flash and a glint, and the watch shrinks away.</li>
 * <li>Staying or running out: the lid closes slowly and the watch tips over and sinks away.</li>
 * <li>The empty dash: ticks laid along the dash behind the caster.</li>
 * </ul>
 * Presentation only: the server owns the blink, the window and the hits.
 */
public final class SilverSkillFx {
    private static final DendriteMesh WATCH = new DendriteMesh("silver_watch", "silver_watch_paint", "silver_watch_flash");
    private static final float S = 0.6f / 12, U = 1 / 16f;
    private static final double OPEN = 120, REWIND = 150, SHRINK = 100, CLOSE = 250, STEP = 0.2, TICK_GAP = 12, TICK_LIT = 120,
            TICK_DIM = 160;
    private static final int COLD = 0xE6EBF2;

    private static final class Watch {
        final Vec3 mark;
        @Nullable Vec3 at;
        final double start, window;
        double end = -1;
        boolean home;
        int lastTick = -1;

        Watch(@Nullable Vec3 at, Vec3 mark, double start, double window) {
            this.at = at;
            this.mark = mark;
            this.start = start;
            this.window = window;
        }
    }

    /** A line of dial ticks from {@code from} to {@code to}; with {@code follow >= 0} its far end follows that entity until {@code hold}. */
    private record Ticks(Vec3 from, Vec3 to, int follow, double start, double hold) {}

    private record Flash(Vec3 at, double start) {}

    private static final Map<Integer, Watch> WATCHES = new HashMap<>();
    /** Where each caster's last blink landed and when, to hang the watch by; the window may open just before or after it. */
    private record Landed(Vec3 at, double time) {}

    private static final Map<Integer, Landed> LANDED = new HashMap<>();
    private static final List<Ticks> TICKS = new ArrayList<>();
    private static final List<Flash> FLASHES = new ArrayList<>();

    private SilverSkillFx() {}

    public static void clear() {
        WATCHES.clear();
        LANDED.clear();
        TICKS.clear();
        FLASHES.clear();
    }

    private static Vec3 chest(Vec3 feet) {
        return feet.add(0, 0.9, 0);
    }

    /** A blink from {@code from} to {@code to}: out, or home onto the mark. */
    public static void blink(ClientLevel level, int caster, Vec3 from, Vec3 to, double now) {
        TICKS.add(new Ticks(chest(from), chest(to), -1, now, 0));
        FLASHES.add(new Flash(chest(to), now));
        Watch w = WATCHES.get(caster);
        if (w != null && w.end < 0 && w.at == null && w.mark.distanceToSqr(chest(from)) < 1.2) w.at = hang(w.mark, to);
        else if (w != null && w.end < 0 && w.mark.distanceToSqr(chest(to)) < 1.2) {
            w.home = true;
            w.end = now;
            level.playLocalSound(to.x, to.y + 1.9, to.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.6f, 2.0f, false);
            level.playLocalSound(to.x, to.y + 1.9, to.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.7f, 1.8f, false);
        }
        else LANDED.put(caster, new Landed(to, now));
        level.playLocalSound(to.x, to.y + 1, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.5f, false);
    }

    /** The foldback window opened at {@code origin} for {@code ticks}. */
    public static void anchor(ClientLevel level, int caster, Vec3 origin, int ticks, double now) {
        Landed landed = LANDED.get(caster);
        boolean fresh = landed != null && now - landed.time < 300 && landed.at.distanceToSqr(origin) > 1;
        Watch w = new Watch(fresh ? hang(chest(origin), landed.at) : null, chest(origin), now, Math.max(1, ticks) * 50.0);
        WATCHES.put(caster, w);
        level.playLocalSound(origin.x, origin.y + 1.9, origin.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.5f, 1.9f, false);
        level.playLocalSound(origin.x, origin.y + 1.9, origin.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.5f, 1.6f, false);
    }

    /**
     * Hung a step beyond where the caster landed, up and to their right, its face turned back toward where they stood:
     * at the top right of their view through the window, and right ahead once they are home.
     */
    private static Vec3 hang(Vec3 mark, Vec3 landed) {
        Vec3 back = mark.subtract(landed).multiply(1, 0, 1);
        Vec3 dir = back.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : back.normalize();
        Vec3 right = new Vec3(dir.z, 0, -dir.x);
        return landed.add(0, 1.9, 0).add(right.scale(0.85)).subtract(dir.scale(1.5));
    }

    /** The foldback window closed. */
    public static void end(ClientLevel level, int caster, double now) {
        Watch w = WATCHES.get(caster);
        if (w == null || w.end >= 0) return;
        w.end = now;
        level.playLocalSound(w.mark.x, w.mark.y + 1, w.mark.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.35f, 1.4f, false);
    }

    /** The empty dash started at {@code from}. */
    public static void dash(ClientLevel level, int caster, Vec3 from, int ticks, double now) {
        TICKS.add(new Ticks(chest(from), chest(from), caster, now, ticks * 50.0));
        level.playLocalSound(from.x, from.y + 1, from.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.4f, false);
    }

    /** A foldback hit: only a short cold flash here; the mark is {@link SilverHitBurst}'s. */
    public static void hit(Vec3 point, double now, boolean cross, int seed) {
        FLASHES.add(new Flash(point, now));
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        if (WATCHES.isEmpty() && TICKS.isEmpty() && FLASHES.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        List<Vector3f> glow = new ArrayList<>();
        List<float[]> glints = new ArrayList<>();
        // the watches
        WATCHES.entrySet().removeIf(e -> {
            Watch w = e.getValue();
            if (w.end >= 0) return now - w.end > (w.home ? REWIND + SHRINK : CLOSE + 40);
            return now - w.start > w.window + 1500;
        });
        for (var e : WATCHES.entrySet()) {
            Watch w = e.getValue();
            double age = now - w.start;
            if (w.at == null && age > 300) {
                // no blink came: hang it by the caster where they are now
                Entity c = level.getEntity(e.getKey());
                if (c != null && c.position().distanceToSqr(w.mark) > 1) w.at = hang(w.mark, c.position());
            }
            if (age < 0 || w.at == null) continue;
            String anim;
            double t;
            float scale = Math.min(1, (float) (age / 60));
            int tex = 0;
            if (w.end >= 0 && w.home) {
                t = now - w.end;
                anim = "rewind";
                if (t > REWIND) scale = 1 - (float) ((t - REWIND) / SHRINK);
                if (t > 100 && t < REWIND + 40) tex = 1;
                if (t > 100 && t < 160) glints.add(new float[] {(float) (w.at.x - eye.x), (float) (w.at.y - eye.y), (float) (w.at.z - eye.z), (float) t});
                t = Math.min(t, REWIND);
            } else if (w.end >= 0) {
                t = Math.min(now - w.end, CLOSE);
                anim = "close";
            } else if (age < OPEN) {
                t = age;
                anim = "open";
            } else {
                t = Math.min(1000, (age - OPEN) / Math.max(1, w.window - OPEN) * 1000);
                anim = "tick";
                int tick = (int) (t / 1000 * 12);
                if (tick != w.lastTick && tick < 12) {
                    w.lastTick = tick;
                    level.playLocalSound(w.at.x, w.at.y, w.at.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.18f,
                            tick % 3 == 0 ? 1.9f : 1.6f, false);
                }
            }
            if (scale <= 0) continue;
            Matrix4f[] p = WATCH.pose(anim, (float) (t / 1000));
            if (p == null) continue;
            // the face (the model's north) turned back toward home
            Vector3f f = new Vector3f((float) (w.at.x - w.mark.x), 0, (float) (w.at.z - w.mark.z));
            if (f.lengthSquared() < 1e-4f) f.set(0, 0, 1);
            f.normalize();
            Vector3f wup = new Vector3f(0, 1, 0), r = new Vector3f(wup).cross(f);
            float bob = (float) (0.03 * Math.sin(age / 1000 * Math.PI * 2 * 0.8));
            Vector3f c = new Vector3f((float) (w.at.x - eye.x), (float) (w.at.y - eye.y) + bob, (float) (w.at.z - eye.z));
            Matrix4f frame = FxMesh.frame(c, r, wup, f, S * scale);
            WATCH.draw(buffers, tex, m, frame, p, i -> true, 0xFFFFFF, 255);
            // the chain from the bow, swaying
            Vector3f bow = new Matrix4f(frame).mul(p[0]).transformPosition(0, 9.5f, 1, new Vector3f());
            float sway = (float) Math.sin(age / 1000 * Math.PI * 2 * 0.7) * 0.5f;
            VertexConsumer vox = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
            for (int k = 0; k < SilverArt.CHAIN.length(); k++) {
                float d = (k + 1) * U * 0.85f * scale;
                Vector3f q = new Vector3f(bow).add(new Vector3f(r).mul((float) Math.sin(sway + 0.9f) * d)).add(0, -(float) Math.cos(sway + 0.9f) * d, 0);
                cube(vox, m, q, U * 0.6f * scale, SilverArt.COL[SilverArt.KEYS.indexOf(SilverArt.CHAIN.charAt(k))]);
            }
            buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
            if (anim.equals("open") && t < 60) glow.add(c);
        }
        // dial ticks along the way
        TICKS.removeIf(k -> now - k.start > k.hold + 40 * TICK_GAP + TICK_LIT + TICK_DIM + 100);
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Ticks k : TICKS) {
            Vec3 to = k.to;
            if (k.follow >= 0) {
                Entity en = level.getEntity(k.follow);
                if (en != null && now - k.start <= k.hold) to = chest(en.getPosition(partial));
            }
            double len = to.distanceTo(k.from);
            Vec3 way = to.subtract(k.from).multiply(1, 0, 1);
            if (way.lengthSqr() < 1e-4) continue;
            way = way.normalize();
            Vector3f along = new Vector3f((float) way.x, 0, (float) way.z), across = new Vector3f((float) -way.z, 0, (float) way.x);
            int n = Math.max(1, (int) (len / STEP));
            for (int i = 0; i <= n; i++) {
                double a = now - k.start - i * TICK_GAP;
                if (a < 0 || a > TICK_LIT + TICK_DIM) continue;
                boolean dim = a > TICK_LIT;
                if (dim && a > TICK_LIT + TICK_DIM - 40 && (i & 1) == 0) continue;
                // laid flat just above the ground, across the way, like the graduations of a rule
                Vec3 at = k.from.lerp(to, i / (double) n).add(0, -0.87, 0);
                String[] g = i % SilverArt.TICK_EVERY == 0 ? SilverArt.TICK_MAJOR : SilverArt.TICK_MINOR;
                Vector3f c = new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z));
                for (int r = 0; r < g.length; r++) {
                    char ch = g[r].charAt(0);
                    if (dim) ch = SilverArt.FADE_TO.charAt(SilverArt.FADE_FROM.indexOf(ch));
                    int col = SilverArt.COL[SilverArt.KEYS.indexOf(ch)];
                    // the tick runs across the way, its colours in order from one end (the long tick ends in sapphire); both faces drawn
                    float off = (r - (g.length - 1) / 2f) * U;
                    quad(out, m, new Vector3f(c).add(new Vector3f(across).mul(off)), across, along, U / 2, col);
                    quad(out, m, new Vector3f(c).add(new Vector3f(across).mul(off)), along, across, U / 2, col);
                }
            }
        }
        // the glint as the lid snaps shut
        for (float[] gl : glints) {
            Vector3f c = new Vector3f(gl[0], gl[1], gl[2]).add(new Vector3f(right).mul(0.12f)).add(new Vector3f(up).mul(0.12f));
            for (int r = 0; r < SilverArt.GLINT.length; r++) {
                for (int q = 0; q < SilverArt.GLINT[r].length(); q++) {
                    char ch = SilverArt.GLINT[r].charAt(q);
                    if (ch == '.') continue;
                    quad(out, m, new Vector3f(c).add(new Vector3f(right).mul((q - 2) * U)).add(new Vector3f(up).mul((2 - r) * U)), right, up, U / 2,
                            SilverArt.COL[SilverArt.KEYS.indexOf(ch)]);
                }
            }
            glow.add(new Vector3f(gl[0], gl[1], gl[2]));
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        // light: cold flashes where the caster lands and where the lid opens or shuts
        FLASHES.removeIf(fl -> now - fl.start > 60);
        for (Flash fl : FLASHES) {
            double a = now - fl.start;
            if (a < 0) continue;
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m,
                    new Vector3f((float) (fl.at.x - eye.x), (float) (fl.at.y - eye.y), (float) (fl.at.z - eye.z)), right, up, 0.3f, 0, COLD,
                    0.3f * (1 - (float) (a / 60)));
        }
        for (Vector3f g : glow) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, g, right, up, 0.28f, 0, COLD, 0.35f);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float h, int argb) {
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float rx = right.x * h, ry = right.y * h, rz = right.z * h, ux = up.x * h, uy = up.y * h, uz = up.z * h;
        PortVertex.of(out).addVertex(m, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz).setColor(r, g, b, 255).endVertex();
    }

    private static void cube(VertexConsumer out, Matrix4f m, Vector3f c, float size, int argb) {
        float h = size / 2;
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float[][] faces = {{-h, h, -h, h, h, -h, h, h, h, -h, h, h}, {-h, -h, -h, -h, -h, h, h, -h, h, h, -h, -h},
                {-h, -h, -h, h, -h, -h, h, h, -h, -h, h, -h}, {-h, -h, h, -h, h, h, h, h, h, h, -h, h},
                {h, -h, -h, h, -h, h, h, h, h, h, h, -h}, {-h, -h, -h, -h, h, -h, -h, h, h, -h, -h, h}};
        float[] shade = {1f, 0.55f, 0.8f, 0.8f, 0.68f, 0.68f};
        for (int f = 0; f < 6; f++) {
            int cr = Math.round(r * shade[f]), cg = Math.round(g * shade[f]), cb = Math.round(b * shade[f]);
            float[] q = faces[f];
            for (int k = 0; k < 4; k++) PortVertex.of(out).addVertex(m, c.x + q[k * 3], c.y + q[k * 3 + 1], c.z + q[k * 3 + 2]).setColor(cr, cg, cb, 255).endVertex();
        }
    }
}
