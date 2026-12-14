package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** Shared native geometry, UV, normal and material passes for NPCs and construction actors. */
public final class NativeNpcPoseRenderer {
    private static final float AVATAR_SKIN_UV_SCALE = 2F; // 64px skin coordinates in a 128px formal atlas.
    private final Vector3f vertex = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private final Matrix3f normalMatrix = new Matrix3f();
    private static final double CLOTH_DETAIL_DISTANCE_SQR = 48D * 48D;
    private float[] boneAlpha;
    private int[] quadPass = new int[0];
    private float[] quadAlpha = new float[0];

    public void render(net.minecraft.world.entity.Entity entity,PoseStack stack,MultiBufferSource buffers,int light,
                            NativeNpcModel model,NativeNpcPose currentPose,float bodyYaw) {
        render(entity, stack, buffers, light, model, currentPose, bodyYaw, model.texture());
    }

    public void render(net.minecraft.world.entity.Entity entity, PoseStack stack, MultiBufferSource buffers, int light,
                       NativeNpcModel model, NativeNpcPose currentPose, float bodyYaw, String texture) {
        if (entity.isInvisible()) return;
        stack.pushPose();
        applyModelTransform(stack,model,bodyYaw);
        // Beyond this distance a skirt hem is a few pixels tall; skip its per-frame contact solve.
        var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        currentPose.setClothDetail(entity.distanceToSqr(camera) <= CLOTH_DETAIL_DISTANCE_SQR);
        try {
            renderGeometry(stack, buffers, light, model, currentPose, 1F, 0xffffff, null, texture);
        } finally {
            currentPose.setClothDetail(true);
        }
        stack.popPose();
    }

    /** Geometry-only pass shared with placed Generic furniture; caller owns units and orientation. */
    public void renderGeometry(PoseStack stack, MultiBufferSource buffers, int light,
                               NativeNpcModel model, NativeNpcPose currentPose) {
        renderGeometry(stack, buffers, light, model, currentPose, 1F);
    }

    public void renderGeometry(PoseStack stack, MultiBufferSource buffers, int light,
                               NativeNpcModel model, NativeNpcPose currentPose, float opacity) {
        renderGeometry(stack, buffers, light, model, currentPose, opacity, 0xffffff);
    }

    public void renderGeometry(PoseStack stack, MultiBufferSource buffers, int light,
                               NativeNpcModel model, NativeNpcPose currentPose, float opacity, int rgb) {
        renderGeometry(stack, buffers, light, model, currentPose, opacity, rgb, null, model.texture());
    }

    public record AvatarSkin(ResourceLocation texture, boolean hat, boolean leftSleeve, boolean rightSleeve) {
        boolean shows(String part) {
            return switch (part) {
                case "avatar_hat" -> hat;
                case "avatar_hand_layer_left" -> leftSleeve;
                case "avatar_hand_layer_right" -> rightSleeve;
                default -> true;
            };
        }
    }

    public static void applyModelTransform(PoseStack stack, NativeNpcModel model, float bodyYaw) {
        // Generic front is -Z; MC yaw zero faces +Z. Convert model units once.
        stack.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        stack.scale(1/16F, 1/16F, 1/16F);
        stack.translate(0, model.profile().groundOffset(), 0);
    }

    public void renderAvatar(PoseStack stack, MultiBufferSource buffers, int light,
                             NativeNpcModel model, NativeNpcPose currentPose, AvatarSkin skin) {
        renderGeometry(stack, buffers, light, model, currentPose, 1F, 0xffffff, skin, model.texture());
    }

