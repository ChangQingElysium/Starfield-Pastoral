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

/** Uses the same two grips and button panel as the controller beside the bedroom console. */
final class ConsoleController {
    private static final ModelResourceLocation PAD = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/abigail/console_pad"), "standalone");

    static void render(NativeNpcPose pose, float yaw, float ground, PoseStack stack, MultiBufferSource buffers, int light) {
        var left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5, 12, -1.55f));
        var right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5, 12, -1.55f));
        var center = left.lerp(right, .5f);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(center.x / 16, (center.y + ground + .55) / 16, (center.z - .8) / 16);
        stack.mulPose(Axis.XP.rotationDegrees(-14));
        stack.scale(1.15f, 1.15f, 1.15f);
        stack.translate(-2 / 16f, -.5 / 16f, -6.4 / 16f);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(PAD), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
