package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** The two paper handles meet inside the left palm in Demetrius's frames 28 and 29. */
final class TomatoShoppingBag {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/demetrius/tomato_bag"), "standalone");

    private TomatoShoppingBag() {}

    static boolean isCarriedBy(EventActorEntity actor) {
        var event = EventPlayer.get();
        return event.isRunning() && "demetrius_6heart".equals(event.currentEvent().id())
                && event.getActor("demetrius") == actor;
    }

    // This rig's negative-X arm is the sprite's left hand; its exported joint names are mirrored.
    static void hold(NativeNpcPose pose) {
        pose.addRotation("arm_right", 3, 0, -8);
        pose.addRotation("forearm_right", 5, 0, 0);
    }

    static void render(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        var palm = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-6.25f, 13.5f, -.35f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        // The loaded bag hangs vertically while the hand moves with the turn.
        stack.scale(.78f, .78f, .78f);
        stack.translate(-8f / 16, -11.15f / 16, -8f / 16);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(MODEL), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
