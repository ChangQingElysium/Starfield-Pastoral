package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.stardew.craft.client.font.StardewFonts;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.gui.specialorder.ClientSpecialOrderBoardData;
import com.stardew.craft.client.specialorder.ClientSpecialOrderUnlockState;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.specialorder.SpecialOrderBoardInstaller;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
public final class SpecialOrderBoardIndicatorRenderer {
    private static final double RENDER_RANGE = 16.0;
    private static final double RENDER_RANGE_SQ = RENDER_RANGE * RENDER_RANGE;
    private static final int EXCLAM_R = 0xFF;
    private static final int EXCLAM_G = 0xE6;
    private static final int EXCLAM_B = 0x55;

    private SpecialOrderBoardIndicatorRenderer() {
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension())) return;
        if (!ClientSpecialOrderUnlockState.isUnlocked()) return;
        renderTicket(event, mc, player, level);
        if (!ClientSpecialOrderBoardData.hasUnclaimedAvailableOrders()) return;

        BlockPos pos = SpecialOrderBoardInstaller.BOARD_POS;
        if (!level.getBlockState(pos).is(ModBlocks.SPECIAL_ORDERS_BOARD.get())) return;

        double dx = pos.getX() + 0.5D - player.getX();
        double dy = pos.getY() + 2.0D - player.getY();
        double dz = pos.getZ() + 0.5D - player.getZ();
        if (dx * dx + dy * dy + dz * dz > RENDER_RANGE_SQ) return;

        PoseStack ps = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();

        long nowMs = System.currentTimeMillis();
        float yOffset = 0.25F * (float) Math.sin(nowMs / 250.0);
        float scalePulse = 1.0F + Math.max(0.0F, (0.25F - yOffset) * 0.5F);

        ps.pushPose();
        ps.translate(pos.getX() + 0.5D - cam.x, pos.getY() + 2.25D + yOffset - cam.y, pos.getZ() + 0.5D - cam.z);
        ps.mulPose(PortCamera.rotation(event.getCamera()));
        float baseScale = 0.025F * scalePulse;
        ps.scale(baseScale, -baseScale, baseScale);
        drawGlyph(StardewFonts.spriteTextColored(), ps, buf, "!", EXCLAM_R, EXCLAM_G, EXCLAM_B);
        ps.popPose();

        buf.endBatch();
    }

    private static void renderTicket(RenderLevelStageEvent event, Minecraft mc, Player player, Level level) {
        if (com.stardew.craft.client.ClientPlayerDataCache.getSpecialOrderPrizeTickets() <= 0) return;
        if (com.stardew.craft.api.v1.internal.festival.StardewFestivalClientSessionCache.all().stream()
                .anyMatch(com.stardew.craft.api.v1.festival.StardewFestivalClientSessionSnapshot::localPlayerParticipating)) return;
        BlockPos pos = SpecialOrderBoardInstaller.TICKET_BOX_POS;
        if (!level.getBlockState(pos).is(ModBlocks.PRIZE_TICKET_BOX.get())
                || player.distanceToSqr(Vec3.atCenterOf(pos)) > RENDER_RANGE_SQ) return;
        PoseStack pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        double bob = Math.sin((level.getGameTime() + event.getPartialTick()) / 5.0) * 0.08;
        pose.pushPose();
        pose.translate(pos.getX() + .5 - camera.x, pos.getY() + 1.6 + bob - camera.y, pos.getZ() + .5 - camera.z);
        pose.mulPose(PortCamera.rotation(event.getCamera()));
        var buffers = mc.renderBuffers().bufferSource();
        var vertices = buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(
                new net.minecraft.resources.ResourceLocation("stardewcraft", "textures/gui/bubble.png")));
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        PortVertex.of(vertices).addVertex(pose.last().pose(), -.3125F, .75F, 0).setColor(-1).setUv(0, 0).setOverlay(overlay).setLight(0xF000F0).setNormal(0, 0, 1).endVertex();
        PortVertex.of(vertices).addVertex(pose.last().pose(), .3125F, .75F, 0).setColor(-1).setUv(1, 0).setOverlay(overlay).setLight(0xF000F0).setNormal(0, 0, 1).endVertex();
        PortVertex.of(vertices).addVertex(pose.last().pose(), .3125F, 0, 0).setColor(-1).setUv(1, 1).setOverlay(overlay).setLight(0xF000F0).setNormal(0, 0, 1).endVertex();
        PortVertex.of(vertices).addVertex(pose.last().pose(), -.3125F, 0, 0).setColor(-1).setUv(0, 1).setOverlay(overlay).setLight(0xF000F0).setNormal(0, 0, 1).endVertex();
        pose.translate(0, .4375, .001);
        pose.scale(.4375F, .4375F, .001F);
        BubbleItemRenderer.render(new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.PRIZE_TICKET.get()),
                0xF000F0, pose, buffers, level);
        pose.popPose();
        mc.renderBuffers().bufferSource().endBatch();
    }

    private static void drawGlyph(Font font, PoseStack ps, MultiBufferSource buf,
                                  String glyph, int r, int g, int b) {
        Component text = Component.literal(glyph);
        float x = -font.width(text) / 2.0F;
        float y = -font.lineHeight / 2.0F;
        int color = (0xFF << 24) | (r << 16) | (g << 8) | b;
        font.drawInBatch(text, x, y, color, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
    }
}
