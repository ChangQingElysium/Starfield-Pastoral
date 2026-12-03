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

final class AbigailSword {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/abigail/grave_sword"), "standalone");

    static void render(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var forearm = pose.boneMatrix("forearm_right");
        var palm = forearm.transformPosition(new Vector3f(-5.5f, 12.25f, -1.65f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(forearm.getNormalizedRotation(new Quaternionf()));
        // Model-space +Z runs from the pommel through the blade. Its centre grip is (8,1.2,1).
        stack.mulPose(Axis.XP.rotationDegrees(-68));
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.scale(.83f, .83f, .83f);
        stack.translate(-.5, -1.2 / 16, -1.0 / 16);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(MODEL), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
