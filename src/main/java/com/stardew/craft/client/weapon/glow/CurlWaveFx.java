package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
 * The cutlass's crescent slash, "curling wave" (弯刀/设计.md): the sea rises where the blade goes.
 * <ul>
 * <li>As the blade sweeps (the server strikes on the third tick), a wave rises out of the ground along an arc in
 * front of the caster, segment by segment from their right to their left ({@code cutlass_wave}, built and animated in
 * Blockbench): each segment comes up, its wall leans out and its lip curls over, then it crashes down in white spray
 * ({@code cutlass_wave_crash}). A faint sea-green light lies under it.</li>
 * <li>Each crashing segment throws hand-drawn drops ({@link CutlassArt#DROP}) that fall back, and leaves foam on the
 * ground ({@link CutlassArt#FOAM}) that goes from the rim in.</li>
 * <li>A crescent slash hit throws a few drops off the target; its splash mark is {@link WaneHitBurst}'s.</li>
 * </ul>
 * Presentation only: the server owns the sweep, its reach and the hits.
 */
public final class CurlWaveFx {
    private static final DendriteMesh WAVE = new DendriteMesh("cutlass_wave", "cutlass_wave_paint", "cutlass_wave_crash");
    /** When the server strikes, ms after the cast; a segment rises this long before the blade gets to it. */
    private static final double CONTACT = 150, LEAD = 50, STAGGER = 14, LIFE = 470, CRASH = 300, FOAM_LIFE = 900;
    private static final int SEGMENTS = 9;
    private static final float RADIUS = 3.0f, HALF_ARC = (float) Math.toRadians(70), SCALE = 0.0765f, U = 1 / 16f;

    private static final class Sweep {
        final int caster;
        final Vec3 feet, fwd, right;
        final double start;
        final int seed;
        int risen = -1, crashed;
        boolean sounded;

        Sweep(int caster, Vec3 feet, Vec3 fwd, double start, int seed) {
            this.caster = caster;
            this.feet = feet;
            this.fwd = fwd;
            this.right = new Vec3(-fwd.z, 0, fwd.x);
            this.start = start;
            this.seed = seed;
        }

        /** Segment {@code i}'s outward direction: from the caster's right (i = 0) round to their left. */
        Vec3 out(int i) {
            double a = HALF_ARC * (1 - 2.0 * i / (SEGMENTS - 1));
            return fwd.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
        }

        double segStart(int i) {
            return start + CONTACT - LEAD + i * STAGGER;
        }
    }

    private record Drop(Vec3 at, Vec3 v, double start, double floor, boolean big) {}

    private record Foam(Vec3 at, Vec3 along, double start, int shape) {}

    private static final List<Sweep> SWEEPS = new ArrayList<>();
    private static final List<Drop> DROPS = new ArrayList<>();
    private static final List<Foam> FOAM = new ArrayList<>();

    private CurlWaveFx() {}

    public static void clear() {
        SWEEPS.clear();
        DROPS.clear();
        FOAM.clear();
    }

    /** The crescent slash was cast; the wave rises as the blade reaches the third tick. */
    public static void cast(ClientLevel level, Entity caster, double now) {
        Vec3 look = caster.getLookAngle();
        Vec3 fwd = new Vec3(look.x, 0, look.z);
        if (fwd.lengthSqr() < 1e-4) fwd = new Vec3(0, 0, 1);
        SWEEPS.add(new Sweep(caster.getId(), caster.position(), fwd.normalize(), now, (int) now ^ caster.getId()));
        while (SWEEPS.size() > 8) com.stardew.craft.port.PortJava.removeFirst(SWEEPS);
        Vec3 p = caster.position();
        level.playLocalSound(p.x, p.y + 1, p.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7f, 0.85f, false);
    }

    /** The slash was cut short before the third tick: no wave. */
    public static void cancel(int caster, double now) {
        SWEEPS.removeIf(sw -> sw.caster == caster && now - sw.start < CONTACT);
    }

    /** A crescent slash hit: a few drops thrown off the target. */
    public static void hit(Vec3 point, double now, int seed) {
        for (int k = 0; k < 4; k++) {
            float h = PixelNoise.h32(seed, k, 7), g = PixelNoise.h32(seed, k, 11);
            double a = (k + h) * Math.PI / 2;
            DROPS.add(new Drop(point, new Vec3(Math.cos(a) * 1.4, 2.2 + g * 1.4, Math.sin(a) * 1.4), now, point.y - 1.2, k % 2 == 0));
        }
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now) {
        if (SWEEPS.isEmpty() && DROPS.isEmpty() && FOAM.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f wup = new Vector3f(0, 1, 0);
        List<Vector3f> glow = new ArrayList<>();
        for (Iterator<Sweep> it = SWEEPS.iterator(); it.hasNext();) {
            Sweep sw = it.next();
            if (now - sw.segStart(SEGMENTS - 1) > LIFE) {
                it.remove();
                continue;
            }
            for (int i = 0; i < SEGMENTS; i++) {
                double ts = now - sw.segStart(i);
                if (ts < 0 || ts > LIFE) continue;
                Vec3 d = sw.out(i), at = sw.feet.add(d.scale(RADIUS));
                if (i > sw.risen) {
                    sw.risen = i;
                    if (!sw.sounded) {
                        sw.sounded = true;
                        level.playLocalSound(at.x, at.y + 0.5, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.5f, 1.2f, false);
                    }
                }
                Vector3f f = new Vector3f((float) d.x, 0, (float) d.z), r = new Vector3f(wup).cross(f);
                Vector3f c = new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z));
                Matrix4f frame = FxMesh.frame(c, r, wup, f, SCALE);
                Matrix4f[] p = WAVE.pose("wave", (float) (ts / 1000));
                if (p == null) continue;
                WAVE.draw(buffers, ts > CRASH ? 1 : 0, m, frame, p, n -> true, 0xFFFFFF, 255);
                if (ts < CRASH + 50) glow.add(new Vector3f(c).add(0, 0.45f, 0));
                // crashing: drops off the lip, foam where it lands, a splash
                if (ts > CRASH && (sw.crashed & 1 << i) == 0) {
                    sw.crashed |= 1 << i;
                    Vec3 lip = at.add(0, 0.85, 0).add(d.scale(0.25));
                    for (int k = 0; k < 3; k++) {
                        float h = PixelNoise.h32(sw.seed, i * 5 + k, 3), g = PixelNoise.h32(sw.seed, i * 5 + k, 5);
                        Vec3 v = d.scale(1.2 + 1.3 * h).add(sw.right.scale((g - 0.5) * 1.6)).add(0, 1.6 + 1.6 * g, 0);
                        DROPS.add(new Drop(lip, v, now, at.y + 0.02, k == 0));
                    }
                    Vec3 along = new Vec3(-d.z, 0, d.x);
                    FOAM.add(new Foam(at.add(d.scale(0.5)).add(0, 0.03, 0), along, now, (sw.seed + i) % 3));
                    if (i % 2 == 0) level.playLocalSound(at.x, at.y + 0.5, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.22f,
                            0.9f + 0.4f * PixelNoise.h32(sw.seed, i, 9), false);
                }
            }
        }
        // pixels: drops and foam
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        DROPS.removeIf(dr -> now - dr.start > 1200);
        for (Iterator<Drop> it = DROPS.iterator(); it.hasNext();) {
            Drop dr = it.next();
            double t = (now - dr.start) / 1000;
            Vec3 p = dr.at.add(dr.v.scale(t)).add(0, -8 * t * t, 0);
            if (p.y < dr.floor) {
                it.remove();
                continue;
            }
            String[] g = dr.big ? CutlassArt.DROP : CutlassArt.DROP_SMALL;
            Vector3f c = new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
            for (int r = 0; r < g.length; r++) {
                for (int k = 0; k < g[r].length(); k++) {
                    char ch = g[r].charAt(k);
                    if (ch == '.') continue;
                    quad(out, m, new Vector3f(c).add(new Vector3f(right).mul((k - g[r].length() / 2f + 0.5f) * U))
                            .add(new Vector3f(up).mul((g.length / 2f - r - 0.5f) * U)), right, up, U / 2, CutlassArt.RAMP[ch - '0']);
                }
            }
        }
        FOAM.removeIf(fo -> now - fo.start > FOAM_LIFE);
        Vector3f along = new Vector3f(), across = new Vector3f();
        for (Foam fo : FOAM) {
            double k = (now - fo.start) / FOAM_LIFE;
            String[] g = CutlassArt.FOAM[fo.shape];
            along.set((float) fo.along.x, 0, (float) fo.along.z);
            across.set((float) -fo.along.z, 0, (float) fo.along.x);
            Vector3f c = new Vector3f((float) (fo.at.x - eye.x), (float) (fo.at.y - eye.y), (float) (fo.at.z - eye.z));
            float cell = U * 1.4f;
            for (int r = 0; r < g.length; r++) {
                for (int q = 0; q < g[r].length(); q++) {
                    char ch = g[r].charAt(q);
                    if (ch == '.') continue;
                    // goes from the rim in: cells with an empty neighbour first
                    boolean rim = q == 0 || r == 0 || q == g[r].length() - 1 || r == g.length - 1
                            || g[r].charAt(q - 1) == '.' || g[r].charAt(q + 1) == '.' || g[r - 1].charAt(q) == '.' || g[r + 1].charAt(q) == '.';
                    if (k > (rim ? 0.55 : 0.8)) continue;
                    int step = ch - '0' - (k > 0.35 ? 1 : 0);
                    Vector3f p = new Vector3f(c).add(new Vector3f(along).mul((q - g[r].length() / 2f) * cell))
                            .add(new Vector3f(across).mul((r - g.length / 2f) * cell));
                    quad(out, m, p, along, across, cell / 2, CutlassArt.RAMP[step]);
                    quad(out, m, p, across, along, cell / 2, CutlassArt.RAMP[step]);
                }
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Vector3f g : glow) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, g, right, up, 0.85f, 0, 0x6CC4C0, 0.12f);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float h, int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        float rx = right.x * h, ry = right.y * h, rz = right.z * h, ux = up.x * h, uy = up.y * h, uz = up.z * h;
        PortVertex.of(out).addVertex(m, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz).setColor(r, g, b, 255).endVertex();
    }
}
