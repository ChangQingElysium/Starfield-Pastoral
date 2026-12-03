package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.item.MedicalPrivacyScreenItem;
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
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

public final class MedicalPrivacyScreenBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty DESERT = BooleanProperty.create("desert");
    private static final VoxelShape[][][] SHAPES = new VoxelShape[2][2][16];

    static {
        for (int half = 0; half < 2; half++) {
            boolean upper = half == 1;
            VoxelShape cloth = box(7.5, upper ? 0 : 6.7, 0, 8.95, upper ? 5.8 : 16, 8);
            VoxelShape tube = box(7.2, 0, .2, 8.8, upper ? 8.55 : 16, 1.8);
            VoxelShape end = Shapes.or(cloth, tube);
            if (!upper) end = Shapes.or(end, box(6.7, 0, 0, 9.3, 3.4, 3.45));
            VoxelShape joint = box(7.2, 0, 7.2, 8.8, upper ? 8.55 : 16, 8.8);
            if (!upper) joint = Shapes.or(joint, box(6.7, 0, 5.55, 9.3, 3.4, 10.45));
            for (int axis = 0; axis < 2; axis++) {
                for (int mask = 0; mask < 16; mask++) {
                    int count = Integer.bitCount(mask);
                    VoxelShape shape = count >= 2 ? joint : Shapes.empty();
                    for (int turn = 0; turn < 4; turn++) {
                        boolean connected = (mask & (1 << turn)) != 0;
                        boolean freeEnd = count == 0 ? (turn % 2 == axis)
                                : count == 1 && (mask & (1 << ((turn + 2) % 4))) != 0;
                        if (connected || freeEnd) shape = Shapes.or(shape,
                                ModelVoxelShapeCache.rotateY(freeEnd ? end : cloth, turn));
                    }
                    SHAPES[half][axis][mask] = shape.optimize();
                }
            }
        }
    }

    public MedicalPrivacyScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER)
                .setValue(HORIZONTAL_AXIS, Direction.Axis.X).setValue(DESERT, false).setValue(WATERLOGGED, false)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, HORIZONTAL_AXIS, DOUBLE_BLOCK_HALF, DESERT, WATERLOGGED);
    }

    private boolean connects(BlockState own, BlockState next) {
        return next.is(this) && next.getValue(DOUBLE_BLOCK_HALF) == own.getValue(DOUBLE_BLOCK_HALF);
    }

    private BlockState at(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), connects(state, level.getBlockState(pos.relative(dir))));
        }
        return state.setValue(WATERLOGGED, level.getFluidState(pos).is(FluidTags.WATER));
    }

    @Override @Nullable public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos(), above = pos.above();
        BlockState lower = at(defaultBlockState().setValue(HORIZONTAL_AXIS, ctx.getHorizontalDirection().getClockWise().getAxis())
                .setValue(DESERT, MedicalPrivacyScreenItem.desert(ctx.getItemInHand())), level, pos);
        if (level.isOutsideBuildHeight(above) || !level.getWorldBorder().isWithinBounds(above)
                || !level.getBlockState(above).canBeReplaced(ctx) || !lower.canSurvive(level, pos)) return null;
        BlockState upper = at(lower.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), level, above);
        return level.isUnobstructed(upper, above, CollisionContext.empty()) ? lower : null;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockPos above = pos.above();
        level.setBlock(above, at(state.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), level, above), UPDATE_ALL);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState support = level.getBlockState(below);
        if (state.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER)
            return support.is(this) && support.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER;
        return support.isFaceSturdy(level, below, Direction.UP);
    }

    @Override protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos other) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        if (dir.getAxis().isHorizontal()) return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), connects(state, neighbor));
        return dir == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide) {
            DoubleBlockHalf half = state.getValue(DOUBLE_BLOCK_HALF);
            BlockPos otherPos = half == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
            BlockState other = level.getBlockState(otherPos);
            if (other.is(this) && other.getValue(DOUBLE_BLOCK_HALF) != half)
                level.setBlock(otherPos, other.getFluidState().createLegacyBlock(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return MedicalPrivacyScreenItem.stack(asItem(), state.getValue(DESERT));
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int mask = (state.getValue(NORTH) ? 1 : 0) | (state.getValue(EAST) ? 2 : 0)
                | (state.getValue(SOUTH) ? 4 : 0) | (state.getValue(WEST) ? 8 : 0);
        return SHAPES[state.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? 1 : 0][state.getValue(HORIZONTAL_AXIS) == Direction.Axis.X ? 1 : 0][mask];
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState result = state.setValue(HORIZONTAL_AXIS, rotation.rotate(Direction.fromAxisAndDirection(
                state.getValue(HORIZONTAL_AXIS), Direction.AxisDirection.POSITIVE)).getAxis());
        for (Direction dir : Direction.Plane.HORIZONTAL) result = result.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rotation.rotate(dir)),
                state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir)));
        return result;
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState result = state;
        for (Direction dir : Direction.Plane.HORIZONTAL) result = result.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(mirror.mirror(dir)),
                state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir)));
        return result;
    }
}
