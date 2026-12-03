package com.stardew.craft.block.mine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A mine object whose source sprite can receive ColoredObject's multiplicative tint. */
public interface MineObjectTint {
    boolean hasMineTint(BlockState state);
    int mineColor(BlockState state, BlockPos pos);
}
