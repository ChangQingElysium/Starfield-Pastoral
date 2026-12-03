package com.stardew.craft.client.cutscene;

import com.stardew.craft.client.model.PlayerSkinLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraftforge.client.model.data.ModelData;

/** The shoulder is the hinge for reclining. The quilt stays anchored to the mattress. */
public final class SamBedPose {
    private static final ModelResourceLocation QUILT = new ModelResourceLocation(
            new ResourceLocation("stardewcraft", "event/sam_ten_hearts/occupied_quilt"), "standalone");
    private SamBedPose() {}

    public static void render(EventPlayerActorEntity actor, PlayerModel<EventPlayerActorEntity> model,
                              AbstractClientPlayer source, ResourceLocation skin, float partial, float weight,
                              PoseStack stack, MultiBufferSource buffers, int light) {
        float bedYaw = actor.quiltFacing().toYRot();
        float gaze = Mth.rotLerp(partial, actor.yHeadRotO, actor.getYHeadRot());
        float knee = Mth.sin(weight * Mth.PI);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - bedYaw));
        stack.translate(0, Mth.lerp(weight, 1.406F, .135F), -.23 * weight);
        stack.mulPose(Axis.XP.rotationDegrees(75 * weight));
        stack.scale(-.9375F, -.9375F, .9375F);
        for (var part : java.util.List.of(model.head, model.body, model.leftArm, model.rightArm, model.leftLeg, model.rightLeg))
            part.resetPose();
        model.head.yRot = (float) Math.toRadians(com.stardew.craft.port.PortJava.clamp(Mth.wrapDegrees(gaze - bedYaw), -48, 48)) * weight;
        model.head.xRot = -.12F * knee;
        model.rightLeg.xRot = -.98F * knee;
        model.leftLeg.xRot = -.88F * knee;
        model.rightArm.xRot = -.50F * knee;
        model.leftArm.xRot = -.38F * knee;
        PlayerSkinLayers.follow(model);
        var vertices = buffers.getBuffer(model.renderType(skin));
        model.head.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
        model.body.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
        // Once tucked in, the duvet occludes the extremities even for wide sleeves and outer pants.
        boolean limbsExposed = weight < .82F;
        if (limbsExposed) {
            model.leftArm.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
            model.rightArm.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
            model.leftLeg.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
            model.rightLeg.render(stack, vertices, light, OverlayTexture.NO_OVERLAY);
        }
        if (source == null || source.isModelPartShown(PlayerModelPart.HAT)) model.hat.render(stack,vertices,light,OverlayTexture.NO_OVERLAY);
        if (source == null || source.isModelPartShown(PlayerModelPart.JACKET)) model.jacket.render(stack,vertices,light,OverlayTexture.NO_OVERLAY);
        if (limbsExposed && (source == null || source.isModelPartShown(PlayerModelPart.LEFT_SLEEVE))) model.leftSleeve.render(stack,vertices,light,OverlayTexture.NO_OVERLAY);
        if (limbsExposed && (source == null || source.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE))) model.rightSleeve.render(stack,vertices,light,OverlayTexture.NO_OVERLAY);
        if (limbsExposed && (source == null || source.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG))) model.leftPants.render(stack,vertices,light,OverlayTexture.NO_OVERLAY);
        if (limbsExposed && (source == null || source.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG))) model.rightPants.render(stack,vertices,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();

        var foot = actor.quiltFoot();
        if (foot == null) return;
        var mc = Minecraft.getInstance();
        stack.pushPose();
        stack.translate(foot.getX() + .5 - Mth.lerp(partial, actor.xo, actor.getX()),
                foot.getY() - Mth.lerp(partial, actor.yo, actor.getY()),
                foot.getZ() + .5 - Mth.lerp(partial, actor.zo, actor.getZ()));
        stack.mulPose(Axis.YP.rotationDegrees(180 - bedYaw));
        stack.translate(-.5, .507, -.5);
        stack.scale(1, Math.max(.001F, 1.22F * weight), 1);
        stack.translate(0, -.507, 0);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                actor.level().getBlockState(foot), mc.getModelManager().getModel(QUILT),
                1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        stack.popPose();
    }
}
