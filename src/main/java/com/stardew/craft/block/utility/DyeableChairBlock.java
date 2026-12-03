package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.entity.seat.AnimatedDecorSeat;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.UpholsteredSeatItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;

@SuppressWarnings("null")
public class DyeableChairBlock extends MapUtilityStaticBlock {
    public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, WoodenChestColorPalette.size() - 1);
    private final double seatYOffset;
    private final boolean hasBackrest;

    public DyeableChairBlock(Properties properties, String modelId, double seatYOffset) {
        this(properties, modelId, seatYOffset, false);
    }

    public DyeableChairBlock(Properties properties, String modelId, double seatYOffset, int originalColor) {
        this(properties, modelId, seatYOffset, false);
        registerDefaultState(defaultBlockState().setValue(COLOR, originalColor));
    }

    public static DyeableChairBlock diningChair(Properties properties, String modelId, double seatYOffset) {
        return new DyeableChairBlock(properties, modelId, seatYOffset, true);
    }

    private DyeableChairBlock(Properties properties, String modelId, double seatYOffset, boolean hasBackrest) {
        super(properties, modelId);
        this.hasBackrest = hasBackrest;
        this.seatYOffset = seatYOffset;
        registerDefaultState(defaultBlockState()
            .setValue(PART, Part.MAIN)
            .setValue(FACING, net.minecraft.core.Direction.NORTH)
            .setValue(COLOR, WoodenChestColorPalette.defaultColorIndex()));
    }

    public Direction seatDirection(BlockState state) {
        Direction facing = state.getValue(FACING);
        return hasBackrest ? facing : facing.getOpposite();
    }

    public static int originalStoolColor(BlockState state) {
        if (state.is(ModBlocks.STOOL.get())) return UpholsteredSeatItem.GREEN;
        if (state.is(ModBlocks.RETRO_STOOL.get())) return UpholsteredSeatItem.BURNT_ORANGE;
        if (state.is(ModBlocks.JUNIMO_STOOL.get())) return UpholsteredSeatItem.GREEN;
        if (state.is(ModBlocks.WIZARD_STOOL.get())) return WoodenChestColorPalette.defaultColorIndex();
        if (state.is(ModBlocks.IRON_STOOL.get())) return UpholsteredSeatItem.TEAL;
        return -1;
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return (hasBackrest || level.getFluidState(pos).isEmpty()) && super.canPlaceAtFacing(level, pos, facing, context);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!hasBackrest && state.getValue(PART) == Part.MAIN)
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        return super.canSurvive(state, level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        var root = findMainPos(level, pos, state);
        return UpholsteredSeatItem.fromState(root == null ? state : level.getBlockState(root));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(UpholsteredSeatItem.fromState(state)) : List.of();
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return UpholsteredSeatItem.fromState(level.getBlockState(mainPos));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR);
    }

    public boolean supportsNpcAtSeatHeight(ServerLevel level, BlockPos seat) {
        return !level.getEntitiesOfClass(StardewNpcEntity.class, new AABB(seat),
                npc -> npc.blockPosition().equals(seat) && Math.abs(npc.getY() - seat.getY() - seatYOffset) < .02).isEmpty();
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos mainPos = resolveMainPos(level, pos, state);
        BlockState mainState = level.getBlockState(mainPos);
        if (!(mainState.getBlock() instanceof DyeableChairBlock)) {
            return InteractionResult.PASS;
        }

        var server = (ServerLevel) level;
        if (SofaSeatEntity.occupied(server, mainPos)) {
            return InteractionResult.CONSUME;
        }

        double attachment = seatYOffset - AnimatedDecorSeat.HIPS_FROM_FEET + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y;
        SofaSeatEntity seat = SofaSeatEntity.getOrCreate(server, mainPos, attachment);
        if (seat == null) {
            return InteractionResult.PASS;
        }

        if (seat.isVehicle()) {
            return InteractionResult.CONSUME;
        }

        if (!player.startRiding(seat, false)) {
            return InteractionResult.PASS;
        }

        seat.positionRider(player);
        float yaw = seatDirection(mainState).toYRot();
        player.setYBodyRot(yaw);
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
            serverPlayer.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, player.getXRot());
        return InteractionResult.CONSUME;
    }

    public BlockPos resolveMainPos(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(PART) == Part.MAIN) {
            return pos;
        }
        BlockPos resolved = findMainPos(level, pos, state);
        if (resolved != null) {
            return resolved;
        }

        // Fallback for mismatched extension offsets: find nearest MAIN of same block.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos candidatePos = pos.offset(dx, dy, dz);
                    BlockState candidateState = level.getBlockState(candidatePos);
                    if (candidateState.getBlock() == this
                        && candidateState.hasProperty(PART)
                        && candidateState.getValue(PART) == Part.MAIN) {
                        return candidatePos;
                    }
                }
            }
        }
        return pos;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            BlockPos seatPos = resolveMainPos(level, pos, state);
            SofaSeatEntity.removeForPos((net.minecraft.server.level.ServerLevel) level, seatPos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
