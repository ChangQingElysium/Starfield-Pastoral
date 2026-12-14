package com.stardew.craft.forest;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.ClientPlayerDataCache;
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
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class RaccoonStumpMarker {
    private static final ResourceLocation MARK = new ResourceLocation("stardewcraft:textures/forest/stump_hint.png");
    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (!(mc.level instanceof RaccoonStumpViewPayload.ClientView view)
                || view.stardewcraft$currentStump() != RaccoonStumpLayout.FALLEN
                || ClientPlayerDataCache.hasMailFlag("checkedRaccoonStump")) return;
        var camera = event.getCamera().getPosition();
        if (camera.distanceToSqr(ForestRaccoon.FATHER) > 48 * 48) return;
        var pose = event.getPoseStack();
        double y = 66 + .07 * Math.sin((mc.level.getGameTime() % 6000
                + event.getPartialTick()) / 5);
        pose.pushPose();
        pose.translate(-126.01 - camera.x, y - camera.y, 14.45 - camera.z);
        pose.mulPose(PortCamera.rotation(event.getCamera()));
        var buffer = mc.renderBuffers().bufferSource().getBuffer(RenderType.entityTranslucent(MARK));
        var matrix = pose.last().pose();
        vertex(buffer, matrix, -.5f, 0, 0, 1);
        vertex(buffer, matrix, .5f, 0, 1, 1);
        vertex(buffer, matrix, .5f, 1.2f, 1, 0);
        vertex(buffer, matrix, -.5f, 1.2f, 0, 0);
        pose.popPose();
    }
    private static void vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y, float u, float v) {
        PortVertex.of(buffer).addVertex(matrix, x, y, 0).setColor(255, 255, 255, 192).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1).endVertex();
    }
}
