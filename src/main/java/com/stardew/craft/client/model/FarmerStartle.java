package com.stardew.craft.client.model;

import net.minecraft.client.model.PlayerModel;

/** Farmer frame 94, shared by scripted stand-ins and the live farmer. */
public final class FarmerStartle {
    private FarmerStartle() {}

    public static void apply(PlayerModel<?> model, float weight) {
        model.head.xRot -= .16F * weight;
        model.leftArm.xRot -= .52F * weight;
        model.rightArm.xRot -= .58F * weight;
        model.leftArm.zRot -= .55F * weight;
        model.rightArm.zRot += .59F * weight;
        model.leftLeg.zRot -= .18F * weight;
        model.rightLeg.zRot += .18F * weight;
    }
}
