package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** A single chair or a two-seat bench. A bench anchors each rider at an end cell. */
public class FixedSeatFurnitureBlock extends DesertPrizeFurniture implements PortBlockInteraction {
    private final int width;
    private final double seatHeight;
    private final VoxelShape shape;

    protected FixedSeatFurnitureBlock(String model, int width, int seatHeight, VoxelShape shape) {
        this(Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), model, width, seatHeight, shape);
    }

    protected FixedSeatFurnitureBlock(Properties properties, String model, int width, int seatHeight, VoxelShape shape) {
        super(properties, model, width, 2, 1, width == 1 ? Mount.CHAIR : Mount.FLOOR, 0,0,0,width*16,32,16);
        this.width = width;
        this.seatHeight = (seatHeight - 12) / 16.0 + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y;
        this.shape = shape;
    }

    @Override protected VoxelShape canonicalShape() { return shape; }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        int cell = state.getValue(CELL);
        if (cell > 0 && cell < width && !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP))
            return false;
        return super.canSurvive(state, level, pos);
    }

    public BlockPos seatAt(Level level, BlockPos pos, BlockState state) {
        var root = findMainPos(level,pos,state);
        if (root == null) return null;
        return state.getValue(CELL) % width < width / 2.0 ? root : root.relative(state.getValue(FACING).getClockWise(), width-1);
    }

    public int widthInBlocks() { return width; }

    public Vec3 riderOffset(BlockState anchor) {
        if (width <= 2) return Vec3.ZERO;
        var towardCenter = anchor.getValue(CELL)==0 ? anchor.getValue(FACING).getClockWise() : anchor.getValue(FACING).getCounterClockWise();
        return Vec3.atLowerCornerOf(towardCenter.getNormal()).scale(.5);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (isChair()) return super.useWithoutItem(state, level, pos, player, hit);
        if (player.isShiftKeyDown() || player.isPassenger()) return InteractionResult.PASS;
        var seat = seatAt(level,pos,state);
        if (seat == null) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (width == 3) {
            var root = findMainPos(level,pos,state);
            var end = root.relative(state.getValue(FACING).getClockWise(),2);
            // Furniture.AddSittingFarmer chooses the closest free seat on a couch.
            boolean nearerStart = player.distanceToSqr(root.getCenter()) <= player.distanceToSqr(end.getCenter());
            seat = nearerStart ? root : end;
            if (SofaSeatEntity.occupied(server,seat)) seat = nearerStart ? end : root;
        }
        if (SofaSeatEntity.occupied(server,seat)) return InteractionResult.CONSUME;
        var vehicle = SofaSeatEntity.getOrCreate(server,seat,seatHeight);
        if (vehicle == null || !player.startRiding(vehicle,false)) return InteractionResult.PASS;
        vehicle.positionRider(player);
        float yaw = state.getValue(FACING).toYRot();
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!isChair() && !next.is(this) && state.getValue(CELL)<width && level instanceof ServerLevel server)
            SofaSeatEntity.removeForPos(server,pos);
        super.onRemove(state,level,pos,next,moving);
    }
}
