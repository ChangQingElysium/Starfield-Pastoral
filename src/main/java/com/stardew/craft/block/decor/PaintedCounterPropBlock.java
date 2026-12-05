package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Painted worktop props must leave an occupied table display untouched. */
public class PaintedCounterPropBlock extends PaintedFloorClutterBlock {
    public PaintedCounterPropBlock(Properties properties, String model, VoxelShape shape) {
        super(properties, model, shape, true);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!context.getLevel().getFluidState(context.getClickedPos()).isEmpty()) return null;
        return super.getStateForPlacement(context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos)
                && (!(level.getBlockEntity(pos.below()) instanceof TableDisplayBlockEntity display)
                    || !display.hasDisplayItem());
    }
}
