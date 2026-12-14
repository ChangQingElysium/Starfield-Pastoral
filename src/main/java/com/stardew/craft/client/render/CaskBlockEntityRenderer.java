package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.mojang.math.Axis;
import com.stardew.craft.block.utility.CaskBlock;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.blockentity.CaskBlockEntity;
import net.minecraft.client.Minecraft;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nonnull;

import com.stardew.craft.port.PortVertex;
/**
 * Cask rendering: working animation + ready bubble + product icon.
 */
public class CaskBlockEntityRenderer implements ProductionMachineBlockEntityRenderer<CaskBlockEntity> {
    private static final ResourceLocation BUBBLE_TEX = new ResourceLocation(StardewCraft.MODID, "textures/gui/bubble.png");
    private static final ResourceLocation CURSORS = new ResourceLocation(StardewCraft.MODID, "textures/gui/cursors.png");
    private static final float PX = 1.0f / 32.0f;

    @Override
    public boolean isReadyForBubble(CaskBlockEntity blockEntity) {
        return blockEntity.isReady();
    }

    public CaskBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SuppressWarnings({ "null", "deprecation" })
    @Override
    public void render(@Nonnull CaskBlockEntity be, float partialTick, @Nonnull PoseStack poseStack, @Nonnull MultiBufferSource buffer, int packedLight, int packedOverlay) {
        boolean ready = be.isReady();
        ItemStack product = be.getProduct();

        BlockState state = be.getBlockState();
        Level level = be.getLevel();
        poseStack.pushPose();
        if (level != null && com.stardew.craft.block.utility.UtilityMachineRenderState.rendersDynamicBody(state)) {
            if (be.isWorking()) {
                UtilityWorkingAnimation.applyGroundedWorkingPose(poseStack, level, be.getBlockPos(), partialTick);
            }

            Minecraft mc = Minecraft.getInstance();
            BakedModel model = mc.getBlockRenderer().getBlockModel(state);
            ModelBlockRenderer renderer = mc.getBlockRenderer().getModelRenderer();
            RenderType renderType = ItemBlockRenderTypes.getRenderType(state, false);
            RandomSource rand = RandomSource.create(0L);
            SpatialBlockModelRenderer.render(renderer,
                level,
                model,
                state,
                be.getBlockPos(),
                poseStack,
                buffer.getBuffer(renderType),
                true,
                rand,
                0L,
                packedOverlay
            );
        }
        int quality = QualityHelper.getQuality(product);
        if (!product.isEmpty() && quality >= QualityHelper.SILVER) {
            renderQualityStar(poseStack, buffer, state, quality, packedLight, packedOverlay);
        }
        poseStack.popPose();

        if (!ready || product.isEmpty() || level == null) {
            return;
        }

        float bubbleY = BubbleYHelper.get(state, level, be.getBlockPos());

        poseStack.pushPose();
        poseStack.translate(0.5f, bubbleY, 0.5f);
        poseStack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));

        float w = 20 * PX;
        float h = 24 * PX;
        float x0 = -w / 2.0f;
        float x1 = w / 2.0f;
        float y0 = 0.0f;
        float y1 = h;

        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(BUBBLE_TEX));
        PortVertex.of(vc).addVertex(poseStack.last().pose(), x0, y1, 0.0f).setColor(255, 255, 255, 255).setUv(0.0f, 0.0f).setOverlay(packedOverlay).setLight(packedLight).setNormal(0, 0, 1).endVertex();
        PortVertex.of(vc).addVertex(poseStack.last().pose(), x1, y1, 0.0f).setColor(255, 255, 255, 255).setUv(1.0f, 0.0f).setOverlay(packedOverlay).setLight(packedLight).setNormal(0, 0, 1).endVertex();
        PortVertex.of(vc).addVertex(poseStack.last().pose(), x1, y0, 0.0f).setColor(255, 255, 255, 255).setUv(1.0f, 1.0f).setOverlay(packedOverlay).setLight(packedLight).setNormal(0, 0, 1).endVertex();
        PortVertex.of(vc).addVertex(poseStack.last().pose(), x0, y0, 0.0f).setColor(255, 255, 255, 255).setUv(0.0f, 1.0f).setOverlay(packedOverlay).setLight(packedLight).setNormal(0, 0, 1).endVertex();

        float innerW = 14 * PX;
        float innerH = 14 * PX;
        float iconCenterX = x0 + (3 * PX) + innerW / 2.0f;
        float iconCenterY = y1 - (3 * PX) - innerH / 2.0f;

        poseStack.pushPose();
        poseStack.translate(iconCenterX, iconCenterY, 0.001f);
        float scale = innerW;
        poseStack.scale(scale, scale, 0.001f);

        BubbleItemRenderer.render(product, packedLight, poseStack, buffer, be.getLevel());
        poseStack.popPose();

        BubbleItemCountRenderer.renderCount(poseStack, buffer, packedLight, product, x0 + (3 * PX), y1 - (3 * PX), PX);

        poseStack.popPose();
    }

    private static void renderQualityStar(PoseStack pose, MultiBufferSource buffer, BlockState state,
                                          int quality, int light, int overlay) {
        // Stardew Cask.draw places a four-pixel-wide star on the front staves.
        int spriteX = quality == QualityHelper.SILVER ? 338 : 346;
        int spriteY = quality == QualityHelper.IRIDIUM ? 392 : 400;
        float u = spriteX / 704f, v = spriteY / 2256f;
        float u1 = (spriteX + 8) / 704f, v1 = (spriteY + 8) / 2256f;
        pose.pushPose();
        pose.translate(0.5, 11 / 16.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(CaskBlock.FACING).toYRot()));
        pose.translate(0, 0, -6.52 / 16.0);
        var face = pose.last();
        var vertices = buffer.getBuffer(RenderType.entityCutoutNoCull(CURSORS));
        starVertex(vertices, face, .125f, .125f, u, v, light, overlay);
        starVertex(vertices, face, .125f, -.125f, u, v1, light, overlay);
        starVertex(vertices, face, -.125f, -.125f, u1, v1, light, overlay);
        starVertex(vertices, face, -.125f, .125f, u1, v, light, overlay);
        pose.popPose();
    }

    private static void starVertex(VertexConsumer vertices, PoseStack.Pose face, float x, float y,
                                   float u, float v, int light, int overlay) {
        PortVertex.of(vertices).addVertex(face.pose(), x, y, 0).setColor(-1).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(face, 0, 0, -1).endVertex();
    }
}
