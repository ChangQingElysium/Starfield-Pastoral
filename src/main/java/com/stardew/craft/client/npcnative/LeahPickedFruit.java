package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** Draw the same orchard apple from the bough in the palm which just picked it. */
final class LeahPickedFruit {
    private LeahPickedFruit() {}

    static void render(NativeNpcPose pose, float yaw, float ground, PoseStack stack, MultiBufferSource buffers, int light) {
        var palm = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.5f, 12.25f, -1.3f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.scale(.72f, .72f, .72f);
        stack.translate(-.5, -.21, -.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ModBlocks.FORAGE_APPLE.get().defaultBlockState(),
                stack, buffers, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
