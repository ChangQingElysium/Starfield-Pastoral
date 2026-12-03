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

final class MaruWrench {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/maru/wrench"), "standalone");

    static void render(NativeNpcPose pose, float yaw, float ground, float grip, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        if (grip <= 0) return;
        var forearm = pose.boneMatrix("forearm_right");
        var palm = forearm.transformPosition(new Vector3f(-5.3f, 12, -1));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(forearm.getNormalizedRotation(new Quaternionf()));
        stack.mulPose(Axis.XP.rotationDegrees(-29));
        stack.scale(grip, grip, grip);
        stack.translate(-.5, -.5, -10.75 / 16);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(MODEL), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
