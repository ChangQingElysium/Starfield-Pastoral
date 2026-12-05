package com.stardew.craft.client.monsternative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** Posed eye sockets and the original 64 by 32 expression sheet. See signals/fit.mjs. */
final class SlimeSignals {
    private static final ResourceLocation SHEET = new ResourceLocation(
            "stardewcraft", "textures/entity/monster_native/slime_signals.png");
    private final NativeNpcModel.Quad left;
    private final NativeNpcModel.Quad right;
    private final NativeNpcModel.Quad front;

    SlimeSignals(NativeNpcModel model) {
        left = model.quads().stream().filter(q -> q.sourcePart().equals("eye_left")).findFirst().orElseThrow();
        right = model.quads().stream().filter(q -> q.sourcePart().equals("eye_right")).findFirst().orElseThrow();
        front = model.quads().stream().filter(q -> q.sourcePart().equals("gel_skin") && q.normal()[2] < -.99f)
                .findFirst().orElseThrow();
    }

    private static Vector3f corner(Matrix4f[] bones, NativeNpcModel.Quad quad, int index) {
        var v = quad.vertices()[index];
        return bones[quad.bone()].transformPosition(new Vector3f(v[0], v[1], v[2]));
    }

    void face(PoseStack stack, MultiBufferSource buffers, Matrix4f[] bones, int frame, boolean tiger,
              int light, int overlay) {
        var origin = corner(bones, front, 0);
        var across = corner(bones, front, 3).sub(origin);
        var down = corner(bones, front, 1).sub(origin);
        float width = across.length(), height = down.length();
        across.normalize();
        down.normalize();
        var normal = down.cross(across, new Vector3f()).normalize();
        var middle = corner(bones, left, 0).lerp(corner(bones, right, 2), .5f);
        var delta = new Vector3f(middle).sub(origin);
        float x = delta.dot(across), y = delta.dot(down);
        boolean glasses = frame >= 4;
        // Clamp the union of the four expressions to keep a stable center while blinking.
        float cx = glasses ? width / 2 : Mth.clamp(x, 3.125f, width - 3.125f);
        float cy = glasses ? height / 2 : Mth.clamp(y, 1.625f, height - 1.625f);
        middle.fma(cx - x, across).fma(cy - y, down);
        if (glasses) {
            across.mul(width / 12);
            down.mul(height / 8);
        }
        var start = middle.fma(-6, across).fma(glasses ? -4 : -5.5f, down);
        int u = frame == 5 ? 0 : frame % 4 * 16;
        int v = glasses ? 16 : tiger ? 8 : 0;
        var out = buffers.getBuffer(RenderType.entityTranslucentCull(SHEET));
        pixel(out, stack.last(), start, normal, u, v, light, overlay);
        pixel(out, stack.last(), start.fma(8, down), normal, u, v + 8, light, overlay);
        pixel(out, stack.last(), start.fma(12, across), normal, u + 12, v + 8, light, overlay);
        pixel(out, stack.last(), start.fma(-8, down), normal, u + 12, v, light, overlay);
    }

    static void mark(PoseStack stack, MultiBufferSource buffers, Quaternionf camera, int signal, float top) {
        boolean heart = signal == 1;
        int u = heart ? 0 : 8;
        int pivot = heart ? 3 : 4;
        stack.pushPose();
        stack.mulPose(camera);
        stack.translate(0, top, 0);
        stack.scale(1f / 16, 1f / 16, 1f / 16);
        var out = buffers.getBuffer(RenderType.entityTranslucentCull(SHEET));
        var normal = new Vector3f(0, 0, 1);
        var pos = new Vector3f(-pivot, 7 + pivot, 0);
        int light = LightTexture.FULL_BRIGHT, overlay = OverlayTexture.NO_OVERLAY;
        pixel(out, stack.last(), pos, normal, u, 24, light, overlay);
        pixel(out, stack.last(), pos.add(0, -8, 0), normal, u, 32, light, overlay);
        pixel(out, stack.last(), pos.add(8, 0, 0), normal, u + 8, 32, light, overlay);
        pixel(out, stack.last(), pos.add(0, 8, 0), normal, u + 8, 24, light, overlay);
        stack.popPose();
    }

    private static void pixel(VertexConsumer out, PoseStack.Pose pose, Vector3f point, Vector3f normal,
                              int u, int v, int light, int overlay) {
        PortVertex.of(out).addVertex(pose.pose(), point.x, point.y, point.z).setColor(-1).setUv(u / 64f, v / 32f)
                .setOverlay(overlay).setLight(light).setNormal(pose, normal.x, normal.y, normal.z).endVertex();
    }
}
