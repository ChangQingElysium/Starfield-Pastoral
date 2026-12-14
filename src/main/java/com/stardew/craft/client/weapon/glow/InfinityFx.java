package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.AMBER;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.CREAM;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.GOLD;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.IND;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.LIL;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.MAG;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.PINK;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VIO;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VOID;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.VOID2;
import static com.stardew.craft.client.weapon.firstperson.InfinityPixels.WHITE;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.InfinityPixels;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The infinity blade's drawing kit, shared by its two skills and its stack tiers: voxel pens (one
 * depth-tested, one drawn over everything), soft glows, the thin crescent cut and the blade's voxel
 * echo, the pixel ground canvas, the hand-made black hole model and its lens band. Presentation
 * only. Coordinates are relative to the eye: the camera in the world pass, the hand camera in the
 * hand pass.
 *
 * <p>Mirrors the shared pieces of {@code infinity_v4.js}, {@code infinity_evo.js},
 * {@code infinity_tier.js} and {@code infinity_bh.js} in {@code build/work/weapon-vfx-craft/preview/}.
 */
public final class InfinityFx {
    private InfinityFx() {}

    // ================================================================ maths

    static float cl(double x) {
        return (float) Math.max(0, Math.min(1, x));
    }

    static float sm(double x) {
        float v = cl(x);
        return v * v * (3 - 2 * v);
    }

