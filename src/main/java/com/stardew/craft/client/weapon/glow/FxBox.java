package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * Solid 3D debris for weapon effects: small boxes shaded per face (top bright, bottom dark), drawn in the pixel
 * squares' buffer. {@link Piece} is one flying piece: thrown, spun, pulled down, shrinking over its last stretch.
 */
public final class FxBox {
    /** Shade of the +x, -x, +y, -y, +z, -z faces. */
    private static final float[] SHADE = {0.82f, 0.74f, 1, 0.52f, 0.9f, 0.66f};

    private FxBox() {}

    /** One flying piece of debris. Sizes in blocks; spin in radians a second about {@code axis}. */
    public record Piece(Vec3 at, Vec3 vel, Vector3f axis, float spin, double start, double life, int rgb, float sx, float sy, float sz,
            float gravity) {}

    /** Draws every live piece and drops the finished ones. */
    public static void draw(MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 cam, List<Piece> pieces, double now) {
        pieces.removeIf(p -> now - p.start() > p.life());
        if (pieces.isEmpty()) return;
        VertexConsumer out = buffers.getBuffer(PixelCanvas.squares());
        for (Piece p : pieces) {
            double t = now - p.start();
            if (t < 0) continue;
            double k = t / 1000;
            // Air drag on the throw, gravity on top
            Vec3 at = p.at().add(p.vel().scale(k * (1 - 0.45 * k))).add(0, -p.gravity() * k * k, 0);
            double left = p.life() - t;
            float s = (float) Math.min(1, left / (p.life() * 0.3));
            Quaternionf q = new Quaternionf().rotateAxis((float) (p.spin() * k), p.axis());
            box(out, m, new Vector3f((float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z)), q, p.sx() * s, p.sy() * s,
                    p.sz() * s, p.rgb());
        }
        buffers.endBatch(PixelCanvas.squares());
    }

    /** A solid box of {@code rgb} centred on {@code c} (relative to the camera). */
    public static void box(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz, int rgb) {
        Vector3f x = q.transform(new Vector3f(sx / 2, 0, 0)), y = q.transform(new Vector3f(0, sy / 2, 0));
        Vector3f z = q.transform(new Vector3f(0, 0, sz / 2));
        Vector3f nx = new Vector3f(x).negate(), ny = new Vector3f(y).negate(), nz = new Vector3f(z).negate();
        // Shade by where each face points in the world, so a tumbling piece keeps its light on top
        face(out, m, c, x, y, z, rgb);
        face(out, m, c, nx, z, y, rgb);
        face(out, m, c, y, z, x, rgb);
        face(out, m, c, ny, x, z, rgb);
        face(out, m, c, z, x, y, rgb);
        face(out, m, c, nz, y, x, rgb);
    }

    private static void face(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f n, Vector3f u, Vector3f v, int rgb) {
        float len = n.length();
        float up = len < 1e-6f ? 0 : n.y / len, side = len < 1e-6f ? 0 : n.x / len;
        float shade = up >= 0 ? SHADE[4] + (SHADE[2] - SHADE[4]) * up : SHADE[4] + (SHADE[3] - SHADE[4]) * -up;
        shade -= 0.06f * Math.max(0, -side);
        int r = Math.round((rgb >> 16 & 0xFF) * shade), g = Math.round((rgb >> 8 & 0xFF) * shade), b = Math.round((rgb & 0xFF) * shade);
        float cx = c.x + n.x, cy = c.y + n.y, cz = c.z + n.z;
        corner(out, m, cx - u.x - v.x, cy - u.y - v.y, cz - u.z - v.z, r, g, b);
        corner(out, m, cx + u.x - v.x, cy + u.y - v.y, cz + u.z - v.z, r, g, b);
        corner(out, m, cx + u.x + v.x, cy + u.y + v.y, cz + u.z + v.z, r, g, b);
        corner(out, m, cx - u.x + v.x, cy - u.y + v.y, cz - u.z + v.z, r, g, b);
    }

    private static void corner(VertexConsumer out, Matrix4f m, float x, float y, float z, int r, int g, int b) {
        PortVertex.of(out).addVertex(m, x, y, z).setColor(r, g, b, 255).setUv(0.5f, 0.5f).setLight(0xF000F0).endVertex();
    }
}
