package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BookPileBlock extends PaintedBookcaseBlock {
    private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 1);

    public BookPileBlock(Properties properties, String model, VoxelShape shape) {
        super(properties, model, shape);
    }

    @Override
    protected IntegerProperty cellProperty() {
        return CELL;
    }

    @Override
    protected boolean hasSupport(LevelReader level, BlockPos pos, Direction facing) {
        if (!super.hasSupport(level, pos, facing)) return false;
        for (int i = 0; i < 2; i++) {
            BlockPos below = pos.below().relative(facing.getClockWise(), i);
            if (level.getBlockEntity(below) instanceof TableDisplayBlockEntity table && table.hasDisplayItem()) {
                return false;
            }
        }
        return true;
    }
}
