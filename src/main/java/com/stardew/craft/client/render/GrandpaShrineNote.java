package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
/** The loose 11 × 8 note in Farm.draw lies on the sloping stone beside the middle ridge. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GrandpaShrineNote {
    private static final RenderType PAPER = RenderType.entityCutoutNoCull(
            new ResourceLocation(StardewCraft.MODID, "textures/gui/cursors.png"));

    private GrandpaShrineNote() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var main = ClientPlayerDataCache.unreadShrineNote();
        var mc = Minecraft.getInstance();
        var camera = event.getCamera().getPosition();
        if (main == null || mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || !main.closerToCenterThan(camera, 24) || !mc.level.hasChunkAt(main)) return;
        var state = mc.level.getBlockState(main);
        if (!state.is(ModBlocks.SHRINE.get()) || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return;
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(main.getX() + .5 - camera.x, main.getY() - camera.y, main.getZ() + .5 - camera.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.getValue(MapDecorStaticBlock.FACING).toYRot()));
        pose.scale(1F / 16, 1F / 16, 1F / 16);
        pose.translate(-1, 15, -.5);
        pose.mulPose(Axis.ZP.rotationDegrees(22.5F));
        var matrix = pose.last().pose();
        var buffers = mc.renderBuffers().bufferSource();
        var vertices = buffers.getBuffer(PAPER);
        int light = LevelRenderer.getLightColor(mc.level, main.above());
        corner(vertices, matrix, -11.5F, -4, 575, 1972, light);
        corner(vertices, matrix, -11.5F, 4, 575, 1980, light);
        corner(vertices, matrix, -.5F, 4, 586, 1980, light);
        corner(vertices, matrix, -.5F, -4, 586, 1972, light);
        pose.popPose();
        buffers.endBatch(PAPER);
    }

    private static void corner(VertexConsumer vertices, Matrix4f pose, float x, float z, int u, int v, int light) {
        PortVertex.of(vertices).addVertex(pose, x, .04F, z).setColor(-1).setUv(u / 704F, v / 2256F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-.383F, .924F, 0).endVertex();
    }
}
