package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** The legacy map prop keeps its central anchor, with one playing position at the bench. */
public final class UprightPianoBlock extends MapDecorStaticBlock implements PaintedFurniture {
    public UprightPianoBlock(Properties properties, String model) {
        super(properties, model);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos root, Direction facing, BlockPlaceContext context) {
        return super.canPlaceAtFacing(level, root, facing, context)
                && Block.canSupportCenter(level, root.below(), Direction.UP)
                && placementPositions(root, facing).stream().allMatch(cell -> level.getFluidState(cell).isEmpty());
    }

    @Override protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return Shapes.join(super.shapeForPart(facing, offset), Shapes.block(), BooleanOp.AND);
    }

    public Vec3 riderOffset(BlockState state) {
        return Vec3.atLowerCornerOf(state.getValue(FACING).getNormal()).scale(5.0 / 16.0);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown() || player.isPassenger()) return InteractionResult.PASS;
        BlockPos root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (SofaSeatEntity.occupied(server, root)) return InteractionResult.CONSUME;
        double height = (8 - 12) / 16.0 + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y;
        var seat = SofaSeatEntity.getOrCreate(server, root, height);
        if (seat == null || !player.startRiding(seat, false)) return InteractionResult.PASS;
        float yaw = state.getValue(FACING).getOpposite().toYRot();
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        seat.positionRider(player);
        return InteractionResult.CONSUME;
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return packed(level.getBlockState(root));
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (state.getValue(PART) == Part.MAIN && !next.is(this) && level instanceof ServerLevel server)
            SofaSeatEntity.removeForPos(server, pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
