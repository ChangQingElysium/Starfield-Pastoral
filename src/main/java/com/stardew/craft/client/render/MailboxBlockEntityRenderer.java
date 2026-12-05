package com.stardew.craft.client.render;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.MailboxBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import com.mojang.math.Axis;
import net.minecraft.world.phys.AABB;
import com.stardew.craft.block.utility.MailboxBlock;
import com.stardew.craft.client.ClientPlayerDataCache;

import com.stardew.craft.port.PortVertex;
/**
 * 信箱气泡渲染 — 有邮件时在信箱上方显示星露谷原版气泡和信封。
 * 箱体随区块绘制。送信鸟按收件人单独显示，沿用原来的六帧振翅和眨眼。
 */
@SuppressWarnings("null")
public class MailboxBlockEntityRenderer implements BlockEntityRenderer<MailboxBlockEntity>, IBlockEntityRendererExtension<MailboxBlockEntity> {
    private static final ResourceLocation BUBBLE_TEX = new ResourceLocation(StardewCraft.MODID, "textures/gui/mailbox_bubble.png");
    private static final float PX = 1.0f / 32.0f;
    private static final ModelResourceLocation[] BIRD = {bird(0), bird(1), bird(2)};
    private static final int[] FRAMES = {0, 1, 0, 1, 2, 1};

    private static ModelResourceLocation bird(int pose) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,
                "block/utility/mailbox_bird_" + pose), "standalone");
    }

    @Override
    public AABB getRenderBoundingBox(MailboxBlockEntity box) {
        return new AABB(box.getBlockPos()).expandTowards(0, 2, 0).inflate(.25);
    }

    public MailboxBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MailboxBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (be.getLevel() == null) return;
        var state = be.getBlockState();
        boolean hasMail = state.getValue(MailboxBlock.SHARED_ISLAND)
                ? ClientPlayerDataCache.hasMailAtFarm(be.getOwnerUUID())
                : state.getValue(MailboxBlock.HAS_MAIL);
        if (!hasMail) return;

        // Pick one complete pose. Alternating transparent atlas sprites can lose
        // the wings or head when a renderer skips updates for an invisible sprite.
        int frame = Math.floorMod(be.getLevel().getGameTime() / 5, FRAMES.length);
        var mc = Minecraft.getInstance();
        poseStack.pushPose();
        poseStack.translate(.5, 0, .5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(MailboxBlock.FACING).toYRot()));
        poseStack.translate(-.5, 0, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(),
                buffer.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), state,
                mc.getModelManager().getModel(BIRD[FRAMES[frame]]), 1, 1, 1, packedLight, packedOverlay);
        poseStack.popPose();

        float bubbleY = 2.0F;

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

        poseStack.popPose();
    }
}
