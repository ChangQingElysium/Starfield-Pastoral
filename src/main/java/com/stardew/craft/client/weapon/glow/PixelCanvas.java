package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * A texture a pixel effect repaints from a {@link PixelGrid} each 20 ms frame and draws as a flat
 * quad, full-bright with hard edges. Canvases are pooled by size so short effects reuse them.
 */
public final class PixelCanvas {
    /** Texels per block, as for blocks, items and mobs. */
    public static final float TEXELS_PER_BLOCK = 16;
    private static final int[] PAL = {0xFFFDF0, 0xF4F8A4, 0xF3D076, 0xF1B850, 0xE5A247, 0xD87C3F, 0xCB5522, 0xBF2E16,
            0xA71725, 0x6C0A2D, 0x2A0A0C, 0x3A1A12, 0x2A2220};
    private static final Map<Integer, ArrayDeque<PixelCanvas>> POOL = new HashMap<>();
    private static int serial;
    @Nullable private static PixelCanvas swatches;

    public final PixelGrid grid;
    private final DynamicTexture texture;
    private final RenderType type, topType;
    /** The 20 ms frame now on the texture, so an unchanged frame is not uploaded again. */
    public int frame = Integer.MIN_VALUE;

    private PixelCanvas(int w, int h) {
        grid = new PixelGrid(w, h);
        texture = new DynamicTexture(w, h, true);
        ResourceLocation location = new ResourceLocation(StardewCraft.MODID,
                "dynamic/pixel_fx_" + (serial++));
        Minecraft.getInstance().getTextureManager().register(location, texture);
        type = RenderType.text(location);
        topType = RenderType.textSeeThrough(location);
    }

    public static PixelCanvas obtain(int w, int h) {
        ArrayDeque<PixelCanvas> free = POOL.get(w << 16 | h);
        PixelCanvas canvas = free == null ? null : free.poll();
        if (canvas == null) canvas = new PixelCanvas(w, h);
        canvas.frame = Integer.MIN_VALUE;
        return canvas;
    }

    public void release() {
        POOL.computeIfAbsent(grid.w << 16 | grid.h, k -> new ArrayDeque<>()).add(this);
    }

    public RenderType type() {
        return type;
    }

    /** The render type that draws over everything, without the depth test. */
    public RenderType topType() {
        return topType;
    }

    /** Sends the grid to the texture. */
    public void upload() {
        upload(grid, PAL);
    }

