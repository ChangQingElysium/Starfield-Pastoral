package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Local -Z points through the beak. Sample either side of the bird to follow its flight tangent. */
record ParrotFlight(Vec3 position, double yaw, double pitch, double bank) {
    static ParrotFlight along(Vec3 before, Vec3 at, Vec3 after, double fallbackYaw) {
        Vec3 direction = after.subtract(before);
        double yaw = heading(direction, fallbackYaw);
        double turn = Mth.wrapDegrees(heading(after.subtract(at), yaw) - heading(at.subtract(before), yaw));
        double pitch = Math.toDegrees(Math.atan2(direction.y, Math.max(.05, direction.horizontalDistance())));
        return new ParrotFlight(at, yaw, Mth.clamp(pitch * .52, -26, 31), Mth.clamp(-turn * 2.1, -27, 27));
    }

    private static double heading(Vec3 v, double fallback) {
        return v.horizontalDistanceSqr() < 1.e-8 ? fallback : Math.toDegrees(Math.atan2(-v.x, -v.z));
    }

    void draw(HutActors.Actor bird, PoseStack stack, MultiBufferSource buffers, int light,
              double wingTime, double contact, float opacity) {
        var wings = ModelAnimation.loop("animation.parrot.fly_fast").withTime(wingTime);
        var pose = bird.playback().sample(wings, wingTime, 0);
        if (contact > 0) {
            // Swing the feet out of the tucked flight pose and compress the breast on contact.
            for (String foot : FEET) {
                pose.blendRotation(foot, 0, 0, 0, contact);
                pose.addPosition(foot, 0, -1.15 * contact, -contact);
            }
            pose.blendRotation("body", 4, 0, 0, contact);
            pose.blendRotation("head", -22, 0, 0, contact);
            pose.blendRotation("tail", -9, 0, 0, contact);
            pose.blendRotation("wing_right", 0, 0, 33, contact * .7);
            pose.blendRotation("wing_left", 0, 0, -33, contact * .7);
        }
        stack.pushPose();
        stack.translate(position.x, position.y, position.z);
        stack.mulPose(Axis.YP.rotationDegrees((float) yaw));
        stack.mulPose(Axis.XP.rotationDegrees((float) (pitch * (1 - contact))));
        stack.mulPose(Axis.ZP.rotationDegrees((float) (bank * (1 - contact))));
        stack.scale(1/16F, 1/16F, 1/16F);
        HutActors.geometry.renderGeometry(stack, buffers, light, bird.model(), pose, opacity);
        stack.popPose();
    }

    private static final String[] FEET = {"foot_right", "foot_left"};
}
