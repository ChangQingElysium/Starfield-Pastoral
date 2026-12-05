package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Two rows on the floor, with permanent tabletop props and no inventory. */
public final class CatalogueTeaTableBlock extends PaintedBookcaseBlock {
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, 3);

    public CatalogueTeaTableBlock(Properties properties, String model, VoxelShape shape) {
        super(properties, model, shape);
    }

    @Override protected IntegerProperty cellProperty() {
        return SECTION;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(SECTION, local.dx() + 2 * local.dz());
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int cell = state.getValue(SECTION);
        if (cell == 0) return null;
        Direction facing = state.getValue(FACING);
        var offset = new CellOffset(cell % 2, 0, cell / 2).rotateY(facing);
        var root = level.getBlockState(pos.offset(-offset.dx(), 0, -offset.dz()));
        return root.is(this) && root.getValue(PART) == Part.MAIN && root.getValue(FACING) == facing ? offset : null;
    }

    @Override protected boolean hasSupport(LevelReader level, BlockPos pos, Direction facing) {
        return super.hasSupport(level, pos, facing)
                && super.hasSupport(level, pos.relative(facing.getOpposite()), facing);
    }
}
