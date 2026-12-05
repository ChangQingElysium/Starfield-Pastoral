package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.PaintedWallHangingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import javax.annotation.Nullable;

/** Old island decor could be placed without a wall. Only new placements require the anchor. */
final class IslandWallHangingBlock extends PaintedWallHangingBlock {
    private static final BooleanProperty WALL_MOUNTED = BooleanProperty.create("wall_mounted");

    IslandWallHangingBlock(Properties properties, String model) {
        super(properties, model);
        registerDefaultState(defaultBlockState().setValue(WALL_MOUNTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WALL_MOUNTED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        if (state == null) return null;
        var mounted = state.setValue(WALL_MOUNTED, true);
        return mounted.canSurvive(context.getLevel(), context.getClickedPos()) ? mounted : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(WALL_MOUNTED)) return super.canSurvive(state, level, pos);
        return state.getValue(PART) == Part.MAIN || findMainPos(level, pos, state) != null;
    }
}
