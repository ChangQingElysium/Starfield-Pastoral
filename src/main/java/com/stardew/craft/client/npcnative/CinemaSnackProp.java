package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

public final class CinemaSnackProp {
    private CinemaSnackProp() {}

    /** The left arm supports the order. The free hand crosses to the food, then lifts to the mouth. */
    static void taste(NativeNpcPose pose,float age) {
        if (age<0 || age>=30) return;
        double reach=Math.sin(Math.PI*Math.min(age/17,1));
        double bite=Math.sin(Math.PI*com.stardew.craft.port.PortJava.clamp((age-8)/22,0,1));
        if (pose.hasBone("arm_right")) pose.addRotation("arm_right",25*reach+16*bite,0,44*reach+24*bite);
        if (pose.hasBone("forearm_right")) pose.addRotation("forearm_right",52*reach+105*bite,0,0);
        if (pose.hasBone("head")) pose.addRotation("head",7*reach+3*bite,4*reach,0);
    }

    public static void render(EventActorEntity guest, NativeNpcPose pose, NativeNpcModel model,
                              float yaw, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        var snack = guest.cinemaSnack();
        if (pose != null && pose.hasBone("forearm_left")) {
            var arm = model.bones().stream().filter(b -> b.name().equals("forearm_left")).findFirst().orElseThrow();
            var pivot = arm.origin();
            var hand = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(pivot[0], pivot[1]-4, pivot[2]));
            stack.translate(hand.x/16, (hand.y + model.profile().groundOffset())/16, hand.z/16 - .12);
        } else {
            stack.translate(.21, guest.getBbHeight()*.48, -.19);
        }
        // FIXED would apply the inherited block/item-frame transform to the plate.
        stack.scale(.46f,.46f,.46f);
        if (snack.is(ModItems.CINEMA_PIZZA.get())) stack.translate(0,.45,-.17);
        Minecraft.getInstance().getItemRenderer().renderStatic(snack, ItemDisplayContext.NONE, light,
                OverlayTexture.NO_OVERLAY, stack, buffers, guest.level(), 0);
        stack.popPose();
    }
}
