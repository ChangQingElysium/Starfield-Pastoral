package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.shop.GuildBoardPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
/** AdventureGuild.draw's two Cursors sprites, anchored just in front of the mounted board. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GuildBoardIndicator {
    private static final RenderType SPRITES = RenderType.entityTranslucent(new ResourceLocation(
            StardewCraft.MODID, "textures/gui/cursors.png"));

    private GuildBoardIndicator() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var board = GuildBoardPlacement.BOARD;
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || !ClientPlayerDataCache.isSynced() || ClientPlayerDataCache.hasMailFlag("checkedMonsterBoard")
                || !board.closerToCenterThan(event.getCamera().getPosition(), 12)
                || !mc.level.getBlockState(board).is(ModBlocks.GUILD_MONSTER_BOARD.get())) return;

        var pose = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        double tick = mc.level.getGameTime() + event.getPartialTick();
        double bob = Math.round(Math.sin(tick / 5.0) * 100) * .000625;
        pose.pushPose();
        pose.translate(board.getX() + .5 - camera.x, board.getY() + 1.95 + bob - camera.y,
                board.getZ() + .5 - camera.z);
        pose.mulPose(PortCamera.rotation(event.getCamera()));
        pose.scale(1F / 32, 1F / 32, 1F / 32);
        var buffers = mc.renderBuffers().bufferSource();
        var vertices = buffers.getBuffer(SPRITES);
        sprite(vertices, pose.last().pose(), 141, 465, 20, 24, -10, 24, 0);
        sprite(vertices, pose.last().pose(), 175, 425, 12, 12, -6, 20, .02F);
        pose.popPose();
        buffers.endBatch(SPRITES);
    }

    private static void sprite(VertexConsumer vertices, Matrix4f pose, int u, int v, int w, int h,
                               int left, int top, float z) {
        corner(vertices, pose, left, top, z, u, v);
        corner(vertices, pose, left, top - h, z, u, v + h);
        corner(vertices, pose, left + w, top - h, z, u + w, v + h);
        corner(vertices, pose, left + w, top, z, u + w, v);
    }

    private static void corner(VertexConsumer vertices, Matrix4f pose, int x, int y, float z, int u, int v) {
        PortVertex.of(vertices).addVertex(pose, x, y, z).setColor(255, 255, 255, 191).setUv(u / 704F, v / 2256F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1).endVertex();
    }
}
