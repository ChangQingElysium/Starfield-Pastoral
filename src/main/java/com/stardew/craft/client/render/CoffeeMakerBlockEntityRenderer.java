package com.stardew.craft.client.render;

import com.stardew.craft.blockentity.CoffeeMakerBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class CoffeeMakerBlockEntityRenderer extends UtilityMachineBlockEntityRenderer<CoffeeMakerBlockEntity> {
    public CoffeeMakerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected float getBubbleY(CoffeeMakerBlockEntity machine, BlockState state, Level level) {
        var upper = machine.getBlockPos().above();
        var top = level.getBlockState(upper);
        return top.is(state.getBlock()) ? 1.0f + BubbleYHelper.get(top, level, upper)
                : super.getBubbleY(machine, state, level);
    }
}
