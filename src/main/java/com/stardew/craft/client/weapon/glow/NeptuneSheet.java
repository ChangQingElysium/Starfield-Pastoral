package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.NeptunePixels;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * One swept water surface of Neptune's glaive's skills: a grid of {@code (columns + 1) × rows}
 * points whose shape is rebuilt every frame, wearing a texture painted texel by texel on the
 * glaive's palette. The side counted as the front is drawn as painted; the other side is tinted
 * darker and bluer, as the preview's shaders do with {@code gl_FrontFacing}. Also the small
 * shaded cubes the skills throw as drops and dirt.
 */
final class NeptuneSheet {
    /** The preview's light, from above and a little to the front. */
    static final Vector3f LIGHT = new Vector3f(-0.3f, 1, 0.5f).normalize();
    /** Cube faces +x, -x, +y, -y, +z, -z, shaded as the preview's boxes. */
    private static final float[] FACE = {0.8f, 0.8f, 1, 0.62f, 0.9f, 0.72f};

    final int cols, rows, tw, th;
    /** Points in pixels (x y z), texture coordinates and light per point. */
    final float[] pos, u, v, shade;
    /** Per row: true when the triangles {@code (c,k) (c+1,k) (c,k+1)} face their front. */
    final boolean[] ccwFront;
    private final float[] back;
    private PixelCanvas canvas;
    /** The 20 ms frame now painted. */
    int frame = Integer.MIN_VALUE;
    boolean visible;

    NeptuneSheet(int cols, int rows, int tw, int th, float[] backTint) {
        this.cols = cols;
        this.rows = rows;
        this.tw = tw;
        this.th = th;
        int n = (cols + 1) * rows;
        pos = new float[n * 3];
        u = new float[n];
        v = new float[n];
        shade = new float[n];
        ccwFront = new boolean[rows];
        java.util.Arrays.fill(ccwFront, true);
        back = backTint;
    }

    PixelGrid grid() {
        if (canvas == null) canvas = PixelCanvas.obtain(tw, th);
        return canvas.grid;
    }

    /** Clears the texture for a new frame. */
    PixelGrid begin() {
        PixelGrid g = grid();
        g.clear();
        return g;
    }

    void upload() {
        if (canvas != null) canvas.upload(canvas.grid, NeptunePixels.PAL);
    }

    void close() {
        if (canvas != null) canvas.release();
        canvas = null;
    }

    void set(int c, int k, float x, float y, float z) {
        int i = (c * rows + k) * 3;
        pos[i] = x;
        pos[i + 1] = y;
        pos[i + 2] = z;
    }

    /** Light per point from the normal across columns (closed round) and down rows: {@code base + (1-base)|n·L|}. */
    void shadeClosed(float base) {
        Vector3f a = new Vector3f(), b = new Vector3f(), n = new Vector3f();
        for (int c = 0; c <= cols; c++) {
            int cp = (c + cols - 1) % cols, cn = (c + 1) % cols;
            for (int k = 0; k < rows; k++) {
                int kp = Math.max(0, k - 1), kn = Math.min(rows - 1, k + 1);
                a.set(px(cn, k) - px(cp, k), py(cn, k) - py(cp, k), pz(cn, k) - pz(cp, k));
                b.set(px(c, kn) - px(c, kp), py(c, kn) - py(c, kp), pz(c, kn) - pz(c, kp));
                a.cross(b, n);
                float l = n.length();
                shade[c * rows + k] = l < 1e-7f ? 0.9f : base + (1 - base) * Math.abs(n.dot(LIGHT) / l);
            }
        }
    }

    float px(int c, int k) {
        return pos[(c * rows + k) * 3];
    }

    float py(int c, int k) {
        return pos[(c * rows + k) * 3 + 1];
    }

    float pz(int c, int k) {
        return pos[(c * rows + k) * 3 + 2];
    }

    /** Draws the sheet with its pixel points placed at {@code o} (blocks, relative to the eye). */
    void draw(MultiBufferSource buffers, Matrix4f m, Vector3f o) {
        if (!visible || canvas == null) return;
        VertexConsumer out = buffers.getBuffer(canvas.type());
        float s = 1 / 16f;
        for (int c = 0; c < cols; c++) {
            for (int k = 0; k < rows - 1; k++) {
                int i0 = c * rows + k, i1 = (c + 1) * rows + k, i2 = (c + 1) * rows + k + 1, i3 = c * rows + k + 1;
                boolean front = ccwFront[k + 1];
                // The winding (c,k) (c+1,k) (c+1,k+1) (c,k+1), then the same face turned over.
                quad(out, m, o, s, i0, i1, i2, i3, front);
                quad(out, m, o, s, i3, i2, i1, i0, !front);
            }
        }
    }

