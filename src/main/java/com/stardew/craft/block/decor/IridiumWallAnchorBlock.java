package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** The clicked cell holds the chain; only its upper link needs a wall behind it. */
public final class IridiumWallAnchorBlock extends Block implements SimpleWaterloggedBlock {
    private static final VoxelShape[] CHAIN = orientations(box(5.5, 0, 10.5, 10.5, 16, 16));
    private static final VoxelShape[] ANCHOR = orientations(box(1, .75, 10.5, 15, 16, 15));

    public IridiumWallAnchorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER).setValue(WATERLOGGED, false));
    }

    private static VoxelShape[] orientations(VoxelShape shape) {
        VoxelShape[] result = new VoxelShape[4];
        Direction facing = Direction.NORTH;
        for (int turn = 0; turn < 4; turn++, facing = facing.getClockWise()) {
            result[facing.get2DDataValue()] = ModelVoxelShapeCache.rotateY(shape, turn);
        }
        return result;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING, DOUBLE_BLOCK_HALF, WATERLOGGED);
    }

    private static boolean upper(BlockState state) {
        return state.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    private BlockState lowerState(BlockState upper, BlockGetter level, BlockPos below) {
        return upper.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER)
                .setValue(WATERLOGGED, level.getFluidState(below).is(FluidTags.WATER));
    }

    @Override @Nullable public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockPos below = pos.below();
        if (!face.getAxis().isHorizontal() || level.isOutsideBuildHeight(below)
                || !level.getWorldBorder().isWithinBounds(below)
                || !level.getBlockState(below).canBeReplaced(ctx)) return null;
        BlockState top = defaultBlockState().setValue(HORIZONTAL_FACING, face)
                .setValue(WATERLOGGED, level.getFluidState(pos).is(FluidTags.WATER));
        return top.canSurvive(level, pos) && level.isUnobstructed(lowerState(top, level, below), below, CollisionContext.empty())
                ? top : null;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockPos below = pos.below();
        level.setBlock(below, lowerState(state, level, below), UPDATE_ALL);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(HORIZONTAL_FACING);
        if (!upper(state)) {
            BlockState chain = level.getBlockState(pos.above());
            return chain.is(this) && upper(chain) && chain.getValue(HORIZONTAL_FACING) == facing;
        }
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        Direction support = upper(state) ? state.getValue(HORIZONTAL_FACING).getOpposite() : Direction.UP;
        return side == support && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide) {
            BlockPos otherPos = upper(state) ? pos.below() : pos.above();
            BlockState other = level.getBlockState(otherPos);
            if (other.is(this) && upper(other) != upper(state)
                    && other.getValue(HORIZONTAL_FACING) == state.getValue(HORIZONTAL_FACING)) {
                level.setBlock(otherPos, other.getFluidState().createLegacyBlock(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (upper(state) ? CHAIN : ANCHOR)[state.getValue(HORIZONTAL_FACING).get2DDataValue()];
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
}