    /** Sends {@code source}, a grid of this canvas's size on palette {@code pal}, to the texture. */
    public void upload(PixelGrid source, int[] pal) {
        NativeImage image = texture.getPixels();
        if (image == null) return;
        for (int y = 0; y < grid.h; y++) {
            for (int x = 0; x < grid.w; x++) {
                int idx = source.a[y * source.w + x];
                if (idx < 0 || idx >= pal.length) {
                    image.setPixelRGBA(x, y, 0);
                } else {
                    int rgb = pal[idx];
                    image.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF));
                }
            }
        }
        texture.upload();
    }

    /**
     * Draws the canvas on the quad centred on {@code c} spanning {@code ±halfU} across and
     * {@code ±halfV} down the texture; {@code u1} is how much of its width is used.
     */
    public void quad(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f halfU, Vector3f halfV, float u1) {
        quad(buffers, m, c, halfU, halfV, u1, false);
    }

    /** As {@link #quad(MultiBufferSource, Matrix4f, Vector3f, Vector3f, Vector3f, float)}; {@code top} skips the depth test. */
    public void quad(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f halfU, Vector3f halfV, float u1,
            boolean top) {
        VertexConsumer out = buffers.getBuffer(top ? topType : type);
        Vector3f tl = new Vector3f(c).sub(halfU).sub(halfV), tr = new Vector3f(c).add(halfU).sub(halfV);
        Vector3f br = new Vector3f(c).add(halfU).add(halfV), bl = new Vector3f(c).sub(halfU).add(halfV);
        // Text culls back faces; both windings so either side shows.
        vertex(out, m, bl, 0, 1);
        vertex(out, m, br, u1, 1);
        vertex(out, m, tr, u1, 0);
        vertex(out, m, tl, 0, 0);
        vertex(out, m, tl, 0, 0);
        vertex(out, m, tr, u1, 0);
        vertex(out, m, br, u1, 1);
        vertex(out, m, bl, 0, 1);
    }

    /**
     * Draws the texture rectangle {@code (u0, v0)}–{@code (u1, v1)}, in fractions of the canvas,
     * on the quad {@code a b c d}: a at (u0, v0), b at (u1, v0), c at (u1, v1), d at (u0, v1).
     */
    public void quad(MultiBufferSource buffers, Matrix4f m, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
            float u0, float v0, float u1, float v1) {
        VertexConsumer out = buffers.getBuffer(type);
        vertex(out, m, d, u0, v1);
        vertex(out, m, c, u1, v1);
        vertex(out, m, b, u1, v0);
        vertex(out, m, a, u0, v0);
        vertex(out, m, a, u0, v0);
        vertex(out, m, b, u1, v0);
        vertex(out, m, c, u1, v1);
        vertex(out, m, d, u0, v1);
    }

    /**
     * Draws a single palette colour as a hard square {@code size} blocks wide, for embers and
     * other loose pixels; {@code right} and {@code up} are unit screen axes.
     */
    public static void dot(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float size,
            int index) {
        PixelCanvas swatches = swatches();
        float u = (Math.max(0, Math.min(PAL.length - 1, index)) + 0.5f) / PAL.length, half = size / 2;
        Vector3f r = new Vector3f(right).mul(half), v = new Vector3f(up).mul(half);
        VertexConsumer out = buffers.getBuffer(swatches.type);
        Vector3f bl = new Vector3f(c).sub(r).sub(v), br = new Vector3f(c).add(r).sub(v);
        Vector3f tr = new Vector3f(c).add(r).add(v), tl = new Vector3f(c).sub(r).add(v);
        vertex(out, m, bl, u, 0.5f);
        vertex(out, m, br, u, 0.5f);
        vertex(out, m, tr, u, 0.5f);
        vertex(out, m, tl, u, 0.5f);
        vertex(out, m, tl, u, 0.5f);
        vertex(out, m, tr, u, 0.5f);
        vertex(out, m, br, u, 0.5f);
        vertex(out, m, bl, u, 0.5f);
    }

    /** The render type {@link #dot} draws with, to flush after a batch of dots. */
    public static RenderType dots() {
        return swatches().type;
    }

    /** One texel of each palette colour, which the dots sample. */
    private static PixelCanvas swatches() {
        if (swatches == null) {
            swatches = obtain(PAL.length, 1);
            for (int i = 0; i < PAL.length; i++) swatches.grid.set(i, 0, i);
            swatches.upload();
        }
        return swatches;
    }

    /** A camera-facing square as wide as the grid; {@code right} and {@code up} are unit screen axes. */
    public void billboard(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f right, Vector3f up) {
        billboard(buffers, m, c, right, up, 1);
    }

    /** As {@link #billboard(MultiBufferSource, Matrix4f, Vector3f, Vector3f, Vector3f)}, {@code scale} times as big. */
    public void billboard(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float scale) {
        float half = grid.w / TEXELS_PER_BLOCK / 2 * scale;
        quad(buffers, m, c, new Vector3f(right).mul(half), new Vector3f(up).mul(-half * grid.h / grid.w), 1);
    }

    @Nullable private static PixelCanvas white;

    /** A hard square of any colour {@code size} blocks wide, for block dust; flush with {@link #squares}. */
    public static void square(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float size,
            int rgb) {
        PixelCanvas w = white();
        float half = size / 2;
        Vector3f r = new Vector3f(right).mul(half), v = new Vector3f(up).mul(half);
        VertexConsumer out = buffers.getBuffer(w.type);
        Vector3f bl = new Vector3f(c).sub(r).sub(v), br = new Vector3f(c).add(r).sub(v);
        Vector3f tr = new Vector3f(c).add(r).add(v), tl = new Vector3f(c).sub(r).add(v);
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255;
        for (Vector3f p : new Vector3f[] {bl, br, tr, tl, tl, tr, br, bl}) {
            PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(cr, cg, cb, 255).setUv(0.5f, 0.5f).setLight(0xF000F0).endVertex();
        }
    }

    /** The render type {@link #square} draws with. */
    public static RenderType squares() {
        return white().type;
    }

    /** As {@link #squares}, drawn over everything without the depth test. */
    public static RenderType topSquares() {
        return white().topType;
    }

    private static PixelCanvas white() {
        if (white == null) {
            white = obtain(1, 1);
            white.grid.set(0, 0, 0);
            white.upload(white.grid, new int[] {0xFFFFFF});
        }
        return white;
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float u, float v) {
        PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(255, 255, 255, 255).setUv(u, v).setLight(0xF000F0).endVertex();
    }
}