    private void renderGeometry(PoseStack stack, MultiBufferSource buffers, int light,
                                NativeNpcModel model, NativeNpcPose currentPose, float opacity, int rgb,
                                AvatarSkin skin, String texturePath) {
        int red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
        var matrices = currentPose.matrices();
        var surface = currentPose.surfaceVertices(matrices);
        var texture = new ResourceLocation(texturePath);
        // Classify every quad once per frame instead of once per pass: inherited bone opacity
        // and the material pass are the same for all six passes.
        int quadCount = model.quads().size();
        boneAlpha = currentPose.boneOpacities(boneAlpha);
        if (quadPass.length < quadCount) { quadPass = new int[quadCount]; quadAlpha = new float[quadCount]; }
        int[] populated = new int[6];
        for (int qi=0;qi<quadCount;qi++) {
            var quad=model.quads().get(qi);
            float alpha = opacity * (quad.bone() >= 0 ? boneAlpha[quad.bone()] : 1F);
            boolean transparent = quad.translucent() || alpha < .999F;
            int pass = alpha <= .001F ? -1 : transparent ? 2 : quad.cull() ? 1 : 0;
            if (pass >= 0 && skin != null && quad.sourcePart().startsWith("avatar_")) {
                pass = skin.shows(quad.sourcePart()) ? pass + 3 : -1;
            }
            quadPass[qi] = pass; quadAlpha[qi] = alpha;
            if (pass >= 0) populated[pass]++;
        }
        for (int passIndex = opacity < .999F ? 2 : 0; passIndex < (skin == null ? 3 : 6); passIndex++) {
            // An unused pass would still switch the shared buffer and force an extra draw call.
            if (populated[passIndex] == 0) continue;
            boolean playerSkin = passIndex >= 3;
            int pass = passIndex % 3;
            ResourceLocation material = playerSkin ? skin.texture() : texture;
            float uvScale = playerSkin ? AVATAR_SKIN_UV_SCALE : 1F;
            boolean translucent = pass == 2;
            var consumer = buffers.getBuffer(translucent ? RenderType.entityTranslucent(material)
                    : pass == 1 ? RenderType.entityCutout(material) : RenderType.entityCutoutNoCull(material));
            for (int qi=0;qi<quadCount;qi++) {
                if (quadPass[qi] != passIndex) continue;
                var quad=model.quads().get(qi);
                float alpha = quadAlpha[qi];
                var deformed=surface==null?null:surface[qi];
                normal.set(quad.normal());
                if(deformed!=null) {
                    normal.set(deformed[1]).sub(deformed[0][0],deformed[0][1],deformed[0][2]);
                    vertex.set(deformed[2]).sub(deformed[0][0],deformed[0][1],deformed[0][2]);
                    normal.cross(vertex).normalize();
                } else if (quad.bone() >= 0) {
                    matrices[quad.bone()].normal(normalMatrix).transform(normal).normalize();
                }
                var lid = quad.eyelid();
                float closure = lid == null ? 0 : currentPose.eyelidClosure(lid.bone());
                if (closure > 0) {
                    float edge = lid.top() - (lid.top() - lid.bottom()) * closure;
                    var corners = quad.vertices();
                    float split = com.stardew.craft.port.PortJava.clamp((corners[0][1] - edge) / (corners[0][1] - corners[1][1]), 0F, 1F);
                    // Two non-overlapping bands share an edge, normal and head transform even at grazing angles.
                    if (split > 0) drawEyeBand(consumer, stack, matrices[quad.bone()], corners, lid.uv(),
                            0, split, rgb, alpha, light);
                    if (split < 1) drawEyeBand(consumer, stack, matrices[quad.bone()], corners, null,
                            split, 1, rgb, alpha, light);
                    continue;
                }
                for (int vi=0;vi<4;vi++) {
                    var v=quad.vertices()[vi];
                    vertex.set(v[0], v[1], v[2]);
                    if(deformed!=null)vertex.set(deformed[vi]);
                    else if (quad.bone() >= 0) matrices[quad.bone()].transformPosition(vertex);
                    PortVertex.of(consumer).addVertex(stack.last().pose(), vertex.x, vertex.y, vertex.z)
                            .setColor(red,green,blue,Math.round(255*alpha)).setUv(v[3]*uvScale,v[4]*uvScale)
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                            .setNormal(stack.last(), normal.x, normal.y, normal.z).endVertex();
                }
            }
        }
    }

    private void drawEyeBand(VertexConsumer consumer, PoseStack stack,
                             Matrix4f head, float[][] corners, float[] lidUv, float top, float bottom,
                             int rgb, float alpha, int light) {
        for (int i = 0; i < 4; i++) {
            boolean right = i < 2;
            float t = i == 0 || i == 3 ? top : bottom;
            var upper = corners[right ? 0 : 3];
            var lower = corners[right ? 1 : 2];
            vertex.set(upper[0], Mth.lerp(t, upper[1], lower[1]), upper[2]);
            head.transformPosition(vertex);
            float u = lidUv == null ? upper[3] : lidUv[right ? 0 : 2];
            float v = lidUv == null ? Mth.lerp(t, upper[4], lower[4])
                                    : Mth.lerp(t, lidUv[1], lidUv[3]);
            PortVertex.of(consumer).addVertex(stack.last().pose(), vertex.x, vertex.y, vertex.z)
                    .setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, Math.round(255*alpha)).setUv(u,v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(stack.last(), normal.x, normal.y, normal.z).endVertex();
        }
    }
}
