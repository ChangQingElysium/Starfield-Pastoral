package com.stardew.craft.client.render;

import com.stardew.craft.blockentity.FairStrengthTesterBlockEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** Both cameras use the same grip, shoulder and contact point in world space. */
public record FairStrengthSwing(Vec3 shoulder, Vec3 palm, Vec3 forward, Vec3 left,
                                double toolAngle, double gripHeight, float armPitch, float armYaw) {
    static final double SKIN_SCALE = .9375;
    private static final double REACH = 9.5 * SKIN_SCALE;
    // From the grip to the lowest corner of the striking face at contact.
    private static final double FACE_HEIGHT = 22;
    private static final double FACE_OFFSET = 4;

    public static FairStrengthSwing sample(AbstractClientPlayer player, FairStrengthTesterBlockEntity machine, float partial) {
        double yaw = Math.toRadians(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
        Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        boolean leftHand = player.getMainArm() == HumanoidArm.LEFT;
        double shoulderHeight = player.isCrouching() ? (24.016 - 5.2) * SKIN_SCALE - 2 : 22.016 * SKIN_SCALE;
        Vec3 shoulder = player.getPosition(partial).add(left.scale((leftHand ? 5 : -5) * SKIN_SCALE / 16))
                .add(0, shoulderHeight / 16, 0);
        Vec3 target = machine.worldPoint(-2.5, 10, -1);
        double age = machine.swingTick() < 0 ? -1 : player.level().getGameTime() - machine.swingTick() + partial;
        return solve(shoulder, target, left, age);
    }

    static FairStrengthSwing solve(Vec3 shoulder, Vec3 target, Vec3 left, double age) {
        Vec3 offset = target.subtract(shoulder).scale(16);
        Vec3 forward = new Vec3(offset.x, 0, offset.z).normalize();
        // Choke up on the handle when a crouching operator leans over the near edge.
        double gripShift = Mth.clamp(Math.hypot(FACE_HEIGHT, FACE_OFFSET) - REACH - offset.length() + .25, 0, 5);
        double strikingHeight = FACE_HEIGHT - gripShift;
        double headReach = Math.hypot(strikingHeight, FACE_OFFSET);
        double nearest = Math.sqrt(Math.max(0, Math.pow(headReach - REACH, 2) - offset.y * offset.y));
        double farthest = Math.sqrt(Math.max(0, Math.pow(headReach + REACH, 2) - offset.y * offset.y));
        // At the edges of the tread land on the reachable part of the anvil.
        double horizontal = Mth.clamp(offset.horizontalDistance(), nearest, farthest);
        double distance = Math.hypot(horizontal, offset.y);
        double elbow = Math.acos(Mth.clamp((distance * distance + REACH * REACH
                - strikingHeight * strikingHeight - FACE_OFFSET * FACE_OFFSET) / (2 * distance * REACH), -1, 1));
        double armAtContact = Math.atan2(horizontal, offset.y) - elbow;
        double toolAtContact = Math.atan2(horizontal - REACH * Math.sin(armAtContact),
                offset.y - REACH * Math.cos(armAtContact)) - Math.atan2(FACE_OFFSET, strikingHeight);

        double arm = stroke(age, 80, 19, armAtContact);
        double tool = stroke(age, 20, -8, toolAtContact);
        Vec3 direction = forward.scale(Math.sin(arm)).add(0, Math.cos(arm), 0);
        Vec3 palm = shoulder.add(direction.scale(REACH / 16));
        Vec3 back = new Vec3(left.z, 0, -left.x);
        float pitch = (float)-Math.acos(Mth.clamp(-direction.y, -1, 1));
        float twist = (float)Math.atan2(-direction.dot(left), -direction.dot(back));
        return new FairStrengthSwing(shoulder, palm, forward, left, tool, 4 + gripShift, pitch, twist);
    }

    private static double stroke(double age, double readyDegrees, double raisedDegrees, double contact) {
        double ready = Math.toRadians(readyDegrees);
        double raised = Math.toRadians(raisedDegrees);
        if (age < 0) return ready;
        if (age < 5) return blend(ready, raised, age / 5);
        int impact = FairStrengthTesterBlockEntity.SWING_TICKS;
        if (age < impact) {
            double phase = (age - 5) / (impact - 5);
            return Mth.lerp(phase * phase, raised, contact);
        }
        if (age < impact + 4) return blend(contact, contact - Math.toRadians(11), (age - impact) / 4);
        return blend(contact - Math.toRadians(11), ready, (age - impact - 4) / 11);
    }

    private static double blend(double a, double b, double phase) {
        double t = Mth.clamp(phase, 0, 1);
        return Mth.lerp(t * t * (3 - 2 * t), a, b);
    }

    public void poseArm(PlayerModel<?> model, boolean leftHand) {
        var arm = leftHand ? model.leftArm : model.rightArm;
        arm.xRot = armPitch;
        arm.yRot = armYaw;
        arm.zRot = 0;
        (leftHand ? model.leftSleeve : model.rightSleeve).copyFrom(arm);
    }
}
