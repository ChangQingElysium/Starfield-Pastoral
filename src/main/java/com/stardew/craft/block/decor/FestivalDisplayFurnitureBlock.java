package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Individually lit model cells, with one inventory item for the display. */
public class FestivalDisplayFurnitureBlock extends MapDecorStaticBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 5);

    private final VoxelShape shape;
    private final boolean wallMounted;
    private final int columns;

    protected FestivalDisplayFurnitureBlock(Properties properties, String model, boolean wallMounted, VoxelShape shape) {
        super(properties, "stardewcraft:block/" + model + "_0_0");
        this.shape = shape.optimize();
        this.wallMounted = wallMounted;
        this.columns = (int) Math.ceil(shape.bounds().maxX);
        registerDefaultState(defaultBlockState().setValue(cellProperty(), 0));
    }

    public static FestivalDisplayFurnitureBlock radioDesk(Properties properties) {
        return new FestivalDisplayFurnitureBlock(properties, "festival/radio_desk", false, Shapes.or(
                box(0, 8, 0, 32, 11, 16),
                box(1, 0, 1, 4, 8, 4), box(28, 0, 1, 31, 8, 4),
                box(1, 0, 12, 4, 8, 15), box(28, 0, 12, 31, 8, 15),
                box(1, 11, 4, 11, 21, 14), box(12, 11, 7, 18, 22, 14),
                box(18, 11, 3, 30, 21, 14), box(11, 11, 1, 16, 20, 6),
                box(7, 20, 12, 10, 42, 13), box(20, 20, 12, 23, 39, 13)));
    }

    public static FestivalDisplayFurnitureBlock shortBookcase(Properties properties) {
        return new PaintedBookcaseBlock(properties, "festival/short_bookcase", Shapes.or(
                box(0, 0, 2, 32, 23, 15), box(0, 23, 2, 32, 24, 16),
                box(13, 23, 1, 19, 24, 15)));
    }

    public static FestivalDisplayFurnitureBlock modelPlanes(Properties properties) {
        return new FestivalDisplayFurnitureBlock(properties, "festival/model_planes", true, Shapes.or(
                box(0, 15, 4, 32, 17, 16), box(0, 30, 4, 32, 32, 16),
                box(4, 13, 12, 6, 15, 16), box(26, 13, 12, 28, 15, 16),
                box(4, 28, 12, 6, 30, 16), box(26, 28, 12, 28, 30, 16),
                box(1, 17, 7, 8, 21, 12), box(9, 17, 6, 20, 22, 15),
                box(20, 17, 4, 30, 22, 15), box(2, 32, 4, 12, 37, 15),
                box(13, 32, 7, 20, 36, 12), box(20, 32, 6, 31, 37, 15)));
    }

    protected IntegerProperty cellProperty() {
        return CELL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(cellProperty());
    }

    @Override
    protected VoxelShape canonicalShape() {
        return shape;
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(cellProperty(), local.dx() + columns * local.dy());
    }

    @Override
    protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        int cell = state.getValue(cellProperty());
        var offset = new CellOffset(cell % columns, cell / columns, 0).rotateY(facing);
        var root = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
        return cell != 0 && root.is(this) && root.getValue(PART) == Part.MAIN && root.getValue(FACING) == facing
                ? offset : null;
    }

    protected boolean hasSupport(LevelReader level, BlockPos pos, Direction facing) {
        if (wallMounted) {
            BlockPos backing = pos.relative(facing.getOpposite());
            for (int column = 0; column < columns; column++) {
                BlockPos lower = backing.relative(facing.getClockWise(), column);
                if (!level.getBlockState(lower).isFaceSturdy(level, lower, facing)
                        || !level.getBlockState(lower.above()).isFaceSturdy(level, lower.above(), facing)) return false;
            }
            return true;
        }
        for (int column = 0; column < columns; column++) {
            var below = pos.below().relative(facing.getClockWise(), column);
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        }
        return true;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!wallMounted) return super.getStateForPlacement(context);
        Direction facing = context.getClickedFace();
        if (!facing.getAxis().isHorizontal()
                || !canPlaceAtFacing(context.getLevel(), context.getClickedPos(), facing, context)) return null;
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        for (BlockPos cell : placementPositions(pos, facing)) {
            if (!level.hasChunkAt(cell) || !level.getFluidState(cell).isEmpty() || level.getBlockEntity(cell) != null) return false;
        }
        return hasSupport(level, pos, facing) && super.canPlaceAtFacing(level, pos, facing, context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.MAIN) return hasSupport(level, pos, state.getValue(FACING));
        var offset = findOffsetForExtension(level, pos, state);
        return offset != null && hasSupport(level, pos.offset(-offset.dx(), -offset.dy(), -offset.dz()), state.getValue(FACING));
    }
}
