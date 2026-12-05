package com.stardew.craft.block.decor;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The original three-wide row keeps cells 0–5 until picked up. Never claim a new row on load. */
public final class SmallJunimoHutBlock extends PaintedBookcaseBlock {
    private static final int FIRST = 6;
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, FIRST + 7);

    public SmallJunimoHutBlock(Properties properties) {
        super(properties, "junimo_huts/small_junimo_hut/original", Shapes.or(
                box(4, 0, 11, 28, 13, 21), box(6, 0, 7, 26, 13, 25),
                box(11, 0, 3, 21, 13, 28), box(2, 10, 9, 30, 18, 23),
                box(9, 10, 2, 23, 18, 30), box(5, 10, 5, 27, 22, 27),
                box(9, 22, 9, 23, 26, 23), box(13, 26, 13, 19, 29, 19)));
        registerDefaultState(defaultBlockState().setValue(SECTION, FIRST));
    }

    @Override protected IntegerProperty cellProperty() { return SECTION; }

    private static CellOffset local(int cell) {
        if (cell < FIRST) return new CellOffset(cell % 3, cell / 3, 0);
        int i = cell - FIRST;
        return new CellOffset(i % 2, i / 4, i / 2 % 2);
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        var p = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        int cell = main.getValue(SECTION) < FIRST ? p.dx() + 3 * p.dy()
                : FIRST + p.dx() + 2 * p.dz() + 4 * p.dy();
        return main.setValue(PART, Part.EXTENSION).setValue(SECTION, cell);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        int cell = state.getValue(SECTION);
        var p = local(cell).rotateY(facing);
        var root = level.getBlockState(pos.offset(-p.dx(), -p.dy(), -p.dz()));
        return root.is(this) && root.getValue(PART) == Part.MAIN && root.getValue(FACING) == facing
                && root.getValue(SECTION) == (cell < FIRST ? 0 : FIRST) ? p : null;
    }

    @Override protected Set<CellOffset> savedOffsets(BlockState state) {
        if (state.getValue(SECTION) >= FIRST) return super.savedOffsets(state);
        Set<CellOffset> cells = new LinkedHashSet<>();
        for (int i = 0; i < FIRST; i++) cells.add(local(i).rotateY(state.getValue(FACING)));
        return cells;
    }

    @Override protected boolean matchesSavedExtension(BlockState main, CellOffset offset, BlockState candidate) {
        return super.matchesSavedExtension(main, offset, candidate)
                && (candidate.getValue(SECTION) < FIRST) == (main.getValue(SECTION) < FIRST)
                && local(candidate.getValue(SECTION)).rotateY(main.getValue(FACING)).equals(offset);
    }

    @Override protected boolean hasSupport(LevelReader level, BlockPos pos, Direction facing) {
        return super.hasSupport(level, pos, facing)
                && super.hasSupport(level, pos.relative(facing.getOpposite()), facing);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(SECTION) >= FIRST) return super.canSurvive(state, level, pos);
        return state.getValue(PART) == Part.MAIN
                ? level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                : findOffsetForExtension(level, pos, state) != null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SECTION) >= FIRST) return super.getShape(state, level, pos, context);
        return state.getValue(PART) == Part.MAIN ? box(1, 0, 1, 15, 15, 15) : Shapes.empty();
    }
}
