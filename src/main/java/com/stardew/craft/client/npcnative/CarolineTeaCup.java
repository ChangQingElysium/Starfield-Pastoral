package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** The existing porcelain cup rests on the palm; its rim tilts only on reaching the face. */
final class CarolineTeaCup {
    private CarolineTeaCup() {}

    static void render(ItemStack cup, NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var palm = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.38f, 12.28f, -.27f));
        float tilt = Mth.clamp((palm.y - 22.8f) / 2.3f, 0f, 1f);
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground + .65f) / 16, (palm.z - .8f) / 16);
        stack.mulPose(Axis.XP.rotationDegrees(18 * tilt));
        stack.scale(.65f, .65f, .65f);
        stack.translate(-9f / 16, -5f / 16, -8f / 16);
        var model = mc.getItemRenderer().getModel(cup, mc.level, null, 0);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, model, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
