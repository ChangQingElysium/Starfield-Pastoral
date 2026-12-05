package com.stardew.craft.client.monsternative;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.entity.projectile.DetachedSlimeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import com.stardew.craft.port.PortVertex;
final class DetachedSlimeRenderer extends EntityRenderer<DetachedSlimeEntity> {
    private static final ResourceLocation BODY = new ResourceLocation("stardewcraft:textures/entity/monster_native/detached_slime.png");
    private static final ResourceLocation SHADOW = new ResourceLocation("stardewcraft:textures/gui/fair/target_game/shadow.png");

    DetachedSlimeRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(DetachedSlimeEntity entity) { return BODY; }

    @Override public void render(DetachedSlimeEntity entity, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.translate(0, entity.getBbHeight() / 2 - .37, 0);
        stack.mulPose(Axis.XP.rotationDegrees(-90));
        sprite(stack, buffers, SHADOW, .375f, .21875f, 0xbfffffff, light);
        stack.popPose();
        stack.pushPose();
        stack.translate(0, entity.getBbHeight() / 2 + .375, 0);
        stack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
        stack.mulPose(Axis.ZP.rotation((float) (-(entity.tickCount + partial) * 3 * Math.PI / 16)));
        sprite(stack, buffers, BODY, 1, 1, 0xff000000 | entity.color(), light);
        stack.popPose();
    }

    private static void sprite(PoseStack stack, MultiBufferSource buffers, ResourceLocation texture,
                               float width, float height, int tint, int light) {
        var vertices = buffers.getBuffer(RenderType.entityTranslucent(texture));
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1 : 0;
            float v = i < 2 ? 1 : 0;
            PortVertex.of(vertices).addVertex(stack.last().pose(), (u - .5f) * width, (.5f - v) * height, 0)
                    .setColor(tint).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(stack.last(), 0, 0, 1).endVertex();
        }
    }
}
