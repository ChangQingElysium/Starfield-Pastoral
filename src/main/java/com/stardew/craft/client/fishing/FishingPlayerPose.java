package com.stardew.craft.client.fishing;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Aim the actual Minecraft arm from its shoulder to the grip. Armor copies these same parts. */
public final class FishingPlayerPose {
    private FishingPlayerPose() {}

    public static void apply(PlayerModel<?> model, FishingPresentationClient.State state, boolean mirrored, boolean slim) {
        var pose = state.pose;
        int torso = pose.index("torso");
        var top = pose.skin[torso].transformPosition(new Vector3f(0,24,0));
        var angles = pose.world[torso].getEulerAnglesZYX(new Vector3f());
        int xSign = mirrored ? 1 : -1;
        float crouch = crouchOffset(model);
        model.body.setPos(xSign*top.x, 24-top.y+crouch, top.z);
        model.body.xRot=-angles.x;
        model.body.yRot=xSign*angles.y;
        model.body.zRot=-xSign*angles.z;
        model.jacket.copyFrom(model.body);
        model.head.setPos(model.body.x, model.body.y, model.body.z);
        model.hat.copyFrom(model.head);

        arm(mirrored ? model.leftArm : model.rightArm, FishingStroke.socket(pose,true),
                pose.anchor("rod_anchor_main_grip"), xSign, slim, true, crouch);
        var support = mirrored ? model.rightArm : model.leftArm;
        if (state.supportWeight > 0) {
            float idlePitch=support.xRot, idleRoll=support.zRot;
            arm(support, FishingStroke.socket(pose,false), state.supportPalm, xSign, slim, false, crouch);
            support.xRot=Mth.lerp(state.supportWeight,idlePitch,support.xRot);
            support.zRot=Mth.lerp(state.supportWeight,idleRoll,support.zRot);
        }
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }

    static float crouchOffset(PlayerModel<?> model) { return model.crouching ? 3.2f : 0; }

    static void arm(ModelPart arm, Vector3f socket, Vector3f palm, int xSign, boolean slim, boolean main, float crouch) {
        var dir = new Vector3f(palm).sub(socket).mul(xSign,-1,1).normalize();
        arm.xRot = (float)Math.asin(Mth.clamp(dir.z,-1,1));
        arm.yRot = 0;
        arm.zRot = (float)Math.atan2(-dir.x,dir.y);
        float inset = (slim ? .5f : 1f) * xSign * (main ? 1 : -1);
        arm.setPos(xSign*socket.x - Mth.cos(arm.zRot)*inset, 24-socket.y+crouch-Mth.sin(arm.zRot)*inset, socket.z);
    }
}
