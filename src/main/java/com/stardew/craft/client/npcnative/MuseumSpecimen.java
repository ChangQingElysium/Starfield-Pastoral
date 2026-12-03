package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

final class MuseumSpecimen {
    private MuseumSpecimen() {}

    static void render(EventActorEntity curator, NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.5f, 12.6f, -1f));
        var left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.5f, 12.6f, -1f));
        float tilt = (left.y - right.y) * 9f;
        var center = right.lerp(left, .5f);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(center.x / 16, (center.y + ground + 1.65f) / 16, (center.z - .9f) / 16);
        stack.mulPose(Axis.ZP.rotationDegrees(tilt));
        stack.mulPose(Axis.YP.rotationDegrees(33));
        stack.mulPose(Axis.XP.rotationDegrees(-22));
        stack.scale(.36f, .36f, .36f);
        Minecraft.getInstance().getItemRenderer().renderStatic(curator.getMainHandItem(), ItemDisplayContext.FIXED,
                light, OverlayTexture.NO_OVERLAY, stack, buffers, curator.level(), 0);
        stack.popPose();
    }
}
