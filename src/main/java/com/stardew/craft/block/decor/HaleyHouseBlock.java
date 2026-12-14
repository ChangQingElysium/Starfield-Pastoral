package com.stardew.craft.block.decor;

import com.stardew.craft.entity.seat.SofaSeatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class HaleyHouseBlock extends InteriorCellBlock implements PortBlockInteraction {
    private static final Part[] PARTS = pieces("haley_pieces");
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, PARTS.length - 1);

    public HaleyHouseBlock() {
        super(PARTS, PIECE);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PIECE);
    }

    // Adjacent pieces of the same cushion share one occupancy and dismount anchor.
    public record Seat(BlockPos anchor, Vec3 offset, Direction facing) {}

    private static Seat seat(int x, int z, double dx, double y, double dz, Direction facing) {
        return new Seat(new BlockPos(x, 24, z), new Vec3(dx, y / 16, dz), facing);
    }

    private static final Map<BlockPos, Seat> SEATS = seats();
    private static Map<BlockPos, Seat> seats() {
        var result = new java.util.HashMap<BlockPos, Seat>();
        for (Seat seat : new Seat[]{
                seat(-7,34,0,9,.3,Direction.SOUTH), seat(-6,34,0,9,.3,Direction.SOUTH),
                seat(-5,34,0,9,.3,Direction.SOUTH), seat(-2,38,-.4,9,-.5,Direction.WEST),
                seat(-8,36,-.425,10,.3,Direction.EAST), seat(-5,38,.325,10,.175,Direction.NORTH),
                seat(-10,33,0,9,-.5,Direction.WEST),
                seat(-4,25,0,10,-.5,Direction.EAST), seat(11,24,.05,10,.41,Direction.EAST),
                seat(9,33,0,9,.06,Direction.EAST), seat(13,33,0,9,.06,Direction.WEST),
                seat(3,31,0,9,0,Direction.EAST), seat(5,32,-.375,9,-.44,Direction.NORTH),
                seat(6,41,0,9,0,Direction.NORTH), seat(7,41,0,9,0,Direction.NORTH),
                seat(7,42,0,9,0,Direction.EAST)}) {
            result.put(seat.anchor(), seat);
        }
        for (int x=-7; x<=-5; x++) {
            var pos = new BlockPos(x,24,34);
            result.put(pos.south(), result.get(pos));
            result.put(pos.above(), result.get(pos));
        }
        for (int x=-3; x<=-2; x++) for (int z=37; z<=38; z++) {
            var pos = new BlockPos(x,24,z);
            result.put(pos, result.get(new BlockPos(-2,24,38)));
            result.put(pos.above(), result.get(pos));
        }
        for (var pos : new BlockPos[]{new BlockPos(-4,24,25), new BlockPos(5,24,32), new BlockPos(-10,24,33)}) {
            result.put(pos.north(), result.get(pos));
        }
        result.put(new BlockPos(11,24,25), result.get(new BlockPos(11,24,24)));
        return Map.copyOf(result);
    }

    public static Seat seat(BlockPos pos) {
        return SEATS.get(pos);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        var seat = seat(pos);
        if (seat == null || player.isShiftKeyDown() || player.isPassenger()
                || !level.getBlockState(seat.anchor()).is(this)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (SofaSeatEntity.occupied(server, seat.anchor())) return InteractionResult.CONSUME;
        var vehicle = SofaSeatEntity.getOrCreate(server, seat.anchor(), seat.offset().y);
        if (vehicle == null || !player.startRiding(vehicle, false)) return InteractionResult.PASS;
        vehicle.positionRider(player);
        float yaw = seat.facing().toYRot();
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        return InteractionResult.CONSUME;
    }
}
