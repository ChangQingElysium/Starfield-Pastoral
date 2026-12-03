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

/** The Zuzu offer visible in Sam's frames 39, 43 and 51. The paper follows both hands. */
final class SamComposerLetter {
    private static final ModelResourceLocation LETTER = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/sam/composer_letter"), "standalone");

    static void render(NativeNpcPose pose, boolean lowered, float yaw, float ground, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.5F,12.8F,-1.35F));
        var left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.5F,12.8F,-1.35F));
        var grip = left.lerp(right,.5F,new Vector3f());
        var across = left.sub(right);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
        stack.translate(grip.x/16,(grip.y+ground)/16,(grip.z-.35)/16);
        stack.mulPose(Axis.YP.rotation((float)-Math.atan2(across.z,across.x)));
        stack.mulPose(Axis.ZP.rotation((float)Math.atan2(across.y,Math.hypot(across.x,across.z))));
        stack.mulPose(Axis.XP.rotationDegrees(lowered ? -38 : 12));
        stack.translate(-.5,-4.4/16,-.5);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(LETTER),1,1,1,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
