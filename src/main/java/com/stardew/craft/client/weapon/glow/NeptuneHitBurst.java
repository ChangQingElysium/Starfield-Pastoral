package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelGrid.clamp;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.NeptunePixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where Neptune's glaive lands, the swing's wave slaps the target: a foam scar along the cut that
 * breaks into drops; a wave rising at the target's feet, its tongue curling the way the blade went
 * over a dark empty tube and slapping down; a crown and drops thrown off where it lands; a patch of
 * foam whose bubbles pop one by one. Crits and skill hits stand taller, throw more and flash a
 * cross on the lip. The soft light under it is the only smooth part.
 *
 * <p>Mirrors {@code paintNeptuneHit} and {@code neptuneHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/neptune_paint.js}.
 */
public final class NeptuneHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<NeptuneHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big;
    private Bits bits;

    private NeptuneHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
    }

    /** {@code cut}: unit world direction the blow crossed the view; {@code big}: a skill's or a crash's hit. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new NeptuneHitBurst(origin, nowMs, cut, seed, own, crit, big));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs,
            float fovScale) {
        KnifeBoard.renderHand(ACTIVE, pose, buffers, camera, nowMs, fovScale);
    }

    @Override
    Vec3 origin() {
        return origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return 620;
    }

    @Override
    int[] palette() {
        return NeptunePixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        if (age >= 70) return;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        SoftFx.billboard(out, m, at, right, up, 0.35f * (crit ? 1.25f : 1), 0, 0xE2FFF8, 0.55f * (float) Math.exp(-age / 26));
    }

    private static double easeOut3(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    private record Foam(double x, double y, double end, double born) {}

    private record Bits(List<PixelGrid.Bit> drops, List<Foam> foam) {}

    private Bits bits(double k) {
        if (bits != null) return bits;
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 113);
        List<PixelGrid.Bit> drops = new ArrayList<>();
        int nd = crit ? 16 : 11;
        for (int i = 0; i < nd; i++) {
            double an = Math.PI * (0.12 + 0.76 * (i + r.getAsDouble() * 0.7) / nd), sp = 5 + 6 * r.getAsDouble();
            double vx = Math.cos(an) * sp, vy = Math.sin(an) * sp + 1, life = 300 + 220 * r.getAsDouble(), delay = r.getAsDouble() * 25;
            drops.add(new PixelGrid.Bit(vx * k * 0.9, vy * k * 0.9, life, 1.4, 16, delay, 0));
        }
        List<Foam> foam = new ArrayList<>();
        for (int i = 0; i < (crit ? 22 : 16); i++) {
            double x = (r.getAsDouble() - 0.5) * 26, y = r.getAsDouble() * 9, end = 260 + 340 * r.getAsDouble(), born = 120 + 40 * r.getAsDouble();
            foam.add(new Foam(x, y, end, born));
        }
        return bits = new Bits(drops, foam);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double k = big ? 1.35 : crit ? 1.2 : 1;
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l;
        int dir = ux < 0 ? -1 : 1;
        Bits b = bits(k);
        double base = -12, x0 = -17 * k, W = 21 * k, Hm = 16 * k, R = 6 * k;
        // The scar along the cut
        if (t < 90) {
            double L = 15 * k, reach = easeOut3(t / 30.0);
            for (double s = -L; s <= -L + 2 * L * reach; s += 0.5) {
                double f = (s + L) / (2 * L);
                if (t > 40 && ((int) Math.floor(s) + t / 20) % 3 == 0) continue;
                g.set(x(ux * s), y(uy * s + 2), t < 50 && f > 0.7 ? 0 : t < 50 ? 1 : 2);
            }
        }
        // The wave
        if (t < 150) {
            double rise = easeOut3(t / 50.0), curl = clamp((t - 40) / 60.0), fall = clamp((t - 100) / 45.0);
            double H = Hm * rise * (1 - 0.85 * fall), xp = x0 + W, Rr = R * (0.6 + 0.4 * rise);
            // The back: long and gentle, steep near the crest; a foam line on top and two bright streaks under it
            for (int x = (int) Math.floor(x0); x <= xp; x++) {
                double q0 = (x + 0.5 - x0) / W;
                double yt = base + H * (q0 < 0.55 ? 0.35 * q0 / 0.55 : 0.35 + 0.65 * Math.sin((q0 - 0.55) / 0.45 * Math.PI / 2));
                if (yt < base) continue;
                for (double yy = base; yy <= yt; yy++) {
                    double dd = yt - yy;
                    float v = vnoise(x / 3f, (float) (yy / 2.5), seed + 7);
                    int c;
                    if (dd < 1) c = fall > 0.3 ? 1 : (x > xp - 6 ? 0 : 1);
                    else if (dd < 2) c = 2;
                    else if (fall > 0.4 && h32(x, (int) yy, seed + 19) < fall) continue;
                    else if (Math.abs(dd - 3.6 - Math.sin(x / 4.0) * 0.5) < 0.5 && (x + t / 20) % 5 < 3) c = 3;
                    else if (Math.abs(dd - 7 - Math.sin(x / 5.0 + 1) * 0.6) < 0.5 && (x + t / 20) % 6 < 3) c = 4;
                    else c = (int) Math.min(7, 3 + Math.floor(dd / 2.4) + (v > 0.62 ? -1 : v < 0.3 ? 1 : 0));
                    g.set(x(x * dir), y(yy), c);
                }
            }
            // The face under the tongue, hollowed inward
            double cy = base + H - Rr;
            for (double yy = base; yy <= cy; yy++) {
                double gq = (yy - base) / Math.max(1, cy - base), xw = xp - 1.8 * Math.sin(gq * Math.PI) * curl;
                for (int x = (int) Math.floor(xw); x <= xp; x++) g.set(x(x * dir), y(yy), gq > 0.7 ? 5 : 6);
            }
            // The tongue: a spiral curling down from the crest, thinner and tighter as it goes, a foam bead at its end
            if (curl > 0 && fall < 0.9) {
                double sweep = curl * Math.PI * 1.25 * (1 - fall * 0.4);
                double[] end = null;
                for (double s2 = 0; s2 <= sweep; s2 += 0.03) {
                    double th = Math.PI / 2 - s2, pr = s2 / (Math.PI * 1.25), rr = Rr * (1 - 0.42 * pr), thick = 2.2 - 1.2 * pr;
                    for (double d = 0; d < thick; d += 0.45) {
                        double r2 = rr - d, x = xp + Math.cos(th) * r2, yy = cy + Math.sin(th) * r2;
                        g.set(x(x * dir), y(yy), d < 0.6 ? (pr < 0.55 ? 0 : 1) : pr < 0.5 ? 2 : 3);
                    }
                    end = new double[] {xp + Math.cos(th) * rr, cy + Math.sin(th) * rr};
                }
                if (end != null && curl < 1) g.set(x(end[0] * dir), y(end[1]), 0);
                // The tube: only its outer ring is dark, the middle stays open
                for (double s2 = 0.3; s2 <= sweep - 0.3; s2 += 0.06) {
                    double th = Math.PI / 2 - s2, pr = s2 / (Math.PI * 1.25), r2 = Rr * (1 - 0.42 * pr) - 2.4 + 0.6 * pr;
                    if (r2 > 1) g.under(x((xp + Math.cos(th) * r2) * dir), y(cy + Math.sin(th) * r2), 7);
                }
                // Crits: a white cross on the lip
                if (crit && t >= 60 && t < 120) {
                    double gx = xp + Math.cos(Math.PI / 2 - 0.5) * Rr, gy = cy + Math.sin(Math.PI / 2 - 0.5) * Rr + 1;
                    int a = t < 90 ? 3 : 2;
                    for (int s3 = -a; s3 <= a; s3++) {
                        g.set(x((gx + s3) * dir), y(gy), Math.abs(s3) < 1 ? 0 : 1);
                        g.set(x(gx * dir), y(gy + s3), Math.abs(s3) < 1 ? 0 : 1);
                    }
                }
            }
        }
        // The splash where the tongue lands: a crown and drops
        double lx = x0 + W + R * 0.9, ly = base;
        if (t >= 100 && t < 190) {
            double q = (t - 100) / 90.0;
            for (int i = -3; i <= 3; i++) {
                double ang = Math.PI / 2 + i * 0.32, h = (4 + 3 * h32(i, seed, 5)) * k * Math.sin(Math.min(1, q * 2) * Math.PI * 0.5) * (1 - q * 0.6);
                for (double s = 0; s < h; s += 0.5) {
                    if (q > 0.5 && s < h * q) continue;
                    g.set(x((lx + Math.cos(ang) * s) * dir), y(ly + Math.sin(ang) * s), s > h - 1.2 ? 0 : q < 0.4 ? 2 : 3);
                }
            }
        }
        for (PixelGrid.Bit d : b.drops) {
            double ms = t - 100 - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life(), X0 = lx + d.x(ms) * 0.9, Y0 = ly + d.y(ms) * 0.9;
            if (Y0 < base - 6) continue;
            double back = Math.max(0, ms - 25);
            g.set(x((lx + d.x(back) * 0.9) * dir), y(ly + d.y(back) * 0.9), f < 0.5 ? 3 : 5);
            g.set(x(X0 * dir), y(Y0), f < 0.3 ? 0 : f < 0.65 ? 1 : 2);
        }
        // The foam left behind
        for (Foam fo : b.foam) {
            if (t < fo.born || t >= fo.end) continue;
            double x = (x0 + W * 0.6) + fo.x * k, yy = base + fo.y * k * (1 - 0.5 * clamp((t - fo.born) / 300));
            g.set(x(x * dir), y(yy), fo.end - t < 30 ? 0 : h32((int) Math.floor(fo.x * 10), 1, seed) < 0.5 ? 1 : 2);
        }
    }
}
