package com.stardew.craft.client.hud;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.manager.SpringForestGoldPot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
/** Forest.draw renders the spring rainbow for the whole day, independent of the pot. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class SpringForestRainbow {
    private static final RenderType RAINBOW = RenderType.entityTranslucent(new ResourceLocation(
            "stardewcraft", "textures/misc/spring_forest_rainbow.png"));

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        var time = StardewTimeHud.getClientTimeCache();
        var camera = event.getCamera().getPosition();
        var bank = SpringForestGoldPot.BANK;
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY || time == null
                || !SpringForestGoldPot.isPotDay(time.getCurrentSeason(), time.getCurrentDay())
                || !bank.closerToCenterThan(camera, 96)) return;
        var stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(bank.getX()-camera.x, bank.getY()-camera.y, bank.getZ()-camera.z);
        var matrix = stack.last().pose();
        var buffer = mc.renderBuffers().bufferSource();
        var vertices = buffer.getBuffer(RAINBOW);
        vertex(vertices, matrix, 0, 1.6F, -.65F, 0, 0);
        vertex(vertices, matrix, 8.5F, 1.6F, -.65F, 1, 0);
        vertex(vertices, matrix, 8.5F, -3.1F, 5.6F, 1, 1);
        vertex(vertices, matrix, 0, -3.1F, 5.6F, 0, 1);
        stack.popPose();
        buffer.endBatch(RAINBOW);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f pose, float x, float y, float z, float u, float v) {
        PortVertex.of(vertices).addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xf000f0).setNormal(0, 1, 0).endVertex();
    }
}
