package com.stardew.craft.block.decor;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;

/** Floor-standing elbow with a fixed steel flange on the back of its upper cell. */
public final class IndustrialPipeBlock extends PaintedBookcaseBlock {
    public static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, 2);

    public IndustrialPipeBlock(Properties properties) {
        super(properties, "pillars/industrial_pipe/original", Shapes.or(
                box(3, 0, 2, 13, 5, 12), box(4, 5, 3, 12, 40, 11),
                box(3, 28, 2, 13, 32, 12), box(4, 36, 3, 12, 44, 14),
                box(1, 33, 14, 15, 47, 16)));
    }

    @Override
    protected IntegerProperty cellProperty() {
        return SECTION;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        if (state.getValue(SECTION) == 2 && side == state.getValue(FACING).getOpposite()
                && adjacent.is(this) && adjacent.getValue(SECTION) == 2 && adjacent.getValue(FACING) == side) {
            return true;
        }
        return super.skipRendering(state, adjacent, side);
    }
}
