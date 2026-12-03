package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

final class QiCavernSerpents {
    // Original sprite top-left tile and milliseconds per frame (Event.qiCave).
    private record Jar(int x, int z, int interval) {}
    private static final Jar[] JARS = {
            new Jar(8, 6, 100), new Jar(5, 7, 90), new Jar(7, 10, 120),
            new Jar(15, 7, 80), new Jar(12, 11, 100), new Jar(16, 10, 105), new Jar(3, 9, 85)
    };
    private static final ModelResourceLocation BASKET = model("basket");
    private static final ModelResourceLocation LOWER = model("lower");
    private static final ModelResourceLocation UPPER = model("upper");

    private static ModelResourceLocation model(String part) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                "stardewcraft", "event/qi_cavern/serpent_" + part));
    }

    static void render(RenderLevelStageEvent event, Minecraft mc, Vec3 origin) {
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var sheet = Sheets.cutoutBlockSheet();
        var vertices = buffers.getBuffer(sheet);
        double millis = 50.0 * (EventPlayer.get().presentationTick()
                + event.getPartialTick().getGameTimeDeltaPartialTick(false));
        for (var jar : JARS) {
            // The 30 px sprite overlaps the tile below. Its upper-left corner is not its footprint.
            var foot = origin.add(jar.x + .5, .07, jar.z + 1.5);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(foot.add(0, .5, 0)));
            stack.pushPose();
            stack.translate(foot.x - camera.x, foot.y - camera.y, foot.z - camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.translate(-.5, 0, -.5);
            draw(mc, stack, vertices, BASKET, light);
            double phase = millis * Math.PI / (4 * jar.interval);
            bend(stack, 7, 6.4f * (float) Math.cos(phase));
            draw(mc, stack, vertices, LOWER, light);
            bend(stack, 17, 6.2f * (float) Math.cos(phase - .35));
            draw(mc, stack, vertices, UPPER, light);
            stack.popPose();
        }
        buffers.endBatch(sheet);
    }

    private static void bend(PoseStack stack, int y, float degrees) {
        stack.rotateAround(Axis.ZP.rotationDegrees(degrees), 8.5f / 16, y / 16f, 8.5f / 16);
    }

    private static void draw(Minecraft mc, PoseStack stack, VertexConsumer vertices,
                             ModelResourceLocation part, int light) {
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), vertices, null,
                mc.getModelManager().getModel(part), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }
}
