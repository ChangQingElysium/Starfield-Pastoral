package com.stardew.craft.client.weapon.vfx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * Smooth world-space geometry for the effect atlases. Curves are subdivided finely so the
 * shape reads as high-definition; the pixel look comes from nearest sampling of the atlas.
 * Vectors are in camera-relative world space.
 */
public final class WeaponVfxMesh {
    private WeaponVfxMesh() {}

    /**
     * Polar band in the plane spanned by {@code axisA} (angle 0) and {@code axisB} (angle pi/2).
     * u follows the angle from {@code angle0} to {@code angle1}; v runs from the outer radius
     * (texture top) to the inner radius.
     */
    public static void polarStrip(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade,
                                  Vector3f centre, Vector3f axisA, Vector3f axisB,
                                  float angle0, float angle1, float innerRadius, float outerRadius) {
        int segments = Math.max(4, Math.min(64, (int) Math.ceil(Math.abs(angle1 - angle0) * outerRadius * 6.0F)));
        Vector3f inner0 = new Vector3f();
        Vector3f outer0 = new Vector3f();
        Vector3f inner1 = new Vector3f();
        Vector3f outer1 = new Vector3f();
        polar(centre, axisA, axisB, angle0, innerRadius, inner0);
        polar(centre, axisA, axisB, angle0, outerRadius, outer0);
        for (int i = 1; i <= segments; i++) {
            float t0 = (i - 1) / (float) segments;
            float t1 = i / (float) segments;
            float angle = angle0 + (angle1 - angle0) * t1;
            polar(centre, axisA, axisB, angle, innerRadius, inner1);
            polar(centre, axisA, axisB, angle, outerRadius, outer1);
            vertex(out, pose, outer0, uv.u(t0), uv.v0(), shade);
            vertex(out, pose, outer1, uv.u(t1), uv.v0(), shade);
            vertex(out, pose, inner1, uv.u(t1), uv.v1(), shade);
            vertex(out, pose, inner0, uv.u(t0), uv.v1(), shade);
            inner0.set(inner1);
            outer0.set(outer1);
        }
    }

    /** Camera-facing quad along a segment; u runs from {@code from} to {@code to}. */
    public static void beam(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade,
                            Vector3f from, Vector3f to, float width) {
        Vector3f along = new Vector3f(to).sub(from);
        // Camera sits at the origin of camera-relative space.
        Vector3f view = new Vector3f(from).add(to).mul(0.5F);
        Vector3f side = along.cross(view, new Vector3f());
        if (side.lengthSquared() < 1.0E-10F) side.set(0, 1, 0);
        side.normalize(width * 0.5F);
        vertex(out, pose, new Vector3f(from).add(side), uv.u0(), uv.v0(), shade);
        vertex(out, pose, new Vector3f(to).add(side), uv.u1(), uv.v0(), shade);
        vertex(out, pose, new Vector3f(to).sub(side), uv.u1(), uv.v1(), shade);
        vertex(out, pose, new Vector3f(from).sub(side), uv.u0(), uv.v1(), shade);
    }

    /** Camera-facing square rotated by {@code roll} radians. */
    public static void billboard(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade,
                                 Vector3f centre, float size, float roll, Vector3f cameraRight, Vector3f cameraUp) {
        float half = size * 0.5F;
        float cos = (float) Math.cos(roll) * half;
        float sin = (float) Math.sin(roll) * half;
        Vector3f right = new Vector3f(cameraRight).mul(cos).add(new Vector3f(cameraUp).mul(sin));
        Vector3f up = new Vector3f(cameraUp).mul(cos).sub(new Vector3f(cameraRight).mul(sin));
        vertex(out, pose, new Vector3f(centre).sub(right).add(up), uv.u0(), uv.v0(), shade);
        vertex(out, pose, new Vector3f(centre).add(right).add(up), uv.u1(), uv.v0(), shade);
        vertex(out, pose, new Vector3f(centre).add(right).sub(up), uv.u1(), uv.v1(), shade);
        vertex(out, pose, new Vector3f(centre).sub(right).sub(up), uv.u0(), uv.v1(), shade);
    }

    /** Horizontal decal lifted slightly above the surface. */
    public static void groundQuad(VertexConsumer out, Matrix4f pose, WeaponVfxComponent.Uv uv, int shade,
                                  Vector3f centre, float size, float yaw) {
        float half = size * 0.5F;
        float cos = (float) Math.cos(yaw) * half;
        float sin = (float) Math.sin(yaw) * half;
        Vector3f c = new Vector3f(centre).add(0, 0.02F, 0);
        vertex(out, pose, new Vector3f(c).add(-cos + sin, 0, -sin - cos), uv.u0(), uv.v0(), shade);
        vertex(out, pose, new Vector3f(c).add(cos + sin, 0, sin - cos), uv.u1(), uv.v0(), shade);
        vertex(out, pose, new Vector3f(c).add(cos - sin, 0, sin + cos), uv.u1(), uv.v1(), shade);
        vertex(out, pose, new Vector3f(c).add(-cos - sin, 0, -sin + cos), uv.u0(), uv.v1(), shade);
    }

    static void polar(Vector3f centre, Vector3f axisA, Vector3f axisB, float angle, float radius, Vector3f dest) {
        float c = (float) Math.cos(angle) * radius;
        float s = (float) Math.sin(angle) * radius;
        dest.set(centre).add(axisA.x * c + axisB.x * s, axisA.y * c + axisB.y * s, axisA.z * c + axisB.z * s);
    }

    /** {@code shade} scales colour (0-255); additive glow fades by darkening. */
    private static void vertex(VertexConsumer out, Matrix4f pose, Vector3f p, float u, float v, int shade) {
        PortVertex.of(out).addVertex(pose, p.x, p.y, p.z)
                .setColor(shade, shade, shade, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F).endVertex();
    }
}
