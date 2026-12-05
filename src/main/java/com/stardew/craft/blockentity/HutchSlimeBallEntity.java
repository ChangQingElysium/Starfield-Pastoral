package com.stardew.craft.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class HutchSlimeBallEntity extends BlockEntity {
    public HutchSlimeBallEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HUTCH_SLIME_BALL.get(), pos, state);
    }
}
