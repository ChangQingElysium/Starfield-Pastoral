package com.stardew.craft.client.render;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.block.utility.SlimeIncubatorBlock;
import com.stardew.craft.blockentity.SlimeIncubatorBlockEntity;
import com.stardew.craft.blockentity.TimedProductionBlockEntity;
import com.stardew.craft.client.hud.StardewTimeHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.model.data.ModelData;

public final class SlimeIncubatorRenderer implements BlockEntityRenderer<SlimeIncubatorBlockEntity>, IBlockEntityRendererExtension<SlimeIncubatorBlockEntity> {
    public SlimeIncubatorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public AABB getRenderBoundingBox(SlimeIncubatorBlockEntity machine) {
        return new AABB(machine.getBlockPos()).expandTowards(0, 1, 0);
    }

    @Override public void render(SlimeIncubatorBlockEntity machine, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = machine.getLevel();
        var state = machine.getBlockState();
        if (level == null || !state.getValue(SlimeIncubatorBlock.WORKING)) return;
        long now = TimedProductionBlockEntity.absoluteMinute(StardewTimeHud.getClientTimeCache());
        renderWorking(machine, partial, pose, buffers, overlay, machine.stardewReadyAtAbsoluteMinute() > now);
    }

    static void renderWorking(net.minecraft.world.level.block.entity.BlockEntity machine, float partial,
                              PoseStack pose, MultiBufferSource buffers, int overlay, boolean animate) {
        var level = machine.getLevel();
        var state = machine.getBlockState();
        var blocks = Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        if (animate) {
            double phase = ((level.getGameTime() % 50 + partial) * 3 / 50) % 1;
            float stretch = (float) Math.abs(2 * phase - 1);
            float width = 1 - .08f * stretch;
            pose.translate(.5, 0, .5);
            pose.scale(width, 1 + .078125f * stretch, width);
            pose.translate(-.5, 0, -.5);
        }
        for (int y = 0; y < 2; y++) {
            var pos = machine.getBlockPos().above(y);
            var part = level.getBlockState(pos);
            if (!part.is(state.getBlock())) break;
            var model = blocks.getBlockModel(part);
            int brightness = LevelRenderer.getLightColor(level, pos);
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()),
                    part, model, 1, 1, 1, brightness, overlay, ModelData.EMPTY, RenderType.solid());
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.translucentCullBlockSheet()),
                    part, model, 1, 1, 1, brightness, overlay, ModelData.EMPTY, RenderType.translucent());
            pose.translate(0, 1, 0);
        }
        pose.popPose();
    }
}
