package com.stardew.craft.block.decor;

import com.stardew.craft.gingerisland.IslandFlameBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class FurnitureTorchBlock extends IslandFlameBlock {
    public FurnitureTorchBlock(Properties properties, String model, boolean stump) {
        super(properties, model, true, new Vec3(.5, stump ? 34.0 / 16 : 2.25, .5));
        // Before these torches had a switch, every placed stump was alight.
        registerDefaultState(defaultBlockState().setValue(LIT, stump));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state != null && state.canSurvive(context.getLevel(), context.getClickedPos())
                ? state.setValue(LIT, false) : null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.MAIN) return Block.canSupportCenter(level, pos.below(), Direction.UP);
        return super.canSurvive(state, level, pos);
    }

}
