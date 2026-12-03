package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class SolarionCards {
    private static final ModelResourceLocation CARD = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:cutscene/solarion_card"), "standalone");

    static void render(NativeNpcPose pose, float yaw, float ground, boolean sam,
                       PoseStack stack, MultiBufferSource buffers, int light) {
        var arm = pose.boneMatrix("forearm_right");
        var hand = arm.transformPosition(new Vector3f(sam ? -4.3f : -3.85f, 12.15f, -1.2f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(hand.x / 16, (hand.y + ground) / 16, hand.z / 16);
        stack.mulPose(arm.getNormalizedRotation(new Quaternionf()));
        stack.mulPose(Axis.XP.rotationDegrees(-112));
        stack.mulPose(Axis.YP.rotationDegrees(-14));
        stack.translate(-.5, -5.25 / 16, -.5);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(CARD), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
