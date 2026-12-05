package com.stardew.craft.client.render;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.blockentity.WickedStatueBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.model.data.ModelData;

public final class WickedStatueRenderer implements BlockEntityRenderer<WickedStatueBlockEntity>, IBlockEntityRendererExtension<WickedStatueBlockEntity> {
    public WickedStatueRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public AABB getRenderBoundingBox(WickedStatueBlockEntity statue) {
        return new AABB(statue.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override public void render(WickedStatueBlockEntity statue, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = statue.getLevel();
        if (level == null || !statue.getBlockState().getValue(BlockStateProperties.LIT)) return;
        var blocks = Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        long tick = level.getGameTime();
        if (statue.shaking(tick)) pose.translate((Math.floorMod(tick, 3) - 1) / 64.0, 0, 0);
        for (int y = 0; y < 2; y++) {
            var pos = statue.getBlockPos().above(y);
            var state = level.getBlockState(pos);
            if (!state.is(statue.getBlockState().getBlock())) break;
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                    state, blocks.getBlockModel(state), 1, 1, 1, LevelRenderer.getLightColor(level, pos), overlay,
                    ModelData.EMPTY, RenderType.cutout());
            pose.translate(0, 1, 0);
        }
        pose.popPose();
    }
}
