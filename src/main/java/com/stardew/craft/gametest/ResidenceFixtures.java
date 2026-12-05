package com.stardew.craft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Direct setBlock alone skips the second half normally installed by player placement. */
public final class ResidenceFixtures {
    private ResidenceFixtures() {}

    public static void place(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, new ItemStack(block));
    }
}
