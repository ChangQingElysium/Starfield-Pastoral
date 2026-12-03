package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public final class ShopWindowBlock extends MapDecorWallStaticBlock {
    public ShopWindowBlock(Properties properties, String model) {
        super(properties.lightLevel(state -> state.getValue(DaylightWindow.NIGHT) ? 4 : 15), model);
        registerDefaultState(defaultBlockState().setValue(DaylightWindow.NIGHT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DaylightWindow.NIGHT);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this) && !level.isClientSide) level.scheduleTick(pos, this, 1);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DaylightWindow.refresh(level, pos, state);
    }
}
