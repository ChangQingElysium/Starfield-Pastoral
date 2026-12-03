package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class ShaneCamcorder {
    private static final ModelResourceLocation CAMERA = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "event/shane/camcorder"));

    private ShaneCamcorder() {}

    public static void render(NativeNpcPose pose, float yaw, float ground, PoseStack stack, MultiBufferSource buffers, int light) {
        var grip = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-6, 12.7f, -.6f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(grip.x / 16, (grip.y + ground) / 16, grip.z / 16);
        stack.scale(.82f, .82f, .82f);
        stack.translate(-7.5 / 16, -3.7 / 16, -9.0 / 16);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(CAMERA), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
