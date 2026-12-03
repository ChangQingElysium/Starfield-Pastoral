package com.stardew.craft.platform.fabric.extension;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public interface FireProperties {
    int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face);
    int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face);

    /** Stationery has fixed paper fire properties for every position, side and state. */
    static void register(FireBlock fire, Block block) {
        FireProperties properties = (FireProperties) block;
        var state = block.defaultBlockState();
        int spread = properties.getFireSpreadSpeed(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
        int flammability = properties.getFlammability(state, EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
        fire.setFlammable(block, spread, flammability);
    }
}
