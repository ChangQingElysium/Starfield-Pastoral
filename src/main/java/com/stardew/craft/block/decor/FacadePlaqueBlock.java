package com.stardew.craft.block.decor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A wall fixture with a mounting point independent of the width of its face. */
public class FacadePlaqueBlock extends MapDecorWallStaticBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 2);
    private final List<CellOffset> cells;

    public FacadePlaqueBlock(Properties properties, String model, int left, int bottom, int front,
                             int right, int top) {
        super(properties, model, left, bottom, front, right, top, 16);
        var ordered = new ArrayList<CellOffset>();
        ordered.add(CellOffset.ZERO);
        for (var cell : localOccupiedOffsets()) if (!cell.equals(CellOffset.ZERO)) ordered.add(cell);
        if (ordered.size() > 3) throw new IllegalArgumentException("Plaque exceeds three horizontal cells");
        cells = List.copyOf(ordered);
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        for (int i = 1; i < cells.size(); i++) {
            var delta = cells.get(i).rotateY(main.getValue(FACING));
            if (offset.equals(new BlockPos(delta.dx(), delta.dy(), delta.dz()))) {
                return main.setValue(PART, Part.EXTENSION).setValue(CELL, i);
            }
        }
        throw new IllegalArgumentException("Invalid plaque offset " + offset);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int i = state.getValue(CELL);
        if (i == 0 || i >= cells.size()) return null;
        var delta = cells.get(i).rotateY(state.getValue(FACING));
        var main = level.getBlockState(pos.offset(-delta.dx(), -delta.dy(), -delta.dz()));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(FACING) == state.getValue(FACING)
                ? delta : null;
    }

    @Override protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return Shapes.join(super.shapeForPart(facing, offset), Shapes.block(), BooleanOp.AND);
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos root, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, root, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing);
        for (var pos : placementPositions(root, facing)) {
            if (!level.hasChunkAt(pos) || !level.getFluidState(pos).isEmpty()
                    || context.getPlayer() != null && !context.getPlayer().mayUseItemAt(pos, facing, context.getItemInHand())) return false;
            var state = pos.equals(root) ? main : extensionState(main, pos.subtract(root));
            if (!level.isUnobstructed(state, pos, CollisionContext.empty())) return false;
        }
        return true;
    }
}
