package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.GuardSpineVisuals;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.combat.network.GuardSpineStatePayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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

import com.stardew.craft.port.PortVertex;
/**
 * The iron edge's steel spine fury, "steel spine" (铁刃/设计.md): three iron spine plates ({@code iron_plate}, built
 * in Blockbench) and the blade that takes the heat.
 * <ul>
 * <li>Braced: the plates rise out of the ground round the caster to chest height, ridges out, and circle slowly,
 * kicking up iron filings ({@link IronEdgeArt#FILINGS}).</li>
 * <li>Struck: they clang in closer, go red-hot ({@code iron_plate_hot}) and circle faster, shedding embers; the heat
 * climbs the held blade from the guard to the tip ({@link #blade}, kept from the first version).</li>
 * <li>Not struck in time: the plates stay cold and a white spark runs from spike to spike.</li>
 * <li>The strike: the plates leave the caster one after another and slam into the target as a column of
 * vertebrae, ridges toward the caster, each with a burst of embers (hot) or white sparks (cold); they hold a moment,
 * then drop and sink. The stance ending without a strike sinks them back into the ground.</li>
 * </ul>
 * Presentation only: the server owns the stance, the hit it absorbs and the strike.
 */
public final class IronEdgeFx {
    private static final PixelArtFile ART = new PixelArtFile("iron_edge");
    private static final DendriteMesh PLATE = new DendriteMesh("iron_plate", "iron_plate_paint", "iron_plate_hot");
    private static final int[] HEAT = {0x7A2A1A, 0xA83420, 0xE8682A, 0xFFB648, 0xFFE08A, 0xFFF6D0};
    private static final int W = 0xEFEFE7, L = 0xBFBFBF, M = 0x8D8D96, S = 0x616172, F = 0x5E1E16;
    private static final int PLATES = 3;
    private static final float SCALE = 0.039f, U = 1 / 16f, RADIUS = 1.05f, RADIUS_HOT = 0.8f;
    private static final double RISE = 200, SINK = 300, STAGGER = 40, FLY = 110, HOLD = 150, DROP = 320;

    private static final class Stance {
        final double start;
        double hotAt = -1, endAt = -1, angle, last;
        boolean weak;
        Strike strike;

        Stance(double start, double angle) {
            this.start = start;
            this.angle = angle;
            this.last = start;
        }
    }

    private static final class Strike {
        final Vec3 target, dir;
        final double start;
        final boolean hot;
        Vec3[] from;
        int slammed;

        Strike(Vec3 target, Vec3 dir, double start, boolean hot) {
            this.target = target;
            this.dir = dir;
            this.start = start;
            this.hot = hot;
        }
    }

    private record Mote(Vec3 at, Vec3 v, double start, double life, String[] sprite, int filing, double gravity) {}

    private static final Map<Integer, Stance> STANCES = new HashMap<>();
    private static final List<Strike> STRIKES = new ArrayList<>();
    private static final List<Mote> MOTES = new ArrayList<>();
    private static final Map<Integer, Double> HEATED = new HashMap<>();
    /** When a hot blade struck: it carries its heat through the swing and cools over {@link #AFTERGLOW}. */
    private static final Map<Integer, Double> STRUCK = new HashMap<>();
    private static final double AFTERGLOW = 700;

    private IronEdgeFx() {}

    public static void clear() {
        STANCES.clear();
        STRIKES.clear();
        MOTES.clear();
        HEATED.clear();
        STRUCK.clear();
    }

