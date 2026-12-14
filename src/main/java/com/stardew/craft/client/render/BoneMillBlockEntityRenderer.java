package com.stardew.craft.client.render;

import com.stardew.craft.block.utility.AbstractTwoBlockUtilityBlock;
import com.stardew.craft.blockentity.BoneMillBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class BoneMillBlockEntityRenderer extends UtilityMachineBlockEntityRenderer<BoneMillBlockEntity> {
    public BoneMillBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected float getBubbleY(BoneMillBlockEntity be, BlockState state, Level level) {
        BlockState upper = state.setValue(AbstractTwoBlockUtilityBlock.PART, AbstractTwoBlockUtilityBlock.Part.EXTENSION);
        return 1.0f + BubbleYHelper.get(upper, level, be.getBlockPos().above());
    }
}
