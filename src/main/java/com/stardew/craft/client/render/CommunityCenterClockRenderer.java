package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.StardewClientTimeState;
import com.stardew.craft.communitycenter.block.CommunityCenterClockBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public final class CommunityCenterClockRenderer implements LargeDecorBlockEntityRenderer<CommunityCenterClockBlock.Movement> {
    private static final ModelResourceLocation HOUR = hand("hour");
    private static final ModelResourceLocation MINUTE = hand("minute");

    public CommunityCenterClockRenderer(BlockEntityRendererProvider.Context context) {}

    private static ModelResourceLocation hand(String name) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft:block/community_center/clock/" + name), "standalone");
    }

    @Override public AABB getRenderBoundingBox(CommunityCenterClockBlock.Movement clock) {
        return new AABB(clock.getBlockPos()).inflate(1);
    }

    @Override public void render(CommunityCenterClockBlock.Movement clock, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = Minecraft.getInstance().level;
        if (level == null || level != clock.getLevel()) return;
        double dayTime = StardewClientTimeState.clockDayTime(level, partialTick);
        double minutes = (dayTime % 24000) * 0.06 + 360.0;
        var face = clock.getBlockState().getValue(CommunityCenterClockBlock.FACING);
        pose.pushPose();
        pose.translate(.5, .5, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - face.toYRot()));
        draw(HOUR, (float) (minutes % 720 * .5), pose, buffers, light, overlay);
        draw(MINUTE, (float) (minutes % 60 * 6), pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void draw(ModelResourceLocation hand, float angle, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        var mc = Minecraft.getInstance();
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-.5, -.5, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(hand), 1, 1, 1, light, overlay);
        pose.popPose();
    }
}
