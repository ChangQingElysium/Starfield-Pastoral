package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.block.utility.SodaMachineBlock;
import com.stardew.craft.blockentity.CoffeeMakerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public class CoffeeMakerBlockEntityRenderer extends UtilityMachineBlockEntityRenderer<CoffeeMakerBlockEntity> {
    public CoffeeMakerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderReadyBubble(CoffeeMakerBlockEntity machine, ItemStack product, BlockState state,
                                     Level level, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        if (state.getBlock() instanceof SodaMachineBlock) {
            // The root shape ends at the cell boundary. Position the bubble above the lid.
            var upper = machine.getBlockPos().above();
            var top = level.getBlockState(upper);
            if (top.is(state.getBlock())) {
                pose.translate(0, top.getShape(level, upper).max(net.minecraft.core.Direction.Axis.Y), 0);
            }
        }
        super.renderReadyBubble(machine, product, state, level, pose, buffer, light, overlay);
        pose.popPose();
    }
}
