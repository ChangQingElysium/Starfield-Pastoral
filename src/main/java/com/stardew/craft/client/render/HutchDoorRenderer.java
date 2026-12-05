package com.stardew.craft.client.render;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.blockentity.HutchDoorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.model.data.ModelData;

public final class HutchDoorRenderer implements BlockEntityRenderer<HutchDoorBlockEntity>, IBlockEntityRendererExtension<HutchDoorBlockEntity> {
    public HutchDoorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(HutchDoorBlockEntity entity) {
        return new AABB(entity.getBlockPos()).inflate(1.0 / 16, 0, 1.0 / 16);
    }

    @Override
    public void render(HutchDoorBlockEntity entity, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof DoorBlock)) {
            return;
        }
        float angle = entity.angle(partialTick);
        pose.pushPose();
        if (angle > 0 && angle < 90) {
            Direction facing = state.getValue(DoorBlock.FACING);
            boolean left = state.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT;
            double pivotX = (left ? 1.5 : 14.5) / 16;
            double pivotZ = 14.5 / 16;
            pose.translate(.5, 0, .5);
            pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
            pose.translate(pivotX - .5, 0, pivotZ - .5);
            pose.mulPose(Axis.YP.rotationDegrees(left ? angle : -angle));
            pose.translate(-pivotX, 0, -pivotZ);
            state = state.setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.OPEN, false);
        } else {
            state = state.setValue(DoorBlock.OPEN, angle == 90);
        }
        var blocks = Minecraft.getInstance().getBlockRenderer();
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()),
                state, blocks.getBlockModel(state), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.solid());
        pose.popPose();
    }
}