    private void quad(VertexConsumer out, Matrix4f m, Vector3f o, float s, int a, int b, int c, int d, boolean front) {
        vertex(out, m, o, s, a, front);
        vertex(out, m, o, s, b, front);
        vertex(out, m, o, s, c, front);
        vertex(out, m, o, s, d, front);
    }

    private void vertex(VertexConsumer out, Matrix4f m, Vector3f o, float s, int i, boolean front) {
        float l = shade[i];
        float r = l, g = l, b = l;
        if (!front) {
            r *= back[0];
            g *= back[1];
            b *= back[2];
        }
        PortVertex.of(out).addVertex(m, o.x + pos[i * 3] * s, o.y + pos[i * 3 + 1] * s, o.z + pos[i * 3 + 2] * s)
                .setColor(Math.min(1, r), Math.min(1, g), Math.min(1, b), 1).setUv(u[i], v[i]).setLight(0xF000F0).endVertex();
    }

    // ---------------------------------------------------------------- cubes

    static VertexConsumer cubes(MultiBufferSource buffers) {
        return buffers.getBuffer(PixelCanvas.squares());
    }

    /** An upright cube {@code sx sy sz} blocks centred on {@code c} (relative to the eye), shaded per face. */
    static void cube(VertexConsumer out, Matrix4f m, float cx, float cy, float cz, float sx, float sy, float sz, int rgb) {
        float x0 = cx - sx / 2, x1 = cx + sx / 2, y0 = cy - sy / 2, y1 = cy + sy / 2, z0 = cz - sz / 2, z1 = cz + sz / 2;
        face(out, m, rgb, FACE[0], x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(out, m, rgb, FACE[1], x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(out, m, rgb, FACE[2], x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        face(out, m, rgb, FACE[3], x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(out, m, rgb, FACE[4], x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(out, m, rgb, FACE[5], x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
    }

    /**
     * A turned cube: unit axes {@code q} applied to {@code size}, lit by how its faces meet the light
     * ({@code .62 + .38|n·L|}) and blended {@code flash} toward white.
     */
    static void cube(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float size, int rgb, float flash) {
        Vector3f x = q.transform(new Vector3f(size / 2, 0, 0)), y = q.transform(new Vector3f(0, size / 2, 0)),
                z = q.transform(new Vector3f(0, 0, size / 2));
        turned(out, m, c, x, y, z, rgb, flash);
        turned(out, m, c, new Vector3f(x).negate(), z, y, rgb, flash);
        turned(out, m, c, y, z, x, rgb, flash);
        turned(out, m, c, new Vector3f(y).negate(), x, z, rgb, flash);
        turned(out, m, c, z, x, y, rgb, flash);
        turned(out, m, c, new Vector3f(z).negate(), y, x, rgb, flash);
    }

    /** The face at {@code c + n} spanned by {@code a} and {@code b}, wound so it faces along {@code n}. */
    private static void turned(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f n, Vector3f a, Vector3f b, int rgb,
            float flash) {
        Vector3f nn = new Vector3f(n).normalize();
        float l = 0.62f + 0.38f * Math.abs(nn.dot(LIGHT));
        // Wind so (a × b) points along n.
        Vector3f cr = new Vector3f(a).cross(b);
        Vector3f u = a, w = cr.dot(n) >= 0 ? b : new Vector3f(b).negate();
        float ox = c.x + n.x, oy = c.y + n.y, oz = c.z + n.z;
        int col = tint(rgb, l, flash);
        corner(out, m, ox - u.x - w.x, oy - u.y - w.y, oz - u.z - w.z, col);
        corner(out, m, ox + u.x - w.x, oy + u.y - w.y, oz + u.z - w.z, col);
        corner(out, m, ox + u.x + w.x, oy + u.y + w.y, oz + u.z + w.z, col);
        corner(out, m, ox - u.x + w.x, oy - u.y + w.y, oz - u.z + w.z, col);
    }

    private static void face(VertexConsumer out, Matrix4f m, int rgb, float l, float ax, float ay, float az, float bx, float by,
            float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        int col = tint(rgb, l, 0);
        corner(out, m, ax, ay, az, col);
        corner(out, m, bx, by, bz, col);
        corner(out, m, cx, cy, cz, col);
        corner(out, m, dx, dy, dz, col);
    }

    private static int tint(int rgb, float l, float flash) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * l), g = (int) Math.min(255, (rgb >> 8 & 255) * l),
                b = (int) Math.min(255, (rgb & 255) * l);
        if (flash > 0) {
            float f = flash * 0.85f;
            r = (int) (r + (255 - r) * f);
            g = (int) (g + (255 - g) * f);
            b = (int) (b + (255 - b) * f);
        }
        return r << 16 | g << 8 | b;
    }

    private static void corner(VertexConsumer out, Matrix4f m, float x, float y, float z, int rgb) {
        PortVertex.of(out).addVertex(m, x, y, z).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).setUv(0.5f, 0.5f).setLight(0xF000F0).endVertex();
    }
}
