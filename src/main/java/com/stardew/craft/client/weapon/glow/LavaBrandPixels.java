package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The molten brand as pixel art: a jagged fissure burnt into the target with cracks that run
 * out of it like lightning. It lands as a white star of spikes with debris thrown out, the
 * fissure splits open from the middle to both ends, and the cracks then spread a pixel at a
 * time. Each burn sends a bright pulse from the middle to the ends, a drip and a falling drop
 * from the low end and two rising embers; at the end it cools and dithers away.
 *
 * <p>Painted on the CPU every 20 ms on a 24 by 24 grid, at the grain of the item and mob
 * textures. Mirrors {@code build/work/weapon-vfx-craft/preview/mark.html}.
 */
public final class LavaBrandPixels {
    public static final int SIZE = 24;
    /** Texels per block, as for blocks, items and mobs. */
    public static final float TEXELS_PER_BLOCK = 16;
    private static final int CX = 12, CY = 11, SEG = 8, CHAR = 10;
    private static final int[] PAL = {0xFFFDF0, 0xF4F8A4, 0xF3D076, 0xF1B850, 0xE5A247, 0xD87C3F, 0xCB5522, 0xBF2E16,
            0xA71725, 0x6C0A2D, 0x2A0A0C};
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private static final float CARVE_START = 30, CARVE_MS = 70, STAMP_MS = 140;
    private static final double ANG = Math.toRadians(140), UX = Math.cos(ANG), UY = Math.sin(ANG), NX = -UY, NY = UX;
    /** How long the fade at the end takes. */
    public static final float EXPIRE_MS = 450;
    private static int serial;

    private final int seed;
    private final DynamicTexture texture;
    private final ResourceLocation location;
    private int shapeHeat = -1;
    private Shape shape;
    private long drawnKey = Long.MIN_VALUE;

    public LavaBrandPixels(int seed) {
        this.seed = seed;
        texture = new DynamicTexture(SIZE, SIZE, true);
        location = new ResourceLocation(StardewCraft.MODID, "dynamic/lava_brand_" + (serial++));
        Minecraft.getInstance().getTextureManager().register(location, texture);
    }

    public void close() {
        Minecraft.getInstance().getTextureManager().release(location);
    }

    /**
     * Draws the brand as a sprite centred on {@code c}; {@code right} and {@code up} are unit
     * screen axes. {@code age}: ms since it landed; {@code pulse}: ms since the last burn, or
     * infinity; {@code expire}: ms into the fade, or negative while it lasts.
     */
    public void render(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float scale,
            float age, int heat, float pulse, float expire) {
        update(age, heat, pulse, expire);
        float half = SIZE / TEXELS_PER_BLOCK / 2 * scale;
        Vector3f r = new Vector3f(right).mul(half), u = new Vector3f(up).mul(half);
        VertexConsumer out = buffers.getBuffer(RenderType.text(location));
        Vector3f bl = new Vector3f(c).sub(r).sub(u), br = new Vector3f(c).add(r).sub(u);
        Vector3f tr = new Vector3f(c).add(r).add(u), tl = new Vector3f(c).sub(r).add(u);
        // Text culls back faces; both windings so either side shows.
        vertex(out, m, bl, 0, 1);
        vertex(out, m, br, 1, 1);
        vertex(out, m, tr, 1, 0);
        vertex(out, m, tl, 0, 0);
        vertex(out, m, tl, 0, 0);
        vertex(out, m, tr, 1, 0);
        vertex(out, m, br, 1, 1);
        vertex(out, m, bl, 0, 1);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float u, float v) {
        PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(255, 255, 255, 255).setUv(u, v).setLight(0xF000F0).endVertex();
    }

