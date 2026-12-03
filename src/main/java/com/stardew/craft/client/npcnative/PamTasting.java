package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Pam's uncapped delivery bottle follows her grip through the four glugs in Trailer/963313. */
final class PamTasting {
    private static final ModelResourceLocation BOTTLE = new ModelResourceLocation(
            new ResourceLocation("stardewcraft", "event/pam/open_juice_bottle"), "standalone");

    static void render(EventActorEntity pam, NativeNpcPose pose, float yaw, float ground, double seconds,
                       PoseStack stack, MultiBufferSource buffers, int light) {
        String clip = pam.getCustomAnimationName();
        if (!clip.startsWith("juice_") || clip.equals("juice_glare") || (clip.equals("juice_fold") && seconds > .19)) return;
        var palm = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(6.05f, 10.7f, -2.9f));
        var lip = pose.boneMatrix("head").transformPosition(new Vector3f(.1f, 21.7f, -4.2f));
        if (clip.equals("juice_spit") && seconds < .20) {
            long tick = pam.level().getGameTime();
            var state = pam.getPersistentData();
            if (state.getLong("pamJuiceSpitTick") != tick) {
                state.putLong("pamJuiceSpitTick", tick);
                float angle = (float)Math.toRadians(180 - yaw);
                Vector3f at = new Vector3f(lip).rotateY(angle).div(16);
                for (int i = 0; i < 3; i++) {
                    var random = pam.getRandom();
                    var jet = new Vector3f(-.09f - random.nextFloat() * .05f, 0,
                            -.07f - random.nextFloat() * .06f).rotateY(angle);
                    pam.level().addParticle(ParticleTypes.SPLASH, pam.getX() + at.x,
                            pam.getY() + at.y + ground / 16, pam.getZ() + at.z, jet.x, 0, jet.z);
                }
            }
        }
        float lift = switch (clip) {
            case "juice_raise" -> (float)com.stardew.craft.port.PortJava.clamp(seconds / .44, 0, 1);
            case "juice_drink" -> 1;
            case "juice_lower" -> 1 - (float)com.stardew.craft.port.PortJava.clamp(seconds / .48, 0, 1);
            default -> 0;
        };
        lift = lift * lift * (3 - 2 * lift);
        var up = new Vector3f(0, 1, 0);
        var axis = new Vector3f(up).lerp(lip.sub(palm).normalize(), lift).normalize();
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(new Quaternionf().rotationTo(up, axis));
        stack.scale(.61f, .61f, .61f);
        stack.translate(-.5, -2.44 / 16, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(BOTTLE), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
