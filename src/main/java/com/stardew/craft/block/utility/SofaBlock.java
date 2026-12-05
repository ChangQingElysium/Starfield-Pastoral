package com.stardew.craft.block.utility;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.item.UpholsteredSeatItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

@SuppressWarnings("null")
public class SofaBlock extends Block implements PortBlockInteraction {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LEFT_CONNECTED = BooleanProperty.create("left_connected");
    public static final BooleanProperty RIGHT_CONNECTED = BooleanProperty.create("right_connected");
    public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, WoodenChestColorPalette.LAST_SOFA_FINISH);

    private static final VoxelShape FALLBACK_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0);
    private final Map<String, VoxelShape> shapes = new ConcurrentHashMap<>();

    public SofaBlock(Properties properties) {
        this(properties, WoodenChestColorPalette.defaultColorIndex());
    }

    public SofaBlock(Properties properties, int defaultColor) {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(LEFT_CONNECTED, false)
            .setValue(RIGHT_CONNECTED, false)
            .setValue(COLOR, defaultColor));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return UpholsteredSeatItem.fromState(state);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(UpholsteredSeatItem.fromState(state));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEFT_CONNECTED, RIGHT_CONNECTED, COLOR);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getModelShape(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getModelShape(state);
    }

    private VoxelShape getModelShape(BlockState state) {
        String variant = "facing=" + state.getValue(FACING).getSerializedName()
            + ",left_connected=" + state.getValue(LEFT_CONNECTED)
            + ",right_connected=" + state.getValue(RIGHT_CONNECTED);
        String blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return shapes.computeIfAbsent(variant, key -> {
            VoxelShape shape = ModelVoxelShapeCache.variantShape(blockId, key);
            if (shape.isEmpty()) {
                // Upholstery variants share the geometry of the factory finish.
                shape = ModelVoxelShapeCache.variantShape(blockId, key + ",color=" + defaultBlockState().getValue(COLOR));
            }
            return shape.isEmpty() ? FALLBACK_SHAPE : shape;
        });
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        int color = defaultBlockState().getValue(COLOR);
        BlockState hitState = context.getLevel().getBlockState(context.getClickedPos());
        if (hitState.is(this)) {
            color = hitState.getValue(COLOR);
        }
        BlockState placed = defaultBlockState().setValue(FACING, facing).setValue(COLOR, color);
        return updateConnections(context.getLevel(), context.getClickedPos(), placed);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level.isClientSide || state.is(oldState.getBlock())) {
            return;
        }

        BlockState updatedSelf = updateConnections(level, pos, state);
        if (updatedSelf != state) {
            level.setBlock(pos, updatedSelf, 3);
        }
        refreshNeighbors(level, pos);
        reorientIsolatedNeighbors(level, pos, updatedSelf.getValue(FACING));
    }

    @Override
    public BlockState updateShape(BlockState state,
                                     Direction direction,
                                     BlockState neighborState,
                                     LevelAccessor level,
                                     BlockPos pos,
                                     BlockPos neighborPos) {
        return updateConnections(level, pos, state);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof net.minecraft.server.level.ServerPlayer viewer
                && com.stardew.craft.communitycenter.CinemaWaitingVisitors.seatReserved(viewer, pos)) return InteractionResult.CONSUME;
        if (com.stardew.craft.npc.runtime.NpcSupportTarget.occupied((net.minecraft.server.level.ServerLevel)level,pos))
            return InteractionResult.CONSUME;
        SofaSeatEntity seat = SofaSeatEntity.getOrCreate((net.minecraft.server.level.ServerLevel) level, pos);
        if (seat == null) {
            return InteractionResult.PASS;
        }

        if (seat.isVehicle()) {
            return InteractionResult.CONSUME;
        }

        boolean mounted = player.startRiding(seat, false);
        if (!mounted) {
            return InteractionResult.PASS;
        }

        // Seat should place player at 6px above block base.
        Vec3 seatPos = seat.position();
        player.teleportTo(seatPos.x, seatPos.y, seatPos.z);
        float yaw = state.getValue(FACING).toYRot();
        player.setYBodyRot(yaw);
        player.setYHeadRot(yaw);
        player.setYRot(yaw);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            SofaSeatEntity.removeForPos((net.minecraft.server.level.ServerLevel) level, pos);
            refreshNeighbors(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    private BlockState updateConnections(LevelAccessor level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        Direction left = facing.getCounterClockWise();
        Direction right = facing.getClockWise();

        boolean straightLeft = isSofaWithFacing(level.getBlockState(pos.relative(left)), facing);
        boolean straightRight = isSofaWithFacing(level.getBlockState(pos.relative(right)), facing);

        boolean sideCornerLeft = isSofaWithFacing(level.getBlockState(pos.relative(left)), left.getOpposite());
        boolean sideCornerRight = isSofaWithFacing(level.getBlockState(pos.relative(right)), right.getOpposite());

        boolean cornerLeft = hasLeftCornerConnection(level, pos, facing);
        boolean cornerRight = hasRightCornerConnection(level, pos, facing);

        boolean leftConnected = straightLeft || sideCornerLeft || (!straightRight && !sideCornerRight && cornerLeft);
        boolean rightConnected = straightRight || sideCornerRight || (!straightLeft && !sideCornerLeft && cornerRight);

        return state.setValue(LEFT_CONNECTED, leftConnected).setValue(RIGHT_CONNECTED, rightConnected);
    }

    private boolean hasLeftCornerConnection(LevelAccessor level, BlockPos pos, Direction facing) {
        Direction left = facing.getCounterClockWise();
        Direction right = facing.getClockWise();

        BlockState front = level.getBlockState(pos.relative(facing));
        if (isSofaWithFacing(front, left)) {
            return true;
        }

        BlockState back = level.getBlockState(pos.relative(facing.getOpposite()));
        return isSofaWithFacing(back, right);
    }

    private boolean hasRightCornerConnection(LevelAccessor level, BlockPos pos, Direction facing) {
        Direction left = facing.getCounterClockWise();
        Direction right = facing.getClockWise();

        BlockState front = level.getBlockState(pos.relative(facing));
        if (isSofaWithFacing(front, right)) {
            return true;
        }

        BlockState back = level.getBlockState(pos.relative(facing.getOpposite()));
        return isSofaWithFacing(back, left);
    }

    private boolean isSofaWithFacing(BlockState state, Direction facing) {
        return state.is(this) && state.getValue(FACING) == facing;
    }

    private void refreshNeighbors(Level level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            refreshNeighbor(level, pos.relative(direction));
        }
    }

    private void refreshNeighbor(Level level, BlockPos neighborPos) {
        BlockState neighborState = level.getBlockState(neighborPos);
        if (!neighborState.is(this)) {
            return;
        }
        BlockState updated = updateConnections(level, neighborPos, neighborState);
        if (updated != neighborState) {
            level.setBlock(neighborPos, updated, 3);
        }
    }

    private void reorientIsolatedNeighbors(Level level, BlockPos placedPos, Direction placedFacing) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = placedPos.relative(direction);
            BlockState neighborState = level.getBlockState(neighborPos);
            if (!neighborState.is(this)) {
                continue;
            }
            if (countAdjacentSofas(level, neighborPos) != 1) {
                continue;
            }

            Direction currentFacing = neighborState.getValue(FACING);
            if (currentFacing == placedFacing) {
                continue;
            }

            BlockState rotated = neighborState.setValue(FACING, placedFacing);
            rotated = updateConnections(level, neighborPos, rotated);
            level.setBlock(neighborPos, rotated, 3);
            refreshNeighbors(level, neighborPos);
        }
    }

    private int countAdjacentSofas(LevelAccessor level, BlockPos pos) {
        int count = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(direction)).is(this)) {
                count++;
            }
        }
        return count;
    }
}
