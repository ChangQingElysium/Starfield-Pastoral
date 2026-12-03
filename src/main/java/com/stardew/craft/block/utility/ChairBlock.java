package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

@SuppressWarnings("null")
public class ChairBlock extends MapUtilityStaticBlock {
    private final double seatYOffset;

    private final boolean facesBlockDirection;

    public ChairBlock(Properties properties, String modelId, double seatYOffset) {
        this(properties, modelId, seatYOffset, false);
    }

    public static ChairBlock woodenDiningChair(Properties properties, String modelId) {
        return woodenDiningChair(properties, modelId, 9.0 / 16.0);
    }

    public static ChairBlock woodenDiningChair(Properties properties, String modelId, double seatSurfaceY) {
        // Vanilla subtracts the rider attachment; this seat rig places the hips 12/16 above the feet.
        double offset = seatSurfaceY - 12.0 / 16.0 + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y;
        return new FloorDiningChairBlock(properties, modelId, offset);
    }

    protected ChairBlock(Properties properties, String modelId, double seatYOffset, boolean facesBlockDirection) {
        super(properties, modelId);
        this.seatYOffset = seatYOffset;
        this.facesBlockDirection = facesBlockDirection;
    }

    public Direction seatDirection(BlockState state) {
        Direction facing = state.getValue(FACING);
        return facesBlockDirection ? facing : facing.getOpposite();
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
        if (!(mainState.getBlock() instanceof ChairBlock)) {
            return InteractionResult.PASS;
        }

        if (com.stardew.craft.npc.runtime.NpcSupportTarget.occupied((net.minecraft.server.level.ServerLevel)level,mainPos))
            return InteractionResult.CONSUME;
        SofaSeatEntity seat = SofaSeatEntity.getOrCreate((net.minecraft.server.level.ServerLevel) level, mainPos, seatYOffset);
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
            serverPlayer.connection.teleport(player.getX(),player.getY(),player.getZ(),yaw,player.getXRot());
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
        return pos;
    }

    private Block nextWoodFinish() {
        var finishes = List.of(ModBlocks.CHAIR_1.get(), ModBlocks.CHAIR_2.get(),
                ModBlocks.CHAIR_3.get(), ModBlocks.MAHOGANY_CHAIR.get());
        int index = finishes.indexOf(this);
        return index < 0 ? null : finishes.get((index + 1) % finishes.size());
    }

    public InteractionResult brushWood(Level level, BlockPos pos, BlockState clicked, Player player) {
        Block next = nextWoodFinish();
        if (next == null) return InteractionResult.PASS;
        BlockPos root = findMainPos(level, pos, clicked);
        if (root == null) return InteractionResult.FAIL;
        BlockState seat = level.getBlockState(root);
        BlockPos top = root.above();
        BlockState back = level.getBlockState(top);
        if (!seat.is(this) || seat.getValue(PART) != Part.MAIN
                || !back.equals(seat.setValue(PART, Part.EXTENSION))) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer painter) {
            if (!painter.mayBuild() || !FarmAreaProtectionEvents.canModifyDecorationAt(painter, painter.serverLevel(), root))
                return InteractionResult.FAIL;
            // Keep the seated rider and publish both new parts before checking their neighbours.
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            replaceStructureCell(level, root, next.withPropertiesOf(seat), flags);
            replaceStructureCell(level, top, next.withPropertiesOf(back), flags);
            level.updateNeighborsAt(root, next);
            level.updateNeighborsAt(top, next);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && !(newState.getBlock() instanceof ChairBlock && newState.getBlock() == nextWoodFinish())) {
            SofaSeatEntity.removeForPos((net.minecraft.server.level.ServerLevel) level, resolveMainPos(level, pos, state));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
