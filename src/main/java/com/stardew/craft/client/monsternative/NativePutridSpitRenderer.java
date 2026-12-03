package com.stardew.craft.client.monsternative;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.entity.projectile.PutridSpitEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import com.stardew.craft.port.PortVertex;
final class NativePutridSpitRenderer extends EntityRenderer<PutridSpitEntity> {
    static final ResourceLocation TEXTURE = new ResourceLocation("stardewcraft:textures/entity/monster_native/putrid_spit.png");

    NativePutridSpitRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override public ResourceLocation getTextureLocation(PutridSpitEntity shot) { return TEXTURE; }

    @Override public void render(PutridSpitEntity shot, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        double age = shot.tickCount + partial;
        float size = (float) Math.min(.35, .17 + age * .018);
        int packed = LightTexture.pack(Math.max(11, LightTexture.block(light)), LightTexture.sky(light));
        var consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        stack.pushPose();
        stack.translate(0, shot.getBbHeight() / 2, 0);
        if (age > 1) {
            var tail = shot.getDeltaMovement().scale(-.52);
            stack.pushPose();
            stack.translate(tail.x, tail.y, tail.z);
            stack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
            stack.mulPose(Axis.ZP.rotationDegrees((float) (age * 17 - 25)));
            quad(consumer, stack.last(), size * .53F, packed, 0xffb5c85a);
            stack.popPose();
        }
        stack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
        stack.mulPose(Axis.ZP.rotationDegrees((float) (age * 17)));
        quad(consumer, stack.last(), size, packed, -1);
        stack.popPose();
        super.render(shot, yaw, partial, stack, buffers, light);
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer buffer, PoseStack.Pose pose, float size, int light, int color) {
        float half = size / 2F;
        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2;
            boolean top = i >= 2;
            PortVertex.of(buffer).addVertex(pose.pose(), right ? half : -half, top ? half : -half, 0)
                    .setColor(color).setUv(right ? 1 : 0, top ? 0 : 1)
                    .setLight(light).setOverlay(OverlayTexture.NO_OVERLAY).setNormal(pose, 0, 0, 1).endVertex();
        }
    }
}
