package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.mastery.PrismaticButterflyEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
public class PrismaticButterflyRenderer extends EntityRenderer<PrismaticButterflyEntity> {
    private static final ResourceLocation CURSORS = new ResourceLocation(
        StardewCraft.MODID,
        "textures/gui/cursors_1_6.png"
    );
    private static final int CURSORS_SIZE = 512;

    public PrismaticButterflyRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(@SuppressWarnings("null") PrismaticButterflyEntity entity) {
        return entity.isVisualOnly() ? ButterflyModels.colour(entity.isPowderVisual() ? 169 : entity.getBaseFrame()) : ButterflyModels.PEARL;
    }

    @SuppressWarnings("null")
    @Override
    public void render(PrismaticButterflyEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (!entity.isVisualOnly() && (mc.player == null || !entity.isOwnedBy(mc.player.getUUID()))) {
            return;
        }

        boolean prism = !entity.isVisualOnly();
        float time = entity.tickCount + partialTick;
        float size = entity.isCapturing() ? .76f : prism ? .83f : .69f;
        int colour = prism ? 0xFF000000 | Mth.hsvToRgb((time % 140) / 140,.65f,1) : 0xFFFFFFFF;
        int variation = entity.getBaseFrame();
        if (entity.isPowderVisual()) {
            float life = Mth.clamp(time / entity.visualLifetimeTicks(),0,1);
            size = .35f + life * .1f;
            variation = 169;
            colour = (Math.round(191*(1-life))<<24) | 0xFFFFFF;
        }
        if (entity.getBurstTicks() <= 0) {
            ButterflyModels.draw(poseStack,buffer,prism || entity.isPowderVisual() ? 0xF000F0 : packedLight,
                    OverlayTexture.NO_OVERLAY,prism,variation,entity.isCapturing(),
                    Mth.rotLerp(partialTick,entity.yRotO,entity.getYRot()),size,(time+entity.getId()%13)/20,colour);
        }
        if (prism) {
            poseStack.pushPose();
            poseStack.mulPose(PortCamera.cameraOrientation(mc.getEntityRenderDispatcher()));
            renderSparkles(entity,partialTick,poseStack,buffer);
            poseStack.popPose();
        }
        super.render(entity,entityYaw,partialTick,poseStack,buffer,packedLight);
    }

    private static void renderSparkles(PrismaticButterflyEntity entity, float partialTick, PoseStack poseStack, MultiBufferSource buffer) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(CURSORS));
        float u0 = 144.0f / CURSORS_SIZE;
        float v0 = 249.0f / CURSORS_SIZE;
        float u1 = 151.0f / CURSORS_SIZE;
        float v1 = 256.0f / CURSORS_SIZE;
        int count = entity.getBurstTicks() > 0 ? 16 : (entity.isCapturing() ? 8 : (entity.isVisualOnly() ? 0 : 3));
        for (int i = 0; i < count; i++) {
            float age = entity.tickCount + partialTick + i * 9.0f;
            float life = (age % 16.0f) / 16.0f;
            if (life > 0.68f && !entity.isCapturing() && entity.getBurstTicks() <= 0) {
                continue;
            }
            float angle = entity.getId() * 0.73f + i * 2.11f + age * 0.08f;
            float radius = entity.getBurstTicks() > 0 ? 0.95f : (entity.isCapturing() ? 0.52f + 0.25f * Mth.sin(age * 0.23f) : 0.42f);
            float x = Mth.cos(angle) * radius;
            float y = Mth.sin(angle * 1.37f) * radius * 0.8f;
            float size = entity.getBurstTicks() > 0 ? 0.38f : (entity.isCapturing() ? 0.34f : 0.28f);
            int alpha = entity.isCapturing() || entity.getBurstTicks() > 0 ? 255 : (int) (255.0f * (1.0f - life));

            poseStack.pushPose();
            poseStack.translate(x, y, -0.015f - i * 0.001f);
            Matrix4f pose = poseStack.last().pose();
            quad(consumer, pose, -size / 2.0f, -size / 2.0f, size / 2.0f, size / 2.0f,
                u0, v0, u1, v1, 255, 255, 255, alpha);
            poseStack.popPose();
        }
    }

    private static void quad(VertexConsumer consumer, Matrix4f pose, float x0, float y0, float x1, float y1,
                             float u0, float v0, float u1, float v1,
                             int red, int green, int blue, int alpha) {
        vertex(consumer, pose, x0, y1, u0, v0, red, green, blue, alpha);
        vertex(consumer, pose, x1, y1, u1, v0, red, green, blue, alpha);
        vertex(consumer, pose, x1, y0, u1, v1, red, green, blue, alpha);
        vertex(consumer, pose, x0, y0, u0, v1, red, green, blue, alpha);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, float x, float y, float u, float v,
                               int red, int green, int blue, int alpha) {
        PortVertex.of(consumer).addVertex(pose, x, y, 0.0f)
            .setColor(red, green, blue, alpha)
            .setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0xF000F0)
            .setNormal(0.0f, 1.0f, 0.0f).endVertex();
    }
}
