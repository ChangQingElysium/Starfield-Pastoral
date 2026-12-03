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
import org.joml.Vector3f;

/** The grip stays in Sebastian's palm as the telescoping shaft swings out and the gores open. */
final class SebastianRainUmbrella {
    private static final ModelResourceLocation STEM = part("stem");
    private static final ModelResourceLocation RED = part("red");
    private static final ModelResourceLocation CORAL = part("coral");
    private static final ModelResourceLocation RIB = part("rib");

    private static ModelResourceLocation part(String name) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft", "cutscene/rain_umbrella_" + name), "standalone");
    }

    static void render(EventActorEntity actor, NativeNpcPose pose, float yaw, float ground, double seconds,
                       PoseStack stack, MultiBufferSource buffers, int light) {
        boolean opening = actor.getCustomAnimationName().equals("rain_open");
        float lift = opening ? ease((seconds - .12) / .75) : 1;
        float spread = opening ? ease((seconds - .33) / .37) : 1;
        float tilt = -158 + 167 * lift;
        var palm = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-4.15f, 12.15f, -1.65f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (palm.y + ground) / 16, palm.z / 16);
        stack.mulPose(Axis.ZP.rotationDegrees(6 * lift));
        stack.mulPose(Axis.XP.rotationDegrees(tilt));
        stack.scale(1, .43f + .57f * lift, 1);
        stack.translate(-.5, -4.6 / 16, -.5);
        draw(STEM, stack, buffers, light);
        stack.translate(.5, 30.5 / 16, .5);
        for (int gore = 0; gore < 8; gore++) {
            drawSection(gore % 2 == 0 ? RED : CORAL, gore * 45, spread, stack, buffers, light);
            drawSection(RIB, gore * 45 + 22.5f, spread, stack, buffers, light);
        }
        stack.popPose();
        if (spread == 1 && lift == 1) rainDrip(actor, yaw, ground, palm);
    }

    private static void drawSection(ModelResourceLocation model, float azimuth, float spread, PoseStack stack,
                                    MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(azimuth));
        stack.scale(.16f + .84f * spread, 1, .16f + .84f * spread);
        stack.translate(-.5, -30.5 / 16, -.5);
        draw(model, stack, buffers, light);
        stack.popPose();
    }

    private static void draw(ModelResourceLocation model, PoseStack stack, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(model), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }

    private static float ease(double t) {
        float u = (float) com.stardew.craft.port.PortJava.clamp(t, 0, 1);
        return u * u * (3 - 2 * u);
    }

    private static void rainDrip(EventActorEntity actor, float yaw, float ground, Vector3f palm) {
        long tick = actor.level().getGameTime();
        if (tick % 3 != 0 || actor.getPersistentData().getLong("umbrellaDripTick") == tick) return;
        actor.getPersistentData().putLong("umbrellaDripTick", tick);
        double angle = ((tick / 3 * 5) % 8) * Math.PI / 4 + Math.PI / 8;
        var edge = new Vector3f((float)Math.sin(angle) * 13, 16.4f, (float)Math.cos(angle) * 13)
                .rotateX((float)Math.toRadians(9)).rotateZ((float)Math.toRadians(6)).add(palm)
                .rotateY((float)Math.toRadians(180 - yaw)).div(16);
        actor.level().addParticle(ParticleTypes.FALLING_WATER, actor.getX() + edge.x,
                actor.getY() + ground / 16 + edge.y, actor.getZ() + edge.z, 0, 0, 0);
    }
}
