package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class RainInstruments {
    private static final ModelResourceLocation FLUTE = model("wood_flute");
    private static final ModelResourceLocation HARP = model("mini_harp");

    private RainInstruments() {}

    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft:event/abigail/" + name), "standalone");
    }

    static void flute(NativeNpcPose pose, float yaw, float ground, PoseStack stack, MultiBufferSource buffers, int light) {
        var mouth = pose.boneMatrix("head").transformPosition(new Vector3f(.15f, 25.85f, -4.65f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(mouth.x / 16, (mouth.y + ground) / 16, mouth.z / 16);
        stack.scale(.5f,.5f,.5f);
        stack.translate(1 / 16f,-10 / 16f,-8.5f / 16f);
        draw(FLUTE,stack,buffers,light);
        stack.popPose();
    }

    /** In the event player's model space, +Y is down and north is in front of the chest. */
    public static void harp(PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.translate(-4 / 16f, 10 / 16f, -3 / 16f);
        stack.scale(.5f,-.5f,-.5f);
        draw(HARP,stack,buffers,light);
        stack.popPose();
    }

    private static void draw(ModelResourceLocation id, PoseStack stack, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(id), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }
}
