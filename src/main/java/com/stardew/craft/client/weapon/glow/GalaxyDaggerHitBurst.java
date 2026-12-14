package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.firstperson.GalaxyPixels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the galaxy dagger lands, a pinned star: a long-and-short eight-point star along the blow
 * that snaps open and shrinks to a diamond core; two diamond ripples drawn out along the blow, ice
 * then lilac, spreading and breaking into dashes; a few stars lit one after another along the blow
 * and joined by a dotted line (three, four on a crit, five for the skills' finishing blows), which
 * break and blink out; star dust drifting off. {@code lite} hits (the first two stabs of the
 * star-rail thrust) keep only the star and the dust so three stabs do not blur together.
 *
 * <p>Mirrors {@code paintDaggerHit} and {@code daggerHitGlow} in
 * {@code build/work/weapon-vfx-craft/preview/galaxy_dagger_paint.js}.
 */
public final class GalaxyDaggerHitBurst extends KnifeBoard {
    private static final int MAX = 16;
    private static final List<GalaxyDaggerHitBurst> ACTIVE = new ArrayList<>();

    private final Vec3 origin;
    private final Vector3f cut;
    private final int seed;
    private final boolean crit, big, lite;
    private Bits bits;

    private GalaxyDaggerHitBurst(Vec3 origin, double start, Vector3f cut, long seed, boolean own, boolean crit, boolean big,
            boolean lite) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.seed = (int) (seed ^ seed >>> 32);
        this.crit = crit || big;
        this.big = big;
        this.lite = lite;
    }

    /** {@code big}: a skill's finishing blow; {@code lite}: an early stab of the star-rail thrust. */
    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, boolean big,
            boolean lite) {
        if (ACTIVE.size() >= MAX) ACTIVE.removeFirst().close();
        ACTIVE.add(new GalaxyDaggerHitBurst(origin, nowMs, cut, seed, own, crit, big, lite));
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
        return big ? 480 : 420;
    }

    @Override
    int[] palette() {
        return GalaxyPixels.PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float k = big ? 1.35f : crit ? 1.15f : 1;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        if (age < 70) SoftFx.billboard(out, m, at, right, up, 0.35f * k, 0, 0xF4FAFF, (float) Math.exp(-age / 25));
        if (age < 180) SoftFx.billboard(out, m, at, right, up, 0.22f * k, 0, 0x9EE6FF, 0.4f * (float) Math.exp(-age / 60));
        if (age < 300) SoftFx.billboard(out, m, at, right, up, (float) (0.5 + 0.3 * easeOut(age / 200.0)) * k, 0, 0x8A62F0,
                0.35f * (float) Math.exp(-age / 110));
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double easeOut(double q) {
        return 1 - Math.pow(1 - clamp(q), 3);
    }

    private record Bits(List<PixelGrid.Bit> dust, double[][] nodes) {}

    private Bits bits() {
        if (bits != null) return bits;
        int[] n = {0};
        java.util.function.DoubleSupplier r = () -> h32(seed, n[0]++, 61);
        List<PixelGrid.Bit> dust = new ArrayList<>();
        int nd = crit ? 12 : 8;
        for (int i = 0; i < nd; i++) {
            double an = (i + r.getAsDouble() * 0.8) / nd * 6.2832, sp = 2.5 + 3.5 * r.getAsDouble();
            double life = 220 + 160 * r.getAsDouble(), delay = 12 + 30 * r.getAsDouble();
            dust.add(new PixelGrid.Bit(Math.cos(an) * sp, Math.sin(an) * sp + 0.3, life, 3.4, 0.8, delay, 0));
        }
        // The constellation sets out from beyond the ripples and wanders along the blow.
        int nn = big ? 5 : crit ? 4 : 3;
        double[][] nodes = new double[nn][];
        double an = (r.getAsDouble() - 0.5) * 0.5, u = 7 + 2 * r.getAsDouble(), v = (r.getAsDouble() - 0.5) * 4;
        nodes[0] = new double[] {u, v};
        for (int i = 1; i < nn; i++) {
            an += (r.getAsDouble() < 0.5 ? -1 : 1) * (0.5 + 0.6 * r.getAsDouble());
            an = Math.max(-1.3, Math.min(1.3, an));
            double st = 5 + 3.5 * r.getAsDouble();
            u += Math.cos(an) * st;
            v += Math.sin(an) * st;
            nodes[i] = new double[] {u, v};
        }
        return bits = new Bits(dust, nodes);
    }

    @Override
    void paint(PixelGrid g, int t, double cutx, double cuty) {
        double l = Math.hypot(cutx, cuty);
        if (l == 0) l = 1;
        double ux = cutx / l, uy = cuty / l, px = -uy, py = ux, k = big ? 1.35 : crit ? 1.15 : 1;
        Bits b = bits();
        // u along the blow, v across it
        java.util.function.BiConsumer<double[], Integer> put = (uv, c) -> g.set(x(ux * uv[0] + px * uv[1]), y(uy * uv[0] + py * uv[1]) - 1, c);
        // The pinned star
        if (t < 120) {
            double grow = easeOut(t / 25.0), shrink = clamp((t - 50) / 70.0), A = (10 * grow * (1 - shrink) + 2 * shrink) * k, B = A * 0.5;
            long D = Math.round(A * 0.28 * (t < 70 ? 1 : 0));
            for (int s = -(int) Math.ceil(A); s <= Math.ceil(A); s++) {
                double f = Math.abs(s) / Math.max(1, A);
                if (f > 1) continue;
                put.accept(new double[] {s, 0}, f < 0.3 ? 0 : f < 0.6 ? 1 : 2);
            }
            for (int s = -(int) Math.ceil(B); s <= Math.ceil(B); s++) {
                double f = Math.abs(s) / Math.max(1, B);
                if (f > 1) continue;
                put.accept(new double[] {0, s}, f < 0.4 ? 1 : f < 0.75 ? 2 : 3);
            }
            for (int s = 1; s <= D; s++) {
                for (int[] d : new int[][] {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) put.accept(new double[] {d[0] * s, d[1] * s}, s < 2 ? 1 : 2);
            }
            double cc = Math.max(0, 2 * k * (1 - t / 140.0));
            for (int yy = -2; yy <= 2; yy++) {
                for (int xx = -2; xx <= 2; xx++) if (Math.abs(xx) + Math.abs(yy) <= cc) g.set(x(xx), y(yy) - 1, 0);
            }
        }
        // The diamond ripples
        int[][] cs = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        for (int j = 0; j < (lite ? 0 : 2); j++) {
            int born = 30 + 40 * j, life = 170;
            double q = (t - born) / (double) life;
            if (q < 0 || q >= 1) continue;
            double R = (3 + (j != 0 ? 6 : 8) * easeOut(q)) * k, Ru = R * 1.25, Rv = R * 0.7;
            int steps = (int) Math.ceil((Ru + Rv) * 4);
            for (int i = 0; i < steps; i++) {
                double th = (double) i / steps * 4;
                int seg = (int) Math.floor(th);
                double f = th - seg;
                int[] a = cs[seg], c = cs[seg + 1];
                double u = (a[0] + (c[0] - a[0]) * f) * Ru, v = (a[1] + (c[1] - a[1]) * f) * Rv;
                if (q > 0.4 && (i / 3 + t / 40) % 3 == 0) continue;
                if (q > 0.75 && i % 2 != 0) continue;
                put.accept(new double[] {u, v}, (int) Math.min(8, (j != 0 ? 5 : q < 0.3 ? 1 : 2) + Math.round(q * 2)));
            }
        }
        // The constellation
        if (!lite) {
            int end = big ? 440 : crit ? 360 : 320;
            double fade = clamp((t - end + 120) / 120.0), pu = b.nodes[0][0] * k, pv = b.nodes[0][1] * k;
            for (int i = 0; i < b.nodes.length; i++) {
                int on = t - 40 - i * 30;
                if (on < 0) break;
                double nu = b.nodes[i][0] * k, nv = b.nodes[i][1] * k, reach = clamp(on / 30.0);
                double len = Math.hypot(nu - pu, nv - pv);
                long n = Math.max(1, Math.round(len));
                for (int s = 1; s < n * reach; s++) {
                    if (s % 2 != 0) continue;
                    if (fade > 0 && (s / 2 + t / 20) % 2 == 0) continue;
                    if (fade > 0.6) continue;
                    put.accept(new double[] {pu + (nu - pu) * s / n, pv + (nv - pv) * s / n}, fade > 0.3 ? 6 : i == 0 ? 2 : 5);
                }
                if (reach >= 1 && fade < 1) {
                    boolean blink = fade > 0 && Math.sin(t / 30.0 + i * 1.7) < 0;
                    if (!blink) {
                        put.accept(new double[] {nu, nv}, fade > 0.5 ? 3 : on < 70 ? 0 : 1);
                        if (on < 90 || big && i == b.nodes.length - 1 && fade < 0.5) {
                            int c = on < 50 ? 1 : 2;
                            put.accept(new double[] {nu + 1, nv}, c);
                            put.accept(new double[] {nu - 1, nv}, c);
                            put.accept(new double[] {nu, nv + 1}, c);
                            put.accept(new double[] {nu, nv - 1}, c);
                        }
                    }
                }
                pu = nu;
                pv = nv;
            }
        }
        // Star dust
        for (PixelGrid.Bit d : b.dust) {
            double ms = t - d.delay();
            if (ms <= 0 || ms > d.life()) continue;
            double f = ms / d.life();
            boolean on = Math.sin(t / 33.0 + d.delay()) > -0.3;
            if (f > 0.55 && !on) continue;
            g.set(x(d.x(ms)), y(d.y(ms)), f < 0.3 ? 0 : on ? (d.delay() > 25 ? 4 : 1) : 3);
        }
    }
}