    /** The preview's {@code h(i, s)}: a hash in [0, 1). */
    static float h(double i, double s) {
        double x = Math.sin(i * 127.1 + s * 311.7) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    // ================================================================ pens and glows

    /** One frame's voxels and glows, drawn in order: depth-tested voxels, glows, then voxels over everything. */
    public static final class Kit {
        final Matrix4f m;
        /** Unit screen axes for glows. */
        final Vector3f right, up;
        private float[] px = new float[11 * 512], top = new float[11 * 256], glows = new float[8 * 32];
        private int npx, ntop, nglow;

        public Kit(Matrix4f m, Vector3f right, Vector3f up) {
            this.m = m;
            this.right = right;
            this.up = up;
        }

        /** A box of {@code rgb} centred on {@code c}, turned by {@code q}, sized {@code sx sy sz}. */
        public void box(boolean over, Vector3f c, Quaternionf q, float sx, float sy, float sz, int rgb) {
            float[] a = over ? top : px;
            int n = over ? ntop : npx;
            if (n * 11 + 11 > a.length) {
                if (a.length >= 11 * 40000) return;
                a = Arrays.copyOf(a, a.length * 2);
                if (over) top = a;
                else px = a;
            }
            int k = n * 11;
            a[k] = c.x;
            a[k + 1] = c.y;
            a[k + 2] = c.z;
            a[k + 3] = q.x;
            a[k + 4] = q.y;
            a[k + 5] = q.z;
            a[k + 6] = q.w;
            a[k + 7] = sx;
            a[k + 8] = sy;
            a[k + 9] = sz;
            a[k + 10] = Float.intBitsToFloat(rgb);
            if (over) ntop++;
            else npx++;
        }

        /** A soft additive glow {@code size} blocks across. */
        public void glow(Vector3f c, float size, int rgb, float alpha) {
            if (alpha <= 0.004f || size <= 0) return;
            if (nglow * 8 + 8 > glows.length) glows = Arrays.copyOf(glows, glows.length * 2);
            int k = nglow++ * 8;
            glows[k] = c.x;
            glows[k + 1] = c.y;
            glows[k + 2] = c.z;
            glows[k + 3] = size;
            glows[k + 4] = Float.intBitsToFloat(rgb);
            glows[k + 5] = Math.min(1, alpha);
        }

        public void flush(MultiBufferSource buffers) {
            if (npx > 0) {
                VertexConsumer out = buffers.getBuffer(PixelCanvas.squares());
                emit(out, px, npx);
                end(buffers, PixelCanvas.squares());
            }
            if (nglow > 0) {
                VertexConsumer out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
                for (int i = 0; i < nglow; i++) {
                    int k = i * 8;
                    SoftFx.billboard(out, m, new Vector3f(glows[k], glows[k + 1], glows[k + 2]), right, up, glows[k + 3] / 2, 0,
                            Float.floatToRawIntBits(glows[k + 4]), glows[k + 5]);
                }
                end(buffers, SoftFx.Sprite.GLOW.add());
            }
            if (ntop > 0) {
                VertexConsumer out = buffers.getBuffer(PixelCanvas.topSquares());
                emit(out, top, ntop);
                end(buffers, PixelCanvas.topSquares());
            }
            npx = ntop = nglow = 0;
        }

        private void emit(VertexConsumer out, float[] a, int n) {
            Quaternionf q = new Quaternionf();
            Vector3f x = new Vector3f(), y = new Vector3f(), z = new Vector3f();
            for (int i = 0; i < n; i++) {
                int k = i * 11;
                q.set(a[k + 3], a[k + 4], a[k + 5], a[k + 6]);
                q.transform(x.set(a[k + 7] / 2, 0, 0));
                q.transform(y.set(0, a[k + 8] / 2, 0));
                q.transform(z.set(0, 0, a[k + 9] / 2));
                int rgb = Float.floatToRawIntBits(a[k + 10]);
                float cx = a[k], cy = a[k + 1], cz = a[k + 2];
                face(out, cx, cy, cz, x, y, z, 1, rgb);
                face(out, cx, cy, cz, x, z, y, -1, rgb);
                face(out, cx, cy, cz, y, z, x, 1, rgb);
                face(out, cx, cy, cz, y, x, z, -1, rgb);
                face(out, cx, cy, cz, z, x, y, 1, rgb);
                face(out, cx, cy, cz, z, y, x, -1, rgb);
            }
        }

        /** The face at {@code sign·n}, spanned by {@code u} and {@code v}, wound to face out. */
        private void face(VertexConsumer out, float cx, float cy, float cz, Vector3f n, Vector3f u, Vector3f v, int sign,
                int rgb) {
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            float ox = cx + sign * n.x, oy = cy + sign * n.y, oz = cz + sign * n.z;
            corner(out, ox - u.x - v.x, oy - u.y - v.y, oz - u.z - v.z, r, g, b);
            corner(out, ox + u.x - v.x, oy + u.y - v.y, oz + u.z - v.z, r, g, b);
            corner(out, ox + u.x + v.x, oy + u.y + v.y, oz + u.z + v.z, r, g, b);
            corner(out, ox - u.x + v.x, oy - u.y + v.y, oz - u.z + v.z, r, g, b);
        }

        private void corner(VertexConsumer out, float x, float y, float z, int r, int g, int b) {
            PortVertex.of(out).addVertex(m, x, y, z).setColor(r, g, b, 255).setUv(0.5f, 0.5f).setLight(0xF000F0).endVertex();
        }
    }

    static void end(MultiBufferSource buffers, RenderType type) {
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch(type);
    }

    // ================================================================ facing the eye

    /**
     * The frame facing the eye at {@code c}: {@code D} from the eye to {@code c}, {@code U} up in the
     * view, {@code V} right; {@code Q} turns a box to face the eye.
     */
    public static final class Basis {
        public final Vector3f D = new Vector3f(), U = new Vector3f(), V = new Vector3f();
        public final Quaternionf Q = new Quaternionf();

        public Basis at(Vector3f c) {
            D.set(c);
            if (D.lengthSquared() < 1.0E-8f) D.set(0, 0, -1);
            D.normalize();
            U.set(0, 1, 0).fma(-D.y, D);
            if (U.lengthSquared() < 1.0E-6f) U.set(0, 0, 1);
            U.normalize();
            D.cross(U, V).normalize();
            Q.setFromNormalized(new Matrix3f(V.x, V.y, V.z, U.x, U.y, U.z, -D.x, -D.y, -D.z));
            return this;
        }

        /** {@code c} moved {@code x} right, {@code y} up and {@code z} towards the eye. */
        public Vector3f at(Vector3f c, float x, float y, float z) {
            return new Vector3f(c).fma(x, V).fma(y, U).fma(-z, D);
        }

        /** {@code c} moved {@code d} towards the eye. */
        public Vector3f front(Vector3f c, float d) {
            return new Vector3f(c).fma(-d, D);
        }
    }

    /** Which palette a crescent or an echo is drawn in: the collapse's pink-gold or the evolve's gold-white. */
    enum Tone { COLLAPSE, EVOLVE }

    /**
     * A thin crescent cut over everything: chord at angle {@code phi}, length {@code len}, on a circle
     * of radius {@code rc}, widest {@code wmax}; {@code prog} is how far the head has swept,
     * {@code close} how far it has closed to a gold line (above 1 it crumbles), {@code hot} the white
     * heat just after the cut.
     */
    static void crescent(Kit kit, Basis b, Vector3f c, double phi, float len, float rc, float wmax, float prog, float close,
            float hot, int seed, float p, Tone tone) {
        double e1x = Math.cos(phi), e1y = Math.sin(phi), e2x = -e1y, e2y = e1x, th0 = len / 2 / rc;
        double cx = e2x * (0.04 - rc), cy = e2y * (0.04 - rc);
        int n = (int) Math.ceil(len / p);
        for (int j = 0; j <= n; j++) {
            double s = (double) j / n * 2 - 1;
            if (s > -1 + 2 * prog) break;
            double th = s * th0, rx = Math.sin(th) * e1x + Math.cos(th) * e2x, ry = Math.sin(th) * e1y + Math.cos(th) * e2y;
            boolean head = prog < 1 && s > -1 + 2 * prog - 0.06;
            double w = wmax * Math.pow(Math.max(0, 1 - s * s), 0.7) * (1 - close);
            int nk = (int) Math.max(1, Math.round(w / p));
            if (close >= 1 && h(j, seed) < cl((close - 1) * 3)) continue;
            for (int k = 0; k < nk; k++) {
                float f = nk < 2 ? 0 : (float) k / (nk - 1);
                int col;
                if (close > 0.75f) col = k != 0 ? AMBER : GOLD;
                else if (head || hot > 0 && f < hot) col = WHITE;
                else if (tone == Tone.COLLAPSE) col = f < 0.2f ? CREAM : f < 0.45f ? GOLD : f < 0.75f ? PINK : LIL;
                else col = f < 0.3f ? CREAM : f < 0.65f ? GOLD : f < 0.85f ? AMBER : PINK;
                float x = (float) (cx + rx * (rc - k * p)), y = (float) (cy + ry * (rc - k * p));
                kit.box(true, b.at(c, x, y, 0), b.Q, p, p, p, col);
            }
        }
    }

    /** The blade's 16 by 16 sprite as voxels: x along the blade, y across it, and colour. */
    private static final float[][] CELLS;
    private static final String SPRITE = ".............DDD/............DVVD/...........DIVVD/..........DIIID./.........DIIID../"
            + "....KK..DIIID.../..KKIK.DIIID..../.KKIK.KIIID...../KDKK.KDIID....../KKDKKDDDK......./..KDIDDK.KK...../"
            + "...KVIK.KIK...../..KDKDKKIK....../KKDK.KDKKK....../KKK...KDK......./KKK...KK......../";

    static {
        List<float[]> cells = new ArrayList<>();
        String[] rows = SPRITE.split("/");
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                char ch = rows[y].charAt(x);
                if (ch == '.') continue;
                int col = switch (ch) {
                    case 'W' -> 0xFFF2DC;
                    case 'G' -> GOLD;
                    case 'V' -> VIO;
                    case 'I' -> IND;
                    case 'D' -> 0x2C1258;
                    default -> 0x1A0B30;
                };
                float lx = (float) (((x + 0.5) + (15.5 - y)) / Math.sqrt(2) - 1), ly = (float) (((15.5 - y) - (x + 0.5)) / Math.sqrt(2));
                cells.add(new float[] {lx, ly, col});
            }
        }
        CELLS = cells.toArray(new float[0][]);
    }

    private static final Quaternionf Q45 = new Quaternionf().rotationZ((float) (-Math.PI / 4));

    /**
     * The blade's echo sweeping the crescent: its tip at angle {@code th} on the crescent's circle.
     * {@code ghost} 1 or 2 draws a trailing ghost in the tone's light colours; {@code dis} crumbles it.
     */
    static void echo(Kit kit, Basis b, Vector3f c, double phi, float rc, double th, int ghost, float dis, int seed, float bp,
            Tone tone) {
        double e1x = Math.cos(phi), e1y = Math.sin(phi), e2x = -e1y, e2y = e1x, cx = e2x * (0.04 - rc), cy = e2y * (0.04 - rc);
        double rx = Math.sin(th) * e1x + Math.cos(th) * e2x, ry = Math.sin(th) * e1y + Math.cos(th) * e2y;
        double tx = Math.cos(th) * e1x - Math.sin(th) * e2x, ty = Math.cos(th) * e1y - Math.sin(th) * e2y;
        double base = rc + bp * 2 - 21 * bp;
        Vector3f rw = new Vector3f(b.V).mul((float) rx).fma((float) ry, b.U), tw = new Vector3f(b.V).mul((float) tx).fma((float) ty, b.U);
        Vector3f nw = new Vector3f(rw).cross(tw);
        Quaternionf qb = new Quaternionf().setFromNormalized(new Matrix3f(rw.x, rw.y, rw.z, tw.x, tw.y, tw.z, nw.x, nw.y, nw.z)).mul(Q45);
        float sz = bp * (ghost != 0 ? 0.85f : 1.02f);
        for (float[] k : CELLS) {
            if (dis > 0 && h(k[0] * 7.1 + k[1], seed) < dis) continue;
            double r = base + k[0] * bp, o = k[1] * bp;
            float x = (float) (cx + rx * r + tx * o), y = (float) (cy + ry * r + ty * o);
            int kc = (int) k[2];
            boolean hot = kc == 0xFFF2DC || kc == GOLD;
            int col;
            if (ghost == 0) col = kc;
            else if (tone == Tone.COLLAPSE) col = hot ? (ghost > 1 ? PINK : CREAM) : (ghost > 1 ? VIO : LIL);
            else col = hot ? (ghost > 1 ? GOLD : CREAM) : (ghost > 1 ? AMBER : GOLD);
            kit.box(true, b.at(c, x, y, -0.03f * ghost), qb, sz, sz, sz, col);
        }
    }

    // ================================================================ the pixel ground

    /**
     * A square RGBA canvas laid on the ground, 16 texels a block, {@code radius} blocks from the
     * middle to an edge; repainted whole every frame. Pooled by size.
     */
    static final class Ground {
        private static final Map<Integer, ArrayDeque<Ground>> POOL = new HashMap<>();
        private static int serial;
        static final int GP = 16;
        final int w;
        final float radius;
        private final int[] px;
        private final DynamicTexture texture;
        private final RenderType type;

        private Ground(int w) {
            this.w = w;
            radius = w / 2f / GP;
            px = new int[w * w];
            texture = new DynamicTexture(w, w, true);
            ResourceLocation location = new ResourceLocation(StardewCraft.MODID, "dynamic/infinity_ground_" + serial++);
            Minecraft.getInstance().getTextureManager().register(location, texture);
            type = RenderType.create("stardewcraft_infinity_ground", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS,
                    256, false, true, RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(location, false, false))
                            .setTransparencyState(com.stardew.craft.port.PortRenderShards.TRANSLUCENT_TRANSPARENCY)
                            .setCullState(com.stardew.craft.port.PortRenderShards.NO_CULL)
                            .setWriteMaskState(com.stardew.craft.port.PortRenderShards.COLOR_WRITE)
                            .setDepthTestState(com.stardew.craft.port.PortRenderShards.LEQUAL_DEPTH_TEST)
                            .createCompositeState(false));
        }

        /** A canvas reaching {@code r} blocks out. */
        static Ground obtain(float r) {
            int w = Math.round(r * 2 * GP);
            ArrayDeque<Ground> free = POOL.get(w);
            Ground g = free == null ? null : free.poll();
            return g != null ? g : new Ground(w);
        }

        void release() {
            POOL.computeIfAbsent(w, k -> new ArrayDeque<>()).add(this);
        }

        void clear() {
            Arrays.fill(px, 0);
        }

        /** Lights the texel under {@code (x, z)} blocks from the middle, unless a stronger one is there. */
        void put(double x, double z, int rgb, double alpha) {
            int c = (int) Math.floor(x * GP + w / 2.0), r = (int) Math.floor(z * GP + w / 2.0);
            if (c < 0 || r < 0 || c >= w || r >= w) return;
            int a = (int) Math.round(255 * cl(alpha)), k = r * w + c;
            if (a <= (px[k] >>> 24)) return;
            px[k] = a << 24 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF);
        }

        /** A ring of radius {@code r}: a one-texel core with a faint halo either side. */
        void ring(double r, int rgb, double alpha, double sweep, double th0, double dither, int halo) {
            if (r <= 0) return;
            int n = (int) Math.ceil(r * GP * 6.3 * 2);
            for (int i = 0; i < n * sweep; i++) {
                double th = th0 + (double) i / n * 6.2832, c = Math.cos(th), s = Math.sin(th);
                if (dither > 0 && h(i, 3) < dither) continue;
                put(r * c, r * s, rgb, alpha);
                put((r + 1.0 / GP) * c, (r + 1.0 / GP) * s, halo, alpha * 0.35);
                put((r - 1.0 / GP) * c, (r - 1.0 / GP) * s, halo, alpha * 0.35);
            }
        }

        /** Uploads and draws the canvas flat at {@code c} (relative to the eye). */
        void draw(MultiBufferSource buffers, Matrix4f m, Vector3f c) {
            NativeImage image = texture.getPixels();
            if (image == null) return;
            for (int y = 0; y < w; y++) for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, px[y * w + x]);
            texture.upload();
            VertexConsumer out = buffers.getBuffer(type);
            float r = radius;
            PortVertex.of(out).addVertex(m, c.x - r, c.y, c.z - r).setUv(0, 0).setColor(255, 255, 255, 255).endVertex();
            PortVertex.of(out).addVertex(m, c.x - r, c.y, c.z + r).setUv(0, 1).setColor(255, 255, 255, 255).endVertex();
            PortVertex.of(out).addVertex(m, c.x + r, c.y, c.z + r).setUv(1, 1).setColor(255, 255, 255, 255).endVertex();
            PortVertex.of(out).addVertex(m, c.x + r, c.y, c.z - r).setUv(1, 0).setColor(255, 255, 255, 255).endVertex();
            end(buffers, type);
        }
    }

    // ================================================================ the black hole

    private static final ResourceLocation HOLE_TEXTURE = new ResourceLocation(StardewCraft.MODID,
            "textures/effect/infinity_black_hole.png");
    private static final ResourceLocation HOLE_MESH = new ResourceLocation(StardewCraft.MODID,
            "effect_mesh/infinity_black_hole.json");
    /** The model's parts that turn on their own: the horizon, the four accretion rings (inner to outer) and the fragments. */
    public static final int CORE = 0, RING_A = 1, RING_B = 2, RING_C = 3, RING_D = 4, FRAGS = 5;
    private static final String[] PART_NAMES = {"core", "ringA", "ringB", "ringC", "ringD", "frags"};
    /** The rings' mean radii in model pixels, for their Kepler speeds. */
    private static final float[] RING_R = {21.5f, 29f, 40f, 52f};
    /** The inner ring turns once in 1.1 s; the others slower, as r^-1.5. */
    private static final float W0 = (float) (Math.PI * 2 / 1100);
    /** The horizon's radius in model pixels (16 to a block). */
    public static final float RH = 16.5f;
    @Nullable private static float[][][] holeParts;
    private static boolean holeTried;

    @Nullable
    private static float[][][] holeParts() {
        if (holeTried) return holeParts;
        holeTried = true;
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(HOLE_MESH);
            if (resource.isEmpty()) return null;
            try (var reader = resource.get().openAsReader()) {
                JsonObject parts = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("parts");
                float[][][] out = new float[PART_NAMES.length][][];
                for (int p = 0; p < PART_NAMES.length; p++) {
                    JsonArray quads = parts.getAsJsonArray(PART_NAMES[p]);
                    out[p] = new float[quads.size()][];
                    for (int i = 0; i < quads.size(); i++) {
                        JsonObject q = quads.get(i).getAsJsonObject();
                        float[] f = new float[21];
                        int k = 0;
                        for (JsonElement e : q.getAsJsonArray("v")) f[k++] = e.getAsFloat();
                        f[20] = q.get("s").getAsFloat();
                        out[p][i] = f;
                    }
                }
                holeParts = out;
            }
        } catch (Exception error) {
            StardewCraft.LOGGER.error("Could not read {}; the infinity blade's black hole is not drawn", HOLE_MESH, error);
        }
        return holeParts;
    }

    /** Drops the loaded model, for a resource reload. */
    public static void reload() {
        holeTried = false;
        holeParts = null;
    }

    /**
     * The black hole model at {@code c} (relative to the eye), oriented by {@code q} (its disc normal
     * is the local y), scaled {@code sx sy sz}; each part turned {@code turn[part]} radians about y
     * and scaled {@code size[part]} (parts as {@link #CORE} to {@link #FRAGS}).
     */
    public static void hole(MultiBufferSource buffers, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz,
            float[] turn, float[] size) {
        float[][][] parts = holeParts();
        if (parts == null) return;
        RenderType type = RenderType.text(HOLE_TEXTURE);
        VertexConsumer out = buffers.getBuffer(type);
        Vector3f v = new Vector3f();
        for (int p = 0; p < parts.length; p++) {
            if (size[p] <= 0.001f) continue;
            float cos = (float) Math.cos(turn[p]), sin = (float) Math.sin(turn[p]), k = size[p];
            for (float[] quad : parts[p]) {
                int shade = Math.round(quad[20] * 255);
                for (int i = 0; i < 4; i++) {
                    float x = quad[i * 5] * k, y = quad[i * 5 + 1] * k, z = quad[i * 5 + 2] * k;
                    v.set(x * cos + z * sin, y, -x * sin + z * cos).mul(sx, sy, sz);
                    q.transform(v).add(c);
                    PortVertex.of(out).addVertex(m, v.x, v.y, v.z).setColor(shade, shade, shade, 255).setUv(quad[i * 5 + 3], quad[i * 5 + 4])
                            .setLight(0xF000F0).endVertex();
                }
            }
        }
        end(buffers, type);
    }

    /**
     * The black hole with its rings turning at their own Kepler speeds by the spin clock {@code kz}
     * (ms, held through hit-stops), each ring scaled {@code ringS[i]} and turned a further
     * {@code spin[i]}, the horizon scaled {@code coreS}.
     */
    public static void spinning(MultiBufferSource buffers, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz,
            float kz, float[] ringS, float[] spin, float coreS) {
        float[] turn = new float[6], size = new float[6];
        turn[CORE] = 0;
        size[CORE] = coreS;
        for (int i = 0; i < 4; i++) {
            turn[RING_A + i] = W0 * (float) Math.pow(RING_R[0] / RING_R[i], 1.5) * kz + spin[i];
            size[RING_A + i] = ringS[i];
        }
        turn[FRAGS] = W0 * 0.12f * kz;
        size[FRAGS] = ringS[3] > 0.05f ? ringS[3] : 0;
        hole(buffers, m, c, q, sx, sy, sz, turn, size);
    }

    private static final int[] ARC = {0xFFFFFF, 0xFFF4E0, 0xFFE6B0, 0xFFD27A, 0xFFB48C, 0xFF86D4, 0xE05EC4, 0xB844B4, 0x8446C8, 0x6230AC};

    /**
     * What faces the eye: a photon ring of cubes hugging the horizon, and the lensed arcs (the far
     * side of the disc bent over the top and under the bottom), built of cubes {@code scale}/16 of a
     * block, in the plane through {@code c} spanned by {@code r} (right) and {@code u} (up), turned
     * by {@code q}; {@code f} points at the eye. {@code ring} thickens the photon ring by cubes,
     * {@code arcK} scales the arcs with the disc, {@code heat} warms them.
     */
    public static void lensVoxels(Kit kit, Vector3f c, Vector3f r, Vector3f u, Vector3f f, Quaternionf q, float scale, float kz,
            float heat, int ring, float arcK, float coreS) {
        if (coreS <= 0.01f) return;
        float px = scale / 16, r0 = RH * coreS + 0.5f;
        Vector3f p = new Vector3f();
        for (int w = 0; w <= ring; w++) {
            float rr = r0 + w;
            int n = (int) Math.ceil(rr * 2 * Math.PI);
            for (int i = 0; i < n; i++) {
                double a = (double) i / n * Math.PI * 2;
                float x = (float) Math.cos(a) * rr, y = (float) Math.sin(a) * rr;
                p.set(c).fma(x * px, r).fma(y * px, u).fma(0.5f * px, f);
                kit.box(false, p, q, px, px, 2 * px, h(i, Math.floor(kz / 70)) < 0.08f ? 0xFFD27A : x > 0 ? 0xFFFFFF : 0xFFF0D8);
            }
        }
        if (arcK <= 0.05f) return;
        for (int top = 1; top >= -1; top -= 2) {
            int T = Math.round((top > 0 ? 14 : 6) * arcK);
            float R0 = r0 + ring + 2;
            for (int rr = 0; rr < T; rr++) {
                float rad = R0 + rr;
                int n = (int) Math.ceil(rad * Math.PI);
                for (int i = 0; i <= n; i++) {
                    double a = (double) i / n * Math.PI, sn = Math.sin(a), th = T * Math.pow(sn, 0.55);
                    if (rr >= th) continue;
                    float x = (float) (Math.cos(a) * rad), y = (float) (sn * rad * top), fr = (float) (rr / Math.max(1, th));
                    float dop = (float) Math.cos(a);
                    double lane = Math.floor((a * rad - W0 * kz * rad * 0.9 * top) / (5 + h(rad, top + 3) * 6));
                    float st = h(rad * 3 + top, lane);
                    int k = Math.round(fr * 5.5f + (top > 0 ? 0 : 1.5f)) - (st > 0.82f ? 1 : 0) + (st < 0.1f ? 1 : 0)
                            - Math.round(1.6f * dop) - Math.round(heat * 1.5f);
                    if (fr > 0.75f && h(i, rad) < (fr - 0.75f) * 3) continue;
                    p.set(c).fma(x * px, r).fma(y * px, u).fma(-0.5f * px, f);
                    kit.box(false, p, q, px, px, 2 * px, ARC[Math.max(0, Math.min(9, k))]);
                }
            }
        }
    }

    /** Right, up and toward-the-eye axes at {@code c} (relative to the eye), and the turn that faces a cube that way. */
    public static Quaternionf facing(Vector3f c, Vector3f r, Vector3f u, Vector3f f) {
        f.set(c).negate().normalize();
        r.set(0, 1, 0).cross(f).normalize().negate();
        if (r.lengthSquared() < 1.0E-6f) r.set(1, 0, 0);
        u.set(f).cross(r).negate();
        if (u.y < 0) u.negate();
        return new Quaternionf().setFromNormalized(new Matrix3f(r.x, r.y, r.z, u.x, u.y, u.z, f.x, f.y, f.z));
    }

    /**
     * The orientation of a disc first seen from {@code eye} looking at {@code c}: its plane holds the
     * line of sight, tipped {@code tilt} towards the eye and rolled {@code roll} about the line.
     */
    public static Quaternionf discFacing(Vector3f eyeToC, float tilt, float roll) {
        Vector3f d = new Vector3f(eyeToC).normalize(), n = new Vector3f(0, 1, 0).fma(-d.y, d);
        if (n.lengthSquared() < 1.0E-6f) n.set(0, 0, 1);
        n.normalize();
        Vector3f ax = new Vector3f(d).cross(n).normalize();
        Vector3f y = new Vector3f(n).rotateAxis(tilt, ax.x, ax.y, ax.z).rotateAxis(roll, d.x, d.y, d.z);
        Vector3f z = new Vector3f(d).negate().fma(d.dot(y), y).normalize();
        Vector3f x = new Vector3f(y).cross(z);
        return new Quaternionf().setFromNormalized(new Matrix3f(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z));
    }

    // ================================================================ the lens band

    private static final float LRH = 0.5f, RIN = 0.66f, ROUT = 1.55f;
    private static final int LENS_W = 40;

    private static double hsh(double x, double y) {
        double v = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
        return v - Math.floor(v);
    }

    private static double vn(double x, double y) {
        double ix = Math.floor(x), iy = Math.floor(y), fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hsh(ix, iy), b = hsh(ix + 1, iy), c = hsh(ix, iy + 1), d = hsh(ix + 1, iy + 1);
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fy;
    }

    private static int brighter(int i) {
        return i <= 1 ? 0 : i == 2 ? 1 : i == 3 ? 2 : i == 5 ? 3 : i == 6 ? 5 : 6;
    }

    private static int dimmer(int i) {
        return i == 0 ? 1 : i == 1 ? 2 : i == 2 ? 3 : i == 3 ? 5 : i == 5 ? 6 : 7;
    }

    /** One texel of the accretion disc at radius {@code r}, angle {@code th}, Doppler {@code d}; -1 is empty. */
    private static int discIdx(double r, double th, double d, double rin, double rout, double time) {
        double f = (r - rin) / (rout - rin);
        if (f < 0 || f > 1) return -1;
        double om = 1.7 * Math.pow(RIN / r, 1.5), thr = th - om * time;
        double n = vn(thr * r * 2.6, r * 8), n2 = vn(thr * r * 6.5 + 13, r * 19), st = n * 0.7 + n2 * 0.3;
        int i;
        if (f < 0.06) i = d > 0.25 ? 0 : 1;
        else if (f < 0.2) i = st > 0.5 ? 1 : 2;
        else if (f < 0.42) i = st > 0.6 ? 2 : st > 0.38 ? 3 : 5;
        else if (f < 0.7) i = st > 0.66 ? 3 : st > 0.4 ? 5 : 6;
        else {
            if (st < 0.42) return -1;
            i = st > 0.62 ? 5 : st > 0.5 ? 6 : 7;
        }
        if (f > 0.5 && n2 < 0.16) return -1;
        if (d > 0.45) i = brighter(i);
        else if (d < -0.45) i = dimmer(i);
        if (d > 0.55 && f > 0.22 && f < 0.5 && n2 > 0.58) i = 4;
        return i;
    }

    /**
     * The lens band, always facing the eye with its up along the disc normal's image: a photon ring
     * hugging the horizon, and above and below it the far side of the disc bent round by gravity.
     */
    static final class Lens {
        final PixelCanvas canvas = PixelCanvas.obtain(LENS_W, LENS_W);

        void paint(float time, float on) {
            PixelGrid g = canvas.grid;
            g.clear();
            for (int j = 0; j < LENS_W; j++) {
                for (int i = 0; i < LENS_W; i++) {
                    double x = (i - LENS_W / 2 + 0.5) / 16, y = (LENS_W / 2 - j - 0.5) / 16;
                    double r = Math.hypot(x, y) / LRH, ph = Math.atan2(y, x), sp = Math.sin(ph);
                    if (r < 0.9) continue;
                    int idx;
                    if (r < 1.12) {
                        double k = Math.abs(sp);
                        idx = k > 0.55 ? 0 : k > 0.2 ? 1 : 2;
                        if (vn(ph * 9 - time * 3, 1) > 0.82) idx = 0;
                    } else {
                        double thk = on * (sp > 0 ? 0.78 * Math.pow(sp, 0.75) : 0.34 * Math.pow(-sp, 1.1));
                        if (r > 1.12 + thk || thk < 0.04) continue;
                        double f = (r - 1.12) / thk, rr = RIN + f * (ROUT * 0.62 - RIN);
                        idx = discIdx(rr, ph * (sp > 0 ? -1 : 1) + 1.7, -Math.cos(ph) * 0.7, RIN, ROUT * 0.62, time);
                        if (idx < 0) continue;
                        if (sp < 0) idx = dimmer(idx);
                    }
                    g.put(i, j, idx);
                }
            }
            canvas.upload(g, InfinityPixels.PAL);
        }

        /** Draws the band at {@code c} (relative to the eye), {@code scale} times its full size. */
        void draw(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f normal, float scale) {
            Vector3f view = new Vector3f(c).negate();
            if (view.lengthSquared() < 1.0E-6f) return;
            view.normalize();
            Vector3f up = new Vector3f(normal).fma(-normal.dot(view), view);
            if (up.lengthSquared() < 1.0E-6f) return;
            up.normalize();
            Vector3f rt = new Vector3f(up).cross(view).normalize();
            float half = LENS_W / 16f / 2 * scale;
            canvas.quad(buffers, m, c, rt.mul(half), up.mul(-half), 1);
            end(buffers, canvas.type());
        }

        void close() {
            canvas.release();
        }
    }

    // ================================================================ the ground's own blocks

    /** The sprite of the block at {@code pos}, for debris torn out of it. */
    static TextureAtlasSprite blockSprite(net.minecraft.core.BlockPos pos) {
        var mc = Minecraft.getInstance();
        var state = mc.level == null ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : mc.level.getBlockState(pos);
        if (state.isAir()) state = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        return mc.getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
    }

    /** Five shades of the ground's own colour at {@code pos}, for thrown chips. */
    static int[] groundShades(net.minecraft.core.BlockPos pos) {
        var mc = Minecraft.getInstance();
        int base = 0x8A7A64;
        if (mc.level != null) {
            var state = mc.level.getBlockState(pos);
            if (state.isAir()) state = mc.level.getBlockState(pos.below());
            int col = state.getMapColor(mc.level, pos).col;
            if (col != 0) base = col;
        }
        return new int[] {base, shade(base, 1.18f), shade(base, 0.8f), shade(base, 1.35f), shade(base, 0.68f)};
    }

    private static int shade(int rgb, float k) {
        int r = Math.min(255, Math.round((rgb >> 16 & 255) * k)), g = Math.min(255, Math.round((rgb >> 8 & 255) * k)),
                b = Math.min(255, Math.round((rgb & 255) * k));
        return r << 16 | g << 8 | b;
    }

    /** A box textured with {@code sprite} on every face, tinted {@code tint}, over the block atlas. */
    static void spriteBox(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz,
            TextureAtlasSprite sprite, int tint) {
        Vector3f x = q.transform(new Vector3f(sx / 2, 0, 0)), y = q.transform(new Vector3f(0, sy / 2, 0)),
                z = q.transform(new Vector3f(0, 0, sz / 2));
        float[] shade = {0.76f, 0.76f, 1, 0.62f, 0.86f, 0.86f};
        Vector3f[][] faces = {{x, y, z}, {new Vector3f(x).negate(), z, y}, {y, z, x}, {new Vector3f(y).negate(), x, z},
                {z, x, y}, {new Vector3f(z).negate(), y, x}};
        for (int f = 0; f < 6; f++) {
            Vector3f n = faces[f][0], u = faces[f][1], v = faces[f][2];
            int r = Math.round((tint >> 16 & 255) * shade[f]), g = Math.round((tint >> 8 & 255) * shade[f]),
                    b = Math.round((tint & 255) * shade[f]);
            float ox = c.x + n.x, oy = c.y + n.y, oz = c.z + n.z;
            PortVertex.of(out).addVertex(m, ox - u.x - v.x, oy - u.y - v.y, oz - u.z - v.z).setColor(r, g, b, 255).setUv(sprite.getU0(), sprite.getV1()).setLight(0xF000F0).endVertex();
            PortVertex.of(out).addVertex(m, ox + u.x - v.x, oy + u.y - v.y, oz + u.z - v.z).setColor(r, g, b, 255).setUv(sprite.getU1(), sprite.getV1()).setLight(0xF000F0).endVertex();
            PortVertex.of(out).addVertex(m, ox + u.x + v.x, oy + u.y + v.y, oz + u.z + v.z).setColor(r, g, b, 255).setUv(sprite.getU1(), sprite.getV0()).setLight(0xF000F0).endVertex();
            PortVertex.of(out).addVertex(m, ox - u.x + v.x, oy - u.y + v.y, oz - u.z + v.z).setColor(r, g, b, 255).setUv(sprite.getU0(), sprite.getV0()).setLight(0xF000F0).endVertex();
        }
    }

    /** The block atlas as a full-bright cutout, for {@link #spriteBox}. */
    static RenderType blocks() {
        return RenderType.text(TextureAtlas.LOCATION_BLOCKS);
    }
}
