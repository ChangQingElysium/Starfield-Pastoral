package com.stardew.craft.client.model;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Keep the wear layer on the final posed surface, including the project's elbow and knee hinges. */
public final class PlayerSkinLayers {
    private PlayerSkinLayers() {}

    public static void follow(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        followLimb(model.leftArm, model.leftSleeve);
        followLimb(model.rightArm, model.rightSleeve);
        followLimb(model.leftLeg, model.leftPants);
        followLimb(model.rightLeg, model.rightPants);
    }

    private static void followLimb(ModelPart limb, ModelPart wear) {
        wear.copyFrom(limb);
        if (limb.hasChild("bend") && wear.hasChild("bend")) {
            wear.getChild("bend").copyFrom(limb.getChild("bend"));
        }
    }

    public static void visibility(PlayerModel<?> model, AbstractClientPlayer source) {
        model.hat.visible = shown(source, PlayerModelPart.HAT);
        model.jacket.visible = shown(source, PlayerModelPart.JACKET);
        model.leftSleeve.visible = shown(source, PlayerModelPart.LEFT_SLEEVE);
        model.rightSleeve.visible = shown(source, PlayerModelPart.RIGHT_SLEEVE);
        model.leftPants.visible = shown(source, PlayerModelPart.LEFT_PANTS_LEG);
        model.rightPants.visible = shown(source, PlayerModelPart.RIGHT_PANTS_LEG);
    }

    private static boolean shown(AbstractClientPlayer source, PlayerModelPart part) {
        return source == null || source.isModelPartShown(part);
    }
}
