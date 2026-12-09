package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.firstperson.CutlassPixels;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * A camera-facing band of pixels along a world polyline, 32 texels a block, in the cutlass palette
 * unless given another:
 * columns run along the line from its head, rows across it. Mirrors {@code PixStrip} in
 * {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
final class PixStrip {
    static final float PPB = 32;

    interface Painter {
        /** Palette index or NaN for texel column {@code a} (from the head), {@code row}, laid {@code age} ms ago. */
        float at(float a, int row, float age, float t);
    }

    private final PixelCanvas canvas;
    private final int cols, rows;
    private final float nearCut;
    private final int[] pal;

    PixStrip(int cols, int rows, float nearCut) {
        this(cols, rows, nearCut, CutlassPixels.PAL);
    }

    /** A strip on its own palette {@code pal}. */
    PixStrip(int cols, int rows, float nearCut, int[] pal) {
        canvas = PixelCanvas.obtain(cols, rows);
        this.cols = cols;
        this.rows = rows;
        this.nearCut = nearCut;
        this.pal = pal;
    }

    void close() {
        canvas.release();
    }

    /** {@code pts} and {@code born} run from the head to the tail; {@code t} is the owner's clock. */
    void draw(MultiBufferSource buffers, Matrix4f m, Vec3 eye, List<Vec3> pts, List<Float> born, float t, Painter paint) {
        int n = pts.size();
        if (n < 2) return;
        float[] arc = new float[n];
        for (int i = 1; i < n; i++) arc[i] = arc[i - 1] + (float) pts.get(i).distanceTo(pts.get(i - 1)) * PPB;
        int len = Math.min(cols, (int) Math.ceil(arc[n - 1]));
        if (len < 2) return;
        float ft = (float) Math.floor(t / 20) * 20 + 10;
        PixelGrid g = canvas.grid;
        g.clear();
        int k = 1;
        for (int i = 0; i < len; i++) {
            float ai = i + 0.5f;
            while (k < n - 1 && arc[k] < ai) k++;
            float span = Math.max(1.0E-6f, arc[k] - arc[k - 1]);
            float f = Math.max(0, Math.min(1, (ai - arc[k - 1]) / span));
            float b = born.get(k - 1) + (born.get(k) - born.get(k - 1)) * f;
            for (int j = 0; j < rows; j++) {
                float idx = paint.at(ai, j, ft - b, ft);
                if (!Float.isNaN(idx)) g.a[j * cols + i] = (byte) Math.min(8, Math.round(idx));
            }
        }
        canvas.upload(g, pal);
        VertexConsumer out = buffers.getBuffer(canvas.type());
        float hw = rows / PPB / 2;
        for (int i = 1; i < n; i++) {
            if (arc[i - 1] > cols) break;
            Vector3f a = rel(pts.get(i - 1), eye), b = rel(pts.get(i), eye);
            // The part right at the eye is left out so it never fills the screen.
            if (a.length() < nearCut || b.length() < nearCut) continue;
            Vector3f tg = new Vector3f(b).sub(a);
            if (tg.lengthSquared() < 1.0E-10f) continue;
            Vector3f sa = new Vector3f(tg).cross(a), sb = new Vector3f(tg).cross(b);
            if (sa.lengthSquared() < 1.0E-12f || sb.lengthSquared() < 1.0E-12f) continue;
            sa.normalize(hw);
            sb.normalize(hw);
            float ua = arc[i - 1] / cols, ub = Math.min(arc[i], cols) / cols;
            Vector3f a0 = new Vector3f(a).add(sa), a1 = new Vector3f(a).sub(sa), b0 = new Vector3f(b).add(sb), b1 = new Vector3f(b).sub(sb);
            vertex(out, m, a0, ua, 0);
            vertex(out, m, b0, ub, 0);
            vertex(out, m, b1, ub, 1);
            vertex(out, m, a1, ua, 1);
            vertex(out, m, a1, ua, 1);
            vertex(out, m, b1, ub, 1);
            vertex(out, m, b0, ub, 0);
            vertex(out, m, a0, ua, 0);
        }
    }

    void endBatch(MultiBufferSource.BufferSource buffers) {
        buffers.endBatch(canvas.type());
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float u, float v) {
        PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(255, 255, 255, 255).setUv(u, v).setLight(0xF000F0).endVertex();
    }
}
