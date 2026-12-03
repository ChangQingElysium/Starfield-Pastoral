package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.FairWheelBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

public final class FairWheelPointerRenderer implements BlockEntityRenderer<FairWheelBlockEntity> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<FairWheelBlockEntity> {
    private static final ModelResourceLocation POINTER = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:decor/festival/fair_wheel_pointer"), "standalone");
    @Override public void render(FairWheelBlockEntity wheel, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (wheel.getLevel() == null) return;
        var mc = Minecraft.getInstance();
        var facing = wheel.getBlockState().getValue(MapDecorStaticBlock.FACING);
        pose.pushPose();
        pose.translate(.5, 20.8 / 16, .5);
        pose.mulPose(Axis.YP.rotationDegrees(270 - facing.toYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(22.5F));
        pose.mulPose(Axis.ZP.rotation(wheel.angle(wheel.getLevel().getGameTime() + partial)));
        // WheelSpinGame draws a 15-pixel hub-to-tip arrow on a 31-pixel radius.
        // The authored dial radius is 16 model units and the pointer extends 14.2.
        float pointerScale = (15f / 31f) * (16f / 14.2f);
        pose.scale(pointerScale, pointerScale, 1f);
        pose.translate(-.5, -.5, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(POINTER), 1, 1, 1, light, overlay);
        pose.popPose();
    }
    @Override public AABB getRenderBoundingBox(FairWheelBlockEntity wheel) { return new AABB(wheel.getBlockPos()).inflate(2); }
}
