package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ModelEvent;

/** The ends stay on their brackets. Constant cloth length connects the sliding eyes across each pleat. */
public final class MermaidStageCurtain {
    private static final double CLOSED_WIDTH = 10 * Math.cos(Math.PI / 8);
    private static final double GATHERED_WIDTH = 10 * Math.cos(3 * Math.PI / 8);
    private static final ModelResourceLocation TRACK = model("track");
    private static final ModelResourceLocation RUNNER = model("runner");
    private static final ModelResourceLocation[][] DROPS = new ModelResourceLocation[6][2];

    static {
        for (int bay = 0; bay < DROPS.length; bay++) {
            for (int face = 0; face < 2; face++) DROPS[bay][face] = model(bay + "_" + face);
        }
    }

    private MermaidStageCurtain() {}

    private static ModelResourceLocation model(String part) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                StardewCraft.MODID, "festival/night_market/curtain_" + part));
    }

    public static void register(ModelEvent.RegisterAdditional event) {
        event.register(TRACK);
        event.register(RUNNER);
        for (var bay : DROPS) for (var face : bay) event.register(face);
    }

    static void draw(Minecraft mc, PoseStack pose, int light, double songSeconds) {
        // MermaidHouse: open at +0.0004/ms from the downbeat, close at -0.0003/ms from 67.5 s.
        double open = Mth.clamp(Math.min(songSeconds * .4, 1 - (songSeconds - 67.5) * .3), 0, 1);
        double width = Mth.lerp(open, CLOSED_WIDTH, GATHERED_WIDTH);
        double depth = Math.sqrt(100 - width * width);
        float angle = (float) Math.toDegrees(Math.acos(width / 10));
        var buffers = mc.renderBuffers().bufferSource();
        var sheet = Sheets.cutoutBlockSheet();
        var out = buffers.getBuffer(sheet);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        drawPiece(mc, pose, out, TRACK, 0, 0, 0, light);
        for (int side = 0; side < 2; side++) {
            double start = side == 0 ? -6 * CLOSED_WIDTH : 6 * CLOSED_WIDTH - 6 * width;
            for (int bay = 0; bay < 3; bay++) {
                double x = start + 2 * bay * width;
                var parts = DROPS[3 * side + bay];
                drawPiece(mc, pose, out, parts[0], x, 0, angle, light);
                drawPiece(mc, pose, out, parts[1], x + width, -depth, -angle, light);
            }
            for (int hinge = 0; hinge < 4; hinge++) {
                double inset = hinge == 0 ? .65 : hinge == 3 ? -.65 : 0;
                drawPiece(mc, pose, out, RUNNER, start + 2 * hinge * width + inset, 0, 0, light);
            }
        }
        pose.popPose();
        buffers.endBatch(sheet);
    }

    private static void drawPiece(Minecraft mc, PoseStack pose, VertexConsumer out,
                                  ModelResourceLocation name, double x, double z, float angle, int light) {
        pose.pushPose();
        pose.translate(x / 16, 0, z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.scale(4, 4, 4);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), out, null,
                mc.getModelManager().getModel(name), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
