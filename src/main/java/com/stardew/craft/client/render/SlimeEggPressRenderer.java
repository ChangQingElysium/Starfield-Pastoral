package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.blockentity.SlimeEggPressBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public final class SlimeEggPressRenderer extends UtilityMachineBlockEntityRenderer<SlimeEggPressBlockEntity> {
    public SlimeEggPressRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override public AABB getRenderBoundingBox(SlimeEggPressBlockEntity machine) {
        return new AABB(machine.getBlockPos()).expandTowards(0, 2, 0);
    }

    @Override public void render(SlimeEggPressBlockEntity machine, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = machine.getLevel();
        if (level == null) return;
        if (machine.isWorkingForDisplay()) {
            SlimeIncubatorRenderer.renderWorking(machine, partial, pose, buffers, overlay, true);
        } else if (machine.isReadyForDisplay()) {
            var state = machine.getBlockState();
            pose.pushPose();
            pose.translate(0, 29.0 / 16 - BubbleYHelper.get(state, level, machine.getBlockPos()), 0);
            renderReadyBubble(machine, machine.getDisplayOutput(), state, level, pose, buffers, light, overlay);
            pose.popPose();
        }
    }
}
