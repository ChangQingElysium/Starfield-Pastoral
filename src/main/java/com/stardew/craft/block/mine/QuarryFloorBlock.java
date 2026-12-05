package com.stardew.craft.block.mine;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Fixed map surfaces, including the wall shadows. No placement RNG or inventory variants. */
public final class QuarryFloorBlock extends Block {
    private static final MapCodec<QuarryFloorBlock> CODEC = simpleCodec(QuarryFloorBlock::new);
    public static final IntegerProperty SURFACE = IntegerProperty.create("surface", 0, 32);

    public QuarryFloorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SURFACE, 0));
    }

    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level,
                                  net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
        com.stardew.craft.mining.QuarryMine.restoreSurface(level,pos.above());
    }

    @Override protected MapCodec<QuarryFloorBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SURFACE);
    }
}
