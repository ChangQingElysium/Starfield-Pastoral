package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.blockentity.DailyStatueBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Uses the standard utility output bubble while leaving the statue model in
 * the normal chunk renderer.
 */
public final class DailyStatueBlockEntityRenderer
        extends UtilityMachineBlockEntityRenderer<DailyStatueBlockEntity> {

    public DailyStatueBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected float getBubbleY(DailyStatueBlockEntity statue, BlockState state, Level level) {
        if (state.getBlock() instanceof com.stardew.craft.block.utility.DailyStatueBlock) {
            var top = statue.getBlockPos().above();
            var upper = level.getBlockState(top);
            if (upper.is(state.getBlock())) return 1 + BubbleYHelper.get(upper, level, top);
        }
        return super.getBubbleY(statue, state, level);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(DailyStatueBlockEntity statue) {
        return new net.minecraft.world.phys.AABB(statue.getBlockPos()).expandTowards(0, 2, 0);
    }

    @Override
    protected void renderBlockModel(
            DailyStatueBlockEntity blockEntity,
            BlockState state,
            Level level,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedOverlay
    ) {
        // Daily statues use a normal block model; this renderer only adds the
        // same ready-product bubble used by other utility facilities.
    }
}
