package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

/** A two-cell, nonfunctional CRT. Both halves carry the same casing finish. */
public final class BrokenTelevisionBlock extends PaintedFloorClutterBlock {
    public BrokenTelevisionBlock(Properties properties) {
        super(properties, "stardewcraft:block/trash/broken_television", Shapes.or(
                box(4, 0, 1, 28, 16, 9), box(5, 0, 9, 27, 16, 11),
                box(6, 1, 11, 26, 15, 13), box(9, 3, 13, 23, 14, 15),
                box(12, 5, 15, 20, 12, 16)), true);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return super.canPlaceAtFacing(level, pos, facing, context)
                && placementPositions(pos, facing).stream()
                        .allMatch(cell -> canSupportCenter(level, cell.below(), Direction.UP));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportCenter(level, pos.below(), Direction.UP)
                && (state.getValue(PART) == Part.MAIN || findMainPos(level, pos, state) != null);
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockState(mainPos));
    }
}
