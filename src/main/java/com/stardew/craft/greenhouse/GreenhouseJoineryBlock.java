package com.stardew.craft.greenhouse;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Cells of the glazed farm interior. The numbered meshes are shared across every farm. */
public final class GreenhouseJoineryBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 554);

    public GreenhouseJoineryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    public String getDescriptionId() {
        return "stardewcraft.location.greenhouse";
    }
}
