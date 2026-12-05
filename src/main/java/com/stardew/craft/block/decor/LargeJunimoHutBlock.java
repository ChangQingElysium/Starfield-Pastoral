package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;

/** Catalogue ornament. Each course has four columns and three rows of independently lit cells. */
public final class LargeJunimoHutBlock extends PaintedBookcaseBlock {
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, 35);

    public LargeJunimoHutBlock(Properties properties) {
        super(properties, "junimo_huts/large_junimo_hut/original", Shapes.or(
                box(5, 0, 15, 59, 21, 33), box(9, 0, 10, 55, 21, 38),
                box(14, 0, 6, 50, 21, 42), box(19, 0, 4, 45, 21, 44),
                box(2, 18, 14, 62, 26, 34), box(10, 18, 7, 54, 31, 41),
                box(19, 18, 2, 45, 27, 46), box(15, 27, 14, 49, 34, 34),
                box(19, 27, 10, 45, 36, 38), box(23, 36, 16, 41, 40, 32),
                box(27, 40, 20, 37, 43, 28), box(30, 43, 22, 34, 47, 26)));
    }

    @Override protected IntegerProperty cellProperty() { return SECTION; }

    private static int cell(CellOffset p) {
        return p.dx() + 4 * p.dz() + 12 * p.dy();
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return main.setValue(PART, Part.EXTENSION).setValue(SECTION, cell(local));
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        int i = state.getValue(SECTION);
        var offset = new CellOffset(i % 4, i / 12, i / 4 % 3).rotateY(facing);
        var root = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
        return i != 0 && root.is(this) && root.getValue(PART) == Part.MAIN
                && root.getValue(FACING) == facing ? offset : null;
    }

    @Override protected boolean matchesSavedExtension(BlockState main, CellOffset offset, BlockState candidate) {
        return super.matchesSavedExtension(main, offset, candidate)
                && cell(offset.unrotateY(main.getValue(FACING))) == candidate.getValue(SECTION);
    }

    @Override protected boolean hasSupport(LevelReader level, BlockPos pos, Direction facing) {
        for (int row = 0; row < 3; row++) {
            if (!super.hasSupport(level, pos.relative(facing.getOpposite(), row), facing)) return false;
        }
        return true;
    }
}