    private void update(float age, int heat, float pulse, float expire) {
        int t = (int) Math.floor(age / 20) * 20;
        int pa = Float.isInfinite(pulse) || pulse > 1.0E6f ? Integer.MAX_VALUE : (int) Math.floor(pulse / 20) * 20;
        int ex = expire < 0 ? -1 : (int) Math.floor(expire / 20) * 20;
        // Once settled with no burn and no fade showing, only the flowing lava changes, every 20 ms.
        long key = ((long) t << 34) ^ ((long) Math.min(pa, 1 << 20) << 12) ^ ((long) (ex + 1) << 2) ^ heat;
        if (key == drawnKey) return;
        drawnKey = key;
        byte[] grid = paint(t, heat, pa == Integer.MAX_VALUE ? Double.POSITIVE_INFINITY : pa, ex);
        NativeImage image = texture.getPixels();
        if (image == null) return;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int idx = grid[y * SIZE + x];
                if (idx < 0) {
                    image.setPixelRGBA(x, y, 0);
                } else {
                    int rgb = PAL[idx];
                    image.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF));
                }
            }
        }
        texture.upload();
    }

    private record Point(double x, double y, double s) {}

    private record Branch(List<int[]> path, List<int[]> fork, int fk, double dist) {}

    private record Shape(Point[] pts, List<Branch> branches) {}

    private Shape shape(int heat) {
        if (heat == shapeHeat) return shape;
        double length = 15 + 1.4 * heat;
        Point[] pts = new Point[SEG + 1];
        for (int i = 0; i <= SEG; i++) {
            double s = -length / 2 + length * i / SEG;
            double j = i == 0 || i == SEG ? 0 : (i % 2 == 1 ? 1 : -1) * (0.5 + h32(seed, i, 1) * 0.9);
            pts[i] = new Point(CX + UX * s + NX * j, CY + UY * s + NY * j, (double) i / SEG);
        }
        List<Branch> branches = new ArrayList<>();
        int n = Math.min(7, 2 + heat);
        for (int b = 0; b < n; b++) {
            double at = 0.18 + 0.64 * (b + h32(seed, b, 2)) / n;
            int side = b % 2 == 1 ? 1 : -1;
            int i = Math.min(SEG - 1, (int) Math.floor(at * SEG));
            double f = at * SEG - i;
            double x = pts[i].x + (pts[i + 1].x - pts[i].x) * f, y = pts[i].y + (pts[i + 1].y - pts[i].y) * f;
            double forward = at < 0.5 ? Math.atan2(-UY, -UX) : Math.atan2(UY, UX);
            double ang = forward + side * (0.55 + 0.45 * h32(seed, b, 3));
            List<int[]> path = new ArrayList<>();
            int len = 4 + (int) Math.floor(h32(seed, b, 4) * 5) + heat;
            for (int k = 0; k < len; k++) {
                ang += (h32(seed, b, k, 5) - 0.5) * 0.7;
                x += Math.cos(ang);
                y += Math.sin(ang);
                int px = (int) Math.floor(x), py = (int) Math.floor(y);
                if (path.isEmpty() || path.get(path.size() - 1)[0] != px || path.get(path.size() - 1)[1] != py) path.add(new int[]{px, py});
            }
            int fk = (int) Math.floor(path.size() * 0.55);
            List<int[]> fork = new ArrayList<>();
            if (path.size() > 4) {
                double fx = path.get(fk)[0] + 0.5, fy = path.get(fk)[1] + 0.5, fa = ang + (side > 0 ? 0.9 : -0.9);
                for (int k = 0; k < 2 + heat / 2; k++) {
                    fa += (h32(seed, b, k, 6) - 0.5) * 0.6;
                    fx += Math.cos(fa);
                    fy += Math.sin(fa);
                    fork.add(new int[]{(int) Math.floor(fx), (int) Math.floor(fy)});
                }
            }
            branches.add(new Branch(path, fork, fk, Math.abs(at - 0.5)));
        }
        shapeHeat = heat;
        shape = new Shape(pts, branches);
        return shape;
    }

    /** Palette index per texel, -1 empty. {@code t}, {@code pa}, {@code expire} are already on 20 ms frames. */
    byte[] paint(int t, int heat, double pa, int expire) {
        byte[] out = new byte[SIZE * SIZE];
        Arrays.fill(out, (byte) -1);
        Shape sh = shape(heat);
        Point[] pts = sh.pts();
        double wmax = 0.7 + 0.13 * heat, rest = 2.3 - 0.25 * heat;
        double cool = expire >= 0 ? 4.5 * clamp(expire / 450.0) : 0;
        double open = clamp((t - CARVE_START) / CARVE_MS), since = t - CARVE_START - CARVE_MS;
        double fresh = since < 0 ? 1 : Math.exp(-since / 120);
        double wave = pa < 400 ? pa / 400 * 0.6 : -1;
        if (open > 0) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    double d = 1e9, s = 0;
                    for (int i = 0; i < SEG; i++) {
                        double[] ds = segDist(x + 0.5, y + 0.5, pts[i], pts[i + 1]);
                        if (ds[0] < d) {
                            d = ds[0];
                            s = ds[1];
                        }
                    }
                    double m = Math.abs(s - 0.5) * 2;
                    if (m > open) continue;
                    double w = wmax * Math.pow(1 - m * m, 0.7) * (0.85 + 0.3 * vnoise((float) (s * 9), 0, seed + 5));
                    double idx;
                    if (d <= Math.max(0.5, w * 0.35)) idx = 0.5;
                    else if (d <= w) idx = 3.4 + (vnoise((float) (s * 7 - t / 140.0), (float) d, seed + 3) > 0.64 ? -1.2 : 0);
                    else if (d <= w + 0.8 && w > 0.35) idx = 6.4;
                    else if (d <= w + 1.6 && w > 0.6) idx = CHAR;
                    else continue;
                    if (idx < CHAR) {
                        idx += rest * (1 - fresh) - 1.5 * fresh + cool + m * 1.2;
                        if (wave >= 0 && Math.abs(m - wave) < 0.18) idx -= 2;
                        if (open < 1 && Math.abs(m - open) < 0.12) idx = 0;
                        idx = Math.max(0, Math.round(idx));
                        if (idx > 9) continue;
                    } else if (expire >= 0 && BAYER[(y & 3) * 4 + (x & 3)] < 16 * clamp(expire / 300.0)) {
                        continue;
                    }
                    set(out, x, y, (int) idx);
                }
            }
        }
        // A one-pixel char shadow down and right keeps the fissure off the body it sits on.
        if (expire < 200) {
            byte[] copy = out.clone();
            for (int y = SIZE - 2; y >= 0; y--) {
                for (int x = SIZE - 2; x >= 0; x--) {
                    int k = y * SIZE + x, k2 = (y + 1) * SIZE + x + 1;
                    if (copy[k] >= 0 && copy[k] <= 8 && copy[k2] == -1) out[k2] = CHAR;
                }
            }
        }
        if (since >= 0) {
            for (Branch b : sh.branches()) {
                int grown = (int) Math.floor((since - b.dist() * 120) / 25);
                int size = b.path().size();
                for (int k = 0; k < Math.min(grown, size); k++) {
                    int x = b.path().get(k)[0], y = b.path().get(k)[1];
                    double tip = (double) k / size;
                    double idx = 3 + tip * 3 + rest * 0.6 + cool;
                    if (k == grown - 1 && grown <= size) idx = 1;
                    if (wave >= 0 && Math.abs(b.dist() * 2 - wave) < 0.25) idx -= 2;
                    idx = Math.max(0, Math.round(idx));
                    if (idx > 9) continue;
                    if (expire >= 0 && BAYER[(y & 3) * 4 + (x & 3)] < 16 * clamp(expire / 250.0 + tip * 0.4)) continue;
                    set(out, x, y, (int) idx);
                }
                int fg = grown - b.fk();
                for (int k = 0; k < Math.min(fg, b.fork().size()); k++) {
                    int x = b.fork().get(k)[0], y = b.fork().get(k)[1];
                    long idx = Math.round(5 + k + rest * 0.6 + cool);
                    if (k == fg - 1) idx = 2;
                    if (idx <= 9 && !(expire >= 0 && BAYER[(y & 3) * 4 + (x & 3)] < 16 * clamp(expire / 250.0 + 0.4))) {
                        set(out, x, y, (int) idx);
                    }
                }
            }
        }
        if (t < STAMP_MS) stamp(out, t);
        if (pa < 600 && expire < 0 && since >= 0) burn(out, pts, pa);
        return out;
    }

    /** A white star of sharp spikes, then debris thrown out. */
    private void stamp(byte[] out, int t) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + Math.PI / 8 + (h32(seed, i) - 0.5) * 0.4;
            double longest = (i % 2 == 1 ? 5 : 8) * (0.8 + 0.4 * h32(seed, i, 1));
            double reach = t < 60 ? longest * easeOut((t + 20) / 60.0) : longest;
            double from = t < 60 ? 0 : longest * (t - 60) / 80.0;
            for (double r = from; r <= reach; r += 0.5) {
                int x = (int) Math.floor(CX + Math.cos(a) * r), y = (int) Math.floor(CY + Math.sin(a) * r);
                set(out, x, y, (int) Math.min(9, Math.round(r / longest * 2 + t / 35.0)));
            }
        }
        if (t < 50) {
            for (int y = -2; y <= 2; y++) {
                for (int x = -2; x <= 2; x++) {
                    if (Math.abs(x) + Math.abs(y) <= 2 - (t >= 30 ? 1 : 0)) set(out, CX + x, CY + y, 0);
                }
            }
        }
        for (int i = 0; i < 10; i++) {
            double a = h32(seed, i, 8) * 6.283, v = 6 + 8 * h32(seed, i, 9), tt = t / 1000.0;
            int x = (int) Math.floor(CX + Math.cos(a) * v * tt * 8);
            int y = (int) Math.floor(CY + Math.sin(a) * v * tt * 8 + 30 * tt * tt * 8);
            if (t > 20) set(out, x, y, (int) Math.min(9, Math.round(2 + t / 30.0)));
        }
    }

    /** Each burn: a drip at the low end, a drop falling off it, two embers rising. */
    private static void burn(byte[] out, Point[] pts, double pa) {
        Point e = pts[SEG];
        int x = (int) Math.floor(e.x()), y0 = (int) Math.floor(e.y()) + 1;
        int grow = (int) Math.min(3, Math.floor(pa / 50));
        for (int s = 0; s < grow && pa < 220; s++) set(out, x, y0 + s, (int) Math.min(9, 3 + s + Math.floor(pa / 90)));
        if (pa >= 160) {
            int y = (int) Math.floor(y0 + 2 + (pa - 160) / 40 * (1 + (pa - 160) / 300));
            long c = Math.round(3 + (pa - 160) / 70);
            if (c <= 9) set(out, x, y, (int) c);
        }
        for (int j = 0; j < 2; j++) {
            Point p = pts[2 + j * 3];
            int ex = (int) Math.floor(p.x() + Math.sin(pa / 90 + j * 2)), ey = (int) Math.floor(p.y() - 2 - pa / 55);
            long c = Math.round(2 + pa / 90);
            if (c <= 9) set(out, ex, ey, (int) c);
        }
    }

    private static void set(byte[] out, int x, int y, int idx) {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
        int k = y * SIZE + x, o = out[k];
        if (o < 0 || o == CHAR && idx < CHAR || idx < o && o != CHAR) out[k] = (byte) idx;
    }

    private static double[] segDist(double px, double py, Point a, Point b) {
        double vx = b.x() - a.x(), vy = b.y() - a.y(), wx = px - a.x(), wy = py - a.y();
        double t = clamp((wx * vx + wy * vy) / (vx * vx + vy * vy));
        double dx = wx - vx * t, dy = wy - vy * t;
        return new double[]{Math.hypot(dx, dy), a.s() + (b.s() - a.s()) * t};
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double easeOut(double q) {
        double k = 1 - clamp(q);
        return 1 - k * k * k;
    }
}
