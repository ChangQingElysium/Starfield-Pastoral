package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.port.PortCamera;
import com.stardew.craft.client.model.entity.MoonlightJellyGeoModel;
import com.stardew.craft.entity.festival.MoonlightJellyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;

import com.stardew.craft.port.PortVertex;
public class MoonlightJellyRenderer extends BlockbenchEntityRenderer<MoonlightJellyEntity> {
    private static final ResourceLocation GLOW = new ResourceLocation(StardewCraft.MODID, "textures/entity/festival/moonlight_jelly_glow.png");
    private static final int FULL_LIGHT = 0xF000F0;

    public MoonlightJellyRenderer(EntityRendererProvider.Context context) {
        super(context, new MoonlightJellyGeoModel());
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(MoonlightJellyEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        if (entity.small()) poseStack.scale(.58F, .58F, .58F);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, FULL_LIGHT);
        if (!entity.isInvisible() && entity.getAlpha() > 0) {
            poseStack.translate(0, .62, 0);
            poseStack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
            var glow = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
            int color = Math.round(90 * entity.getAlpha()) << 24 | (entity.green() ? 0x79eadc : 0xd4afff);
            float radius = .93F;
            if (entity.festival()) radius *= entity.green() ? 2F : entity.small() ? 1F / .58F : 1F;
            glowVertex(glow, poseStack, -radius, -radius, 0, 1, color);
            glowVertex(glow, poseStack, radius, -radius, 1, 1, color);
            glowVertex(glow, poseStack, radius, radius, 1, 0, color);
            glowVertex(glow, poseStack, -radius, radius, 0, 0, color);
        }
        poseStack.popPose();
    }

    private static void glowVertex(VertexConsumer buffer, PoseStack pose, float x, float y, float u, float v, int color) {
        PortVertex.of(buffer).addVertex(pose.last(), x, y, 0).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_LIGHT).setNormal(pose.last(), 0, 0, 1).endVertex();
    }

    @Override
    public int getRenderColor(MoonlightJellyEntity animatable, float partialTick, int packedLight) {
        return (com.stardew.craft.port.PortJava.clamp(Math.round(animatable.getAlpha() * 255), 0, 255) << 24) | 0xFFFFFF;
    }

    @Override
    protected void renderExtras(MoonlightJellyEntity entity, BlockbenchFrame frame, PoseStack stack,
                                MultiBufferSource buffers, float partialTick, int light, int overlay) {
        int alpha = Math.round(entity.getAlpha() * 116);
        if (alpha == 0) return;
        // The body writes depth first, so the luminous skin does not reveal the core through the lid.
        var skin = RenderType.entityTranslucentEmissive(getTextureLocation(entity));
        frame.render(stack, buffers, new BlockbenchFrame.Material() {
            @Override public RenderType type(int bone) { return skin; }
            @Override public int light(int bone) { return FULL_LIGHT; }
        }, overlay, alpha << 24 | 0xCFBADF);
    }

    @Nullable
    @Override
    public RenderType getRenderType(MoonlightJellyEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucentCull(texture);
    }
}
