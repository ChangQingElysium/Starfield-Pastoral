package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Willy cups the bowl in the raised palm. The ember and the puff use the same attachment. */
final class WillyPipe {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:event/willy/pipe"), "standalone");
    private long lastPuff = Long.MIN_VALUE;

    void render(EventActorEntity actor, NativeNpcPose pose, float yaw, float ground,
                PoseStack stack, MultiBufferSource buffers, int light) {
        String clip = actor.getCustomAnimationName();
        if (actor.isInvisible() || !("pipe_smoke".equals(clip) || "pipe_lower".equals(clip) || "pipe_raise".equals(clip))) return;
        var palm = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.45f, 12.4f, -1.4f));
        var pipe = new Matrix4f().rotateY((float)Math.toRadians(180 - yaw))
                .translate(palm.x / 16, (palm.y + ground + 1.1f) / 16, palm.z / 16)
                .rotateY((float)Math.toRadians(112)).scale(.45f)
                .translate(-13f / 16, -7f / 16, -8f / 16);
        var mc = Minecraft.getInstance();
        stack.pushPose();
        com.stardew.craft.port.PortVertex.mulPose(stack, pipe);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(MODEL), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
        long tick = actor.level().getGameTime();
        if ("pipe_smoke".equals(clip) && tick % 10 == 0 && tick != lastPuff) {
            lastPuff = tick;
            var rim = pipe.transformPosition(new Vector3f(13f / 16, 12.5f / 16, 8f / 16));
            actor.level().addParticle(ParticleTypes.SMOKE,
                    actor.getX() + rim.x, actor.getY() + rim.y, actor.getZ() + rim.z, 0, .012, 0);
        }
    }
}
