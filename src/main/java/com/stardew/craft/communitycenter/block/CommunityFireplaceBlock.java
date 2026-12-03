package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.Set;

/** One fireplace, chimney and plaque; twenty reserved cells share one owner and one drop. */
public final class CommunityFireplaceBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 19);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public CommunityFireplaceBlock(Properties properties) {
        super(properties, "stardewcraft:block/communitycenter/fireplace/particle", 2, 0, 0, 62, 74, 16);
        registerDefaultState(defaultBlockState().setValue(CELL, 0).setValue(LIT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL, LIT);
    }

    public static BlockPos localOffset(int cell) { return new BlockPos(cell % 4, cell / 4, 0); }

    public static BlockPos rotateOffset(BlockPos offset, Direction facing) {
        return switch (facing) {
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            default -> offset;
        };
    }

    @Override protected Set<CellOffset> localOccupiedOffsets() {
        Set<CellOffset> cells = new LinkedHashSet<>();
        for (int i = 0; i < 20; i++) cells.add(new CellOffset(i % 4, i / 4, 0));
        return cells;
    }

    @Override protected BlockState extensionState(BlockState main, BlockPos offset) {
        Direction facing = main.getValue(FACING);
        Direction inverse = facing == Direction.EAST ? Direction.WEST : facing == Direction.WEST ? Direction.EAST : facing;
        BlockPos local = rotateOffset(offset, inverse);
        return main.setValue(PART, Part.EXTENSION).setValue(CELL, local.getX() + 4 * local.getY());
    }

    @Override protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(CELL) == 0) return null;
        BlockPos offset = rotateOffset(localOffset(state.getValue(CELL)), state.getValue(FACING));
        BlockState main = level.getBlockState(pos.subtract(offset));
        return main.is(this) && main.getValue(PART) == Part.MAIN && main.getValue(CELL) == 0
                && main.getValue(FACING) == state.getValue(FACING)
                ? new CellOffset(offset.getX(), offset.getY(), offset.getZ()) : null;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockPos local = localOffset(state.getValue(CELL));
        VoxelShape cell = Shapes.join(canonicalShape().move(-local.getX(), -local.getY(), 0), Shapes.block(), BooleanOp.AND);
        return rotateShapeForFacing(cell, state.getValue(FACING));
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        BlockState main = defaultBlockState().setValue(FACING, facing);
        for (int i = 0; i < 20; i++) {
            BlockPos offset = rotateOffset(localOffset(i), facing), target = pos.offset(offset);
            if (!level.hasChunkAt(target) || !level.getFluidState(target).isEmpty()
                    || level.getBlockEntity(target) != null) return false;
            if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) return false;
            BlockState cell = i == 0 ? main : extensionState(main, offset);
            if (!level.isUnobstructed(cell, target, CollisionContext.empty())) return false;
        }
        return supported(level, pos, facing);
    }

    private static boolean supported(LevelReader level, BlockPos pos, Direction facing) {
        for (int x = 0; x < 4; x++) {
            BlockPos floor = pos.offset(rotateOffset(new BlockPos(x, 0, 0), facing)).below();
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return false;
        }
        return true;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos main = findMainPos(level, pos, state);
        return main != null && supported(level, main, state.getValue(FACING));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        BlockPos mainPos = findMainPos(level, pos, state);
        if (mainPos == null) return InteractionResult.PASS;
        if (!level.isClientSide) {
            var server = (net.minecraft.server.level.ServerLevel) level;
            if (server.dimension().equals(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY)
                    && com.stardew.craft.interior.PlayerInteriorAllocator.get(server).isInsideWarehouse(mainPos))
                return InteractionResult.CONSUME;
            BlockState main = level.getBlockState(mainPos);
            boolean lit = !main.getValue(LIT);
            for (BlockPos cell : placementPositions(mainPos, main.getValue(FACING))) {
                BlockState other = level.getBlockState(cell);
                if (other.is(this) && mainPos.equals(findMainPos(level, cell, other))) level.setBlock(cell, other.setValue(LIT, lit), 3);
            }
            level.playSound(null, mainPos, lit ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .6f, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(LIT) && (state.getValue(CELL) == 1 || state.getValue(CELL) == 2) ? 15 : 0;
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new CommunityFireplaceBlockEntity(pos, state) : null;
    }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != ModBlockEntities.COMMUNITY_FIREPLACE.get() ? null
                : (world, pos, blockState, entity) -> StarPlaqueBlockEntity.serverTick(world, pos, blockState, (CommunityFireplaceBlockEntity) entity);
    }
}