    /** The caster braced: the plates rise. */
    public static void brace(ClientLevel level, Vec3 feet, int caster, double now) {
        Entity e = level.getEntity(caster);
        double yaw = e != null ? Math.toRadians(-e.getYRot()) : 0;
        STANCES.put(caster, new Stance(now, yaw));
        HEATED.remove(caster);
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI * 2 / 10 + h32(caster, k, 1);
            Vec3 d = new Vec3(Math.sin(a), 0, Math.cos(a));
            MOTES.add(new Mote(feet.add(d.scale(0.5)).add(0, 0.05, 0), d.scale(1.2).add(0, 1.8 + h32(caster, k, 2), 0), now, 450, null,
                    k % IronEdgeArt.FILINGS.length(), 7));
        }
        level.playLocalSound(feet.x, feet.y + 1, feet.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.3f, 1.5f, false);
    }

    /** The braced caster was struck: the plates clang in and go red-hot; the heat starts up the blade. */
    public static void heat(ClientLevel level, Vec3 at, int caster, double now) {
        HEATED.put(caster, now);
        Stance s = STANCES.get(caster);
        if (s != null) s.hotAt = now;
        level.playLocalSound(at.x, at.y + 1, at.z, SoundEvents.ANVIL_HIT, SoundSource.PLAYERS, 0.5f, 1.3f, false);
        level.playLocalSound(at.x, at.y + 1, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4f, 0.8f, false);
    }

    /** The strike landed on the target standing at {@code feet}, struck along {@code dir}: the plates fly to it. */
    public static void strike(ClientLevel level, Vec3 feet, Vec3 dir, boolean hot, int caster, double now) {
        Vec3 d = new Vec3(dir.x, 0, dir.z);
        d = d.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.normalize();
        Strike st = new Strike(feet.add(0, 0.95, 0).subtract(d.scale(0.45)), d, now, hot);
        Stance s = STANCES.get(caster);
        if (s != null && s.strike == null && s.endAt < 0) s.strike = st;
        else {
            // no plates up (another player's stance we never saw): they come up out of the ground at the target
            st.from = new Vec3[PLATES];
            for (int k = 0; k < PLATES; k++) st.from[k] = feet.add(0, -0.4, 0);
            STRIKES.add(st);
        }
        if (hot) STRUCK.put(caster, now);
        HEATED.remove(caster);
        if (hot) level.playLocalSound(feet.x, feet.y + 1, feet.z, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 0.45f, 0.9f, false);
    }

    /**
     * The held blade, drawn over its sprite in item space: {@code phase} 0 waiting, 1 struck and hot, 2 cold.
     * {@code pose} maps the item model (texture centred on the origin, one unit wide) to where it is drawn.
     */
    public static void blade(Matrix4f pose, MultiBufferSource buffers, int holder, int phase, double now) {
        PixelArtFile.Sprite blade = ART.get("blade");
        if (blade == null) return;
        // After the strike the blade keeps its heat through the swing and cools, tip last
        Double struckAt = phase == 1 ? null : STRUCK.get(holder);
        double after = struckAt == null ? -1 : (now - struckAt) / AFTERGLOW;
        if (after > 1) STRUCK.remove(holder);
        if (after >= 0 && after <= 1) phase = 1;
        if (phase < 0) return;
        Double heatedAt = HEATED.get(holder);
        double climb = phase == 1 ? (heatedAt == null ? 1 : Math.min(1.2, (now - heatedAt) / 380.0)) : 0;
        float cool = after > 0 ? (float) after * 4 : 0;
        float half = 1 / 32f + 0.003f, ps = 1 / 16f + 0.002f;
        Vector3f R = new Vector3f(1, 0, 0), U = new Vector3f(0, 1, 0), p = new Vector3f();
        int glintAt = (int) ((now / 700.0 % 1) * 18) - 2;
        for (int i = 0; i < blade.rgb().length; i++) {
            int ax = blade.x()[i], ay = blade.y()[i], role = blade.rgb()[i];
            float t = Math.max(0, Math.min(1, ((ax - ay) + 3) / 17f));
            int col;
            if (phase == 1) {
                if (t > climb) continue;
                if (role == F) col = F;
                else {
                    float bonus = role == W ? 1.2f : role == L ? 0.6f : role == M ? 0 : -0.9f;
                    // the front of the climbing heat is a step hotter; a few pixels shimmer
                    if (climb < 1 && t > climb - 0.12f) bonus += 1;
                    if (h32(ax * 16 + ay, (int) (now / 110), holder) > 0.9f) bonus += 1;
                    int idx = Math.round(t * 4 + bonus - cool);
                    if (cool > 0 && idx < 0) continue;
                    col = HEAT[Math.max(0, Math.min(5, idx))];
                }
            } else {
                if (role != S) continue;
                if (phase == 0) {
                    float breath = 0.5f + 0.5f * (float) Math.sin(now / 260.0);
                    col = SoftFx.ramp(breath, 0x8A90A0, 0xC8CCD8, 0xE6E8EE);
                } else col = Math.abs((ax - ay + 16) - glintAt) <= 1 ? 0xFFFFFF : 0xE6E8EE;
            }
            float cx = (ax * 3 + 1.5f) / 48f - 0.5f, cy = 0.5f - (ay * 3 + 1.5f) / 48f;
            for (int face = -1; face <= 1; face += 2) {
                p.set(cx, cy, face * half);
                PixelCanvas.square(buffers, pose, p, R, U, ps, col);
            }
        }
        // embers coming off the hot blade, rising in the blade's own frame
        if (phase == 1 && climb >= 1 && cool < 2) {
            for (int e = 0; e < 5; e++) {
                double cycle = 640, ph = (now + e * cycle / 5) / cycle;
                int n = (int) Math.floor(ph);
                double k = ph - n;
                int pick = (int) (h32(n, e, holder) * blade.rgb().length);
                int ax = blade.x()[pick], ay = blade.y()[pick];
                float cx = (ax * 3 + 1.5f) / 48f - 0.5f + (float) (h32(n, e + 9, holder) - 0.5) * 0.06f, cy = 0.5f - (ay * 3 + 1.5f) / 48f;
                p.set(cx + (float) (k * 0.05), cy + (float) (k * 0.28), half + 0.01f);
                int col = k < 0.3 ? 0xFFE08A : k < 0.6 ? 0xFFB648 : k < 0.85 ? 0xE8682A : 0xA83420;
                PixelCanvas.square(buffers, pose, p, R, U, 1 / 40f, col);
            }
        }
    }

    private static Vec3 platePos(Stance s, Vec3 feet, int k, double now) {
        double age = now - s.start;
        double rise = Math.min(1, age / RISE);
        double h = -0.5 + 1.5 * (1 - (1 - rise) * (1 - rise)) + 0.05 * Math.sin(now / 300.0 + k * 2.1);
        if (s.endAt >= 0) h -= 1.4 * Math.min(1, (now - s.endAt) / SINK);
        double r = RADIUS;
        if (s.hotAt >= 0) r = RADIUS + (RADIUS_HOT - RADIUS) * Math.min(1, (now - s.hotAt) / 90);
        double a = s.angle + k * Math.PI * 2 / PLATES;
        return feet.add(Math.sin(a) * r, h, Math.cos(a) * r);
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        if (STANCES.isEmpty() && STRIKES.isEmpty() && MOTES.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f wup = new Vector3f(0, 1, 0);
        List<Vector3f> glow = new ArrayList<>();
        // plates round the braced
        for (Iterator<Map.Entry<Integer, Stance>> it = STANCES.entrySet().iterator(); it.hasNext();) {
            var en = it.next();
            Stance s = en.getValue();
            Entity e = level.getEntity(en.getKey());
            if (e == null || s.endAt >= 0 && now - s.endAt > SINK || now - s.start > 20000) {
                it.remove();
                continue;
            }
            int phase = e instanceof LivingEntity le ? GuardSpineVisuals.bladePhase(le) : -1;
            if (s.strike == null && s.endAt < 0 && now - s.start > 300 && (phase < 0 || phase >= GuardSpineStatePayload.CLEAR)) s.endAt = now;
            s.weak = phase == GuardSpineStatePayload.WEAK;
            boolean hot = s.hotAt >= 0;
            s.angle += (now - s.last) / 1000 * Math.toRadians(hot ? 120 : 40);
            s.last = now;
            Vec3 feet = e.getPosition(partial);
            if (s.strike != null) {
                Strike st = s.strike;
                st.from = new Vec3[PLATES];
                for (int k = 0; k < PLATES; k++) st.from[k] = platePos(s, feet, k, now);
                STRIKES.add(st);
                it.remove();
                continue;
            }
            for (int k = 0; k < PLATES; k++) {
                Vec3 p = platePos(s, feet, k, now);
                Vec3 out = p.subtract(feet).multiply(1, 0, 1);
                Vector3f f = out.lengthSqr() < 1e-4 ? new Vector3f(0, 0, 1) : new Vector3f((float) -out.x, 0, (float) -out.z).normalize();
                drawPlate(buffers, m, eye, p, f, wup, 1, hot);
                Vector3f c = rel(p, eye);
                if (hot) {
                    glow.add(c);
                    // embers, but not off a plate passing right by the camera (they would fill the screen)
                    if (p.distanceToSqr(eye) > 1.6 * 1.6 && h32((int) (now / 90), k, en.getKey()) > 0.7f)
                        MOTES.add(new Mote(p.add(0, 0.2, 0), new Vec3(0, 0.6 + h32((int) (now / 90), k, 3), 0), now, 420,
                                IronEdgeArt.EMBER_SMALL, -1, 0));
                }
            }
            // not struck in time: a white spark runs from spike to spike
            if (s.weak) {
                int k = (int) (now / 400) % PLATES;
                Vec3 tip = platePos(s, feet, k, now).add(0, 0.33, 0);
                if ((now % 400) < 160) MOTES.add(new Mote(tip, Vec3.ZERO, now, 60, IronEdgeArt.SPARK, -1, 0));
            }
        }
        // the strike: the plates fly in, slam, hold, drop
        for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext();) {
            Strike st = it.next();
            double age = now - st.start;
            if (age > STAGGER * (PLATES - 1) + FLY + HOLD + DROP) {
                it.remove();
                continue;
            }
            Vector3f f = new Vector3f((float) st.dir.x, 0, (float) st.dir.z);
            for (int k = 0; k < PLATES; k++) {
                double t = age - k * STAGGER;
                Vec3 slot = st.target.add(0, 0.42 - 0.42 * k, 0);
                Vec3 p;
                float scale = 1;
                if (t < 0) p = st.from[k];
                else if (t < FLY) {
                    double q = t / FLY;
                    q = q * q;
                    p = st.from[k].lerp(slot, q).add(0, 0.35 * Math.sin(Math.PI * t / FLY), 0);
                } else {
                    if ((st.slammed & 1 << k) == 0) {
                        st.slammed |= 1 << k;
                        level.playLocalSound(slot.x, slot.y, slot.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.28f, 0.8f + 0.15f * k, false);
                        for (int n = 0; n < 5; n++) {
                            double a = n * Math.PI * 2 / 5 + h32(k, n, 5);
                            Vec3 v = new Vec3(Math.cos(a), 0.6 + h32(k, n, 6), Math.sin(a)).scale(1.6).subtract(st.dir.scale(0.8));
                            MOTES.add(new Mote(slot, v, now, 380, st.hot ? (n % 2 == 0 ? IronEdgeArt.EMBER : IronEdgeArt.EMBER_SMALL) : null,
                                    st.hot ? -1 : 4, 5));
                        }
                        if (!st.hot) MOTES.add(new Mote(slot.subtract(st.dir.scale(0.1)), Vec3.ZERO, now, 70, IronEdgeArt.SPARK, -1, 0));
                    }
                    double u = t - FLY;
                    scale = u < 60 ? 1.25f - 0.25f * (float) (u / 60) : 1;
                    if (u < HOLD) p = slot;
                    else {
                        double d = (u - HOLD) / 1000;
                        p = slot.add(st.dir.scale(-0.4 * d)).add(0, -5 * d * d, 0);
                    }
                    if (u < 60) glow.add(rel(slot, eye));
                }
                drawPlate(buffers, m, eye, p, f, wup, scale, st.hot);
            }
        }
        // pixels
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        MOTES.removeIf(mo -> now - mo.start > mo.life);
        for (Mote mo : MOTES) {
            double t = (now - mo.start) / 1000;
            Vec3 p = mo.at.add(mo.v.scale(t)).add(0, -mo.gravity * t * t, 0);
            Vector3f c = rel(p, eye);
            if (mo.sprite == null) {
                char ch = mo.filing >= 0 && mo.filing < IronEdgeArt.FILINGS.length() ? IronEdgeArt.FILINGS.charAt(mo.filing) : 'S';
                quad(out, m, c, right, up, U / 2, IronEdgeArt.COL[IronEdgeArt.KEYS.indexOf(ch)]);
                continue;
            }
            String[] g = mo.sprite;
            boolean late = (now - mo.start) > mo.life * 0.6;
            for (int r = 0; r < g.length; r++) {
                for (int q = 0; q < g[r].length(); q++) {
                    char ch = g[r].charAt(q);
                    if (ch == '.') continue;
                    if (late && r == 0 && g.length > 1) continue;
                    quad(out, m, new Vector3f(c).add(new Vector3f(right).mul((q - g[r].length() / 2f + 0.5f) * U))
                            .add(new Vector3f(up).mul((g.length / 2f - r - 0.5f) * U)), right, up, U / 2,
                            IronEdgeArt.COL[IronEdgeArt.KEYS.indexOf(ch)]);
                }
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Vector3f g : glow) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, g, right, up, 0.45f, 0, 0xE8682A, 0.16f);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    private static void drawPlate(MultiBufferSource buffers, Matrix4f m, Vec3 eye, Vec3 p, Vector3f f, Vector3f wup, float scale, boolean hot) {
        Matrix4f[] pose = PLATE.pose("idle", 0);
        if (pose == null) return;
        Vector3f r = new Vector3f(wup).cross(f);
        PLATE.draw(buffers, hot ? 1 : 0, m, FxMesh.frame(rel(p, eye), r, wup, f, SCALE * scale), pose, n -> true, 0xFFFFFF, 255);
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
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
