package com.stardew.craft.client.render;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.block.building.HutchSlimeBallBlock;
import com.stardew.craft.blockentity.HutchSlimeBallEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.model.data.ModelData;

public final class HutchSlimeBallRenderer implements BlockEntityRenderer<HutchSlimeBallEntity>, IBlockEntityRendererExtension<HutchSlimeBallEntity> {
    public HutchSlimeBallRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public AABB getRenderBoundingBox(HutchSlimeBallEntity ball) {
        return new AABB(ball.getBlockPos()).expandTowards(0, 7.0/16, 0);
    }

    @Override public void render(HutchSlimeBallEntity ball, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (ball.getLevel() == null) return;
        int frame = (int) (ball.getLevel().getGameTime() / 2 % 6);
        var state = ball.getBlockState().setValue(HutchSlimeBallBlock.FRAME, frame);
        var blocks = Minecraft.getInstance().getBlockRenderer();
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                state, blocks.getBlockModel(state), 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.solid());
    }
}
