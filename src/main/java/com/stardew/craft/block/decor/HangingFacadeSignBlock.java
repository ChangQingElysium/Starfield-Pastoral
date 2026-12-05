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
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Four-wide sign suspended by two ceiling plates. Click beneath the first fixing. */
public final class HangingFacadeSignBlock extends MapDecorStaticBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 7);
    private static final VoxelShape PROFILE = Shapes.or(Block.box(0,-16,7,64,9,10),
            Block.box(4,9,6,12,16,12), Block.box(52,9,6,60,16,12));

    public HangingFacadeSignBlock(Properties props, String model) {
        super(props, model);
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }
    @Override protected VoxelShape canonicalShape() { return PROFILE; }
    @Override protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return Shapes.join(super.shapeForPart(facing, offset), Shapes.block(), BooleanOp.AND);
    }
    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        var p = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, p.dx() - 4*p.dy());
    }
    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int i = state.getValue(CELL);
        if (i == 0) return null;
        var offset = new CellOffset(i % 4, -(i / 4), 0).rotateY(state.getValue(FACING));
        var main = level.getBlockState(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(FACING) == state.getValue(FACING) ? offset : null;
    }
    private boolean supported(LevelReader level, BlockPos root, Direction facing) {
        var far = new CellOffset(3,0,0).rotateY(facing);
        var first = root.above();
        var second = first.offset(far.dx(),0,far.dz());
        return level.getBlockState(first).isFaceSturdy(level, first, Direction.DOWN)
                && level.getBlockState(second).isFaceSturdy(level, second, Direction.DOWN);
    }
    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (context.getClickedFace() != Direction.DOWN || !supported(level,pos,facing)
                || !super.canPlaceAtFacing(level,pos,facing,context)) return false;
        var main = defaultBlockState().setValue(FACING,facing);
        for (var part : placementPositions(pos, facing)) {
            if (!level.hasChunkAt(part) || !level.getFluidState(part).isEmpty()
                    || context.getPlayer() != null && !context.getPlayer().mayUseItemAt(part,Direction.DOWN,context.getItemInHand())
                    || !level.isUnobstructed(displayStateAt(main,part.subtract(pos)),part,CollisionContext.empty())) return false;
        }
        return true;
    }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var root = findMainPos(level, pos, state);
        return root != null && supported(level, root, state.getValue(FACING));
    }
}
