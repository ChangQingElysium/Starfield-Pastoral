package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

/** The left hand holds the fingerboard steady while the right hand plays across the soundhole. */
final class SamAcousticGuitar {
    private static final ModelResourceLocation GUITAR = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/sam/acoustic_guitar"), "standalone");

    static void render(NativeNpcPose pose, float yaw, NativeNpcModel model, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        // Rest the instrument against the jacket; the animated arms approach its two surfaces.
        stack.pushPose();
        NativeNpcPoseRenderer.applyModelTransform(stack, model, yaw);
        com.stardew.craft.port.PortVertex.mulPose(stack, pose.boneMatrix("body"));
        stack.translate(-3.4, 22.75, -5.73);
        stack.mulPose(Axis.ZP.rotationDegrees(45.35F));
        stack.mulPose(Axis.YP.rotationDegrees(-35.26F));
        stack.scale(14.4F, 14.4F, 14.4F);
        stack.translate(-8.0 / 16, -15.0 / 16, -8.25 / 16);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(GUITAR), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
