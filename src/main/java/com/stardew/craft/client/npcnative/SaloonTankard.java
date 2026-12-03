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

/** The grip is on the handle of the same mug that Gus serves at the saloon counter. */
public final class SaloonTankard {
    private static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "event/clint/beer"));

    private static final ModelResourceLocation WINE_CUP = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "event/elliott/wine_cup"));

    private SaloonTankard() {}

    static void renderElliott(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                              MultiBufferSource buffers, int light) {
        var palm = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.4f, 12.6f, -1.3f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        var pitch = pose.boneMatrix("saloon_mug_pitch").transformDirection(new Vector3f(0, 1, 0));
        renderAtHandle(stack, buffers, light, (float) -Math.toDegrees(Math.atan2(pitch.z, pitch.y)), false);
        stack.popPose();
    }

    static void renderLewis(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                            MultiBufferSource buffers, int light) {
        var forearm = pose.boneMatrix("forearm_right");
        var palm = forearm.transformPosition(new Vector3f(-5.4f, 10.8f, -1));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(forearm.getNormalizedRotation(new org.joml.Quaternionf()));
        // With the elbow bent at rest the tankard stands upright in his grip.
        renderAtHandle(stack, buffers, light, -96, false);
        stack.popPose();
    }

    public static void renderAtHandle(PoseStack stack, MultiBufferSource buffers, int light, float tilt, boolean wine) {
        renderAtHandle(stack, buffers, light, tilt, wine, wine ? 0x9e2e66 : 0xffffff);
    }

    public static void renderAtHandle(PoseStack stack, MultiBufferSource buffers, int light, float tilt,
                                      boolean cup, int liquidColor) {
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.mulPose(Axis.XP.rotationDegrees(tilt));
        stack.scale(.78f, .78f, .78f);
        if (cup) stack.translate(-6.54 / 16, -2.55 / 16, -8.15 / 16);
        else stack.translate(-4.7 / 16, -2.7 / 16, -8.0 / 16);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(cup ? WINE_CUP : MODEL),
                (liquidColor >> 16 & 255) / 255f, (liquidColor >> 8 & 255) / 255f, (liquidColor & 255) / 255f, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
