package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;

import javax.annotation.Nullable;

/** The four display cells share one painted stand and one ambient butterfly renderer. */
public final class ButterflyHutchBlock extends PaintedBookcaseBlock implements EntityBlock {
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, 3);

    public ButterflyHutchBlock(Properties properties) {
        super(properties, "butterfly_hutch/original", Shapes.or(
                box(1, 0, 1, 4, 9, 4), box(28, 0, 1, 31, 9, 4),
                box(1, 0, 12, 4, 9, 15), box(28, 0, 12, 31, 9, 15),
                box(1, 3, 1, 31, 9, 15), box(.5, 9, .5, 31.5, 25, 15.5),
                box(3, 25, 1, 29, 28, 15), box(5, 28, 1, 27, 30, 15),
                box(9, 30, 4, 23, 31, 12)));
    }

    @Override protected IntegerProperty cellProperty() {
        return SECTION;
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new Flight(pos, state) : null;
    }

    public static final class Flight extends BlockEntity {
        public Flight(BlockPos pos, BlockState state) {
            super(ModBlockEntities.BUTTERFLY_HUTCH.get(), pos, state);
        }
    }
}
