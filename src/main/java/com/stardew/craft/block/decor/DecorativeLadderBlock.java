package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.stardew.craft.block.decor.FurnitureStyle.STYLE;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.UP;

/** Each wall segment owns its finish and drop. Neighbours only change the rail ends. */
public final class DecorativeLadderBlock extends DesertPrizeFurniture implements WoodFinishFurniture {
    private static final String MODEL = "stardewcraft:block/decor/decorative_ladder";
    private static final StateShapeCache<String, VoxelShape> SHAPES = new StateShapeCache<>();

    // Keep the picking gaps between rungs, but give climbers a continuous face.
    private static final Map<Direction, VoxelShape> CLIMB_SHAPES = Map.of(
            Direction.NORTH, box(0, 0, 10, 16, 16, 16),
            Direction.SOUTH, box(0, 0, 0, 16, 16, 6),
            Direction.EAST, box(0, 0, 0, 6, 16, 16),
            Direction.WEST, box(10, 0, 0, 16, 16, 16));

    public DecorativeLadderBlock() {
        super(Properties.of().sound(SoundType.LADDER).noOcclusion().strength(.5F).pushReaction(PushReaction.BLOCK),
                MODEL, 1, 1, 1, Mount.WALL, 0, 0, 10, 16, 16, 16);
        registerDefaultState(defaultBlockState().setValue(STYLE, 0).setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STYLE, UP, DOWN);
    }

    private boolean joins(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    public @Nullable BlockPlaceContext wallPlacementContext(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical()) {
            BlockPos target = context.getClickedPos();
            BlockState end = context.getLevel().getBlockState(target.relative(face.getOpposite()));
            if (!end.is(this)) return null;
            context = BlockPlaceContext.at(context, target, end.getValue(FACING));
        }
        return super.wallPlacementContext(context);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        BlockPos pos = context.getClickedPos();
        return state.setValue(UP, joins(state, context.getLevel().getBlockState(pos.above())))
                .setValue(DOWN, joins(state, context.getLevel().getBlockState(pos.below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        BlockState result = super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
        if (!result.is(this) || !direction.getAxis().isVertical()) return result;
        return result.setValue(direction == Direction.UP ? UP : DOWN, joins(result, neighbour));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int ends = (state.getValue(UP) ? 1 : 0) | (state.getValue(DOWN) ? 2 : 0);
        Direction facing = state.getValue(FACING);
        String model = ends == 0 ? MODEL : MODEL + "_join_" + ends;
        return SHAPES.get(model + facing,
                key -> rotateShapeForFacing(ModelVoxelShapeCache.shapeFromModelId(model), facing));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CLIMB_SHAPES.get(state.getValue(FACING));
    }

    @Override
    public IntegerProperty woodFinishProperty() {
        return STYLE;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return FurnitureStyle.stack(this, state.getValue(STYLE));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(FurnitureStyle.stack(this, state.getValue(STYLE)));
    }
}
