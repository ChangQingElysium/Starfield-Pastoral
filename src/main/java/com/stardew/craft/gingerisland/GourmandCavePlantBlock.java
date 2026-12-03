package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/** Non-harvestable scene greenery: one selectable root, no leaf collision or invisible upper cells. */
public final class GourmandCavePlantBlock extends MapDecorStaticBlock {
    public GourmandCavePlantBlock(Properties properties, String model) { super(properties, model); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state != null && context.getLevel().getFluidState(context.getClickedPos()).isEmpty()
                && state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(PART) == Part.MAIN
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }
}
