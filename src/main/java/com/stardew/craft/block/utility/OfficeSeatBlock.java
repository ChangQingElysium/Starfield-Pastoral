package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.blockentity.OfficeStoolBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.storage.loot.LootParams;
import com.stardew.craft.item.UpholsteredSeatItem;
import java.util.List;

import javax.annotation.Nullable;

@SuppressWarnings("null")
public abstract class OfficeSeatBlock extends MapUtilityStaticBlock implements EntityBlock {
    public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, WoodenChestColorPalette.size() - 1);
    private static final double SEAT_Y_OFFSET = (9.0 - 12.0) / 16.0 + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y;

    protected OfficeSeatBlock(Properties properties, String modelId) {
        super(properties, modelId);
        registerDefaultState(defaultBlockState()
            .setValue(PART, Part.MAIN)
            .setValue(FACING, Direction.NORTH)
            .setValue(COLOR, WoodenChestColorPalette.defaultColorIndex()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (state.getValue(PART) != Part.MAIN) {
            return null;
        }
        return new OfficeStoolBlockEntity(pos, state);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos mainPos = pos;
        if (state.getValue(PART) == Part.EXTENSION) {
            BlockPos resolvedMain = findMainPos(level, pos, state);
            if (resolvedMain == null) {
                return InteractionResult.PASS;
            }
            BlockState resolvedState = level.getBlockState(resolvedMain);
            if (!(resolvedState.getBlock() instanceof OfficeSeatBlock)) {
                return InteractionResult.PASS;
            }
            mainPos = resolvedMain;
        }

        if (SofaSeatEntity.occupied((net.minecraft.server.level.ServerLevel) level, mainPos)) return InteractionResult.CONSUME;
        SofaSeatEntity seat = SofaSeatEntity.getOrCreate((net.minecraft.server.level.ServerLevel) level, mainPos, SEAT_Y_OFFSET);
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
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.MAIN)
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        return super.canSurvive(state, level, pos);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        for (var cell : placementPositions(pos, facing)) {
            if (!level.getFluidState(cell).isEmpty() || level.getBlockEntity(cell) != null) return false;
        }
        return super.canPlaceAtFacing(level, pos, facing, context);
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
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            SofaSeatEntity.removeForPos((net.minecraft.server.level.ServerLevel) level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
