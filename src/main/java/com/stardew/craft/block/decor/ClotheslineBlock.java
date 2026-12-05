package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.shapes.Shapes;

/** The two posts support the line. The hanging laundry leaves the space underneath open. */
public final class ClotheslineBlock extends PaintedBookcaseBlock {
    public ClotheslineBlock(Properties properties) {
        super(properties, "clothesline/original", Shapes.or(
                box(1, 0, 7, 4, 26, 10), box(44, 0, 7, 47, 26, 10),
                box(2, 23, 6, 46, 24, 7), box(7, 9, 5, 16, 24, 8),
                box(20, 6, 6, 29, 19, 7), box(18, 10, 6, 31, 17, 7),
                box(21, 19, 6, 28, 24, 7), box(33, 12, 6, 40, 24, 8)));
    }

    @Override
    protected boolean hasSupport(LevelReader level, BlockPos root, Direction facing) {
        BlockPos first = root.below();
        BlockPos last = first.relative(facing.getClockWise(), 2);
        return level.getBlockState(first).isFaceSturdy(level, first, Direction.UP)
                && level.getBlockState(last).isFaceSturdy(level, last, Direction.UP);
    }
}
