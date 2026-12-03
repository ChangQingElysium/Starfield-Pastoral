package com.stardew.craft.block.utility;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/** Floor-mounted chairs reserve a dry backrest cell and retire when their floor is removed. */
class FloorDiningChairBlock extends ChairBlock {
    FloorDiningChairBlock(Properties properties, String modelId, double seatYOffset) {
        super(properties, modelId, seatYOffset, true);
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty()
                && level.getBlockEntity(pos.above()) == null && super.canPlaceAtFacing(level, pos, facing, context);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.MAIN)
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        return super.canSurvive(state, level, pos);
    }
}
