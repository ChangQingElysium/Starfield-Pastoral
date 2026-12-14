package com.stardew.craft.entity.seat;

import com.stardew.craft.block.utility.SofaBlock;
import com.stardew.craft.block.decor.FixedSeatFurnitureBlock;
import com.stardew.craft.block.decor.InteriorCellBlock;
import com.stardew.craft.block.decor.HaleyHouseBlock;
import com.stardew.craft.block.decor.UprightPianoBlock;
import com.stardew.craft.block.utility.ChairBlock;
import com.stardew.craft.block.utility.CushionBlock;
import com.stardew.craft.block.utility.DyeableChairBlock;
import com.stardew.craft.block.utility.OfficeChair2Block;
import com.stardew.craft.block.utility.OfficeStoolBlock;
import com.stardew.craft.blockentity.OfficeStoolBlockEntity;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

@SuppressWarnings("null")
public class SofaSeatEntity extends Entity {
    private static final double DEFAULT_SEAT_Y_OFFSET = 6.0D / 16.0D;
    private static final String TAG_X = "SofaX";
    private static final String TAG_Y = "SofaY";
    private static final String TAG_Z = "SofaZ";
    private static final String TAG_OFFSET = "SeatOffset";

    private BlockPos sofaPos = BlockPos.ZERO;
    private double seatYOffset = DEFAULT_SEAT_Y_OFFSET;

    public SofaSeatEntity(EntityType<? extends SofaSeatEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public SofaSeatEntity(Level level, BlockPos sofaPos) {
        this(level, sofaPos, DEFAULT_SEAT_Y_OFFSET);
    }

    public SofaSeatEntity(Level level, BlockPos sofaPos, double seatYOffset) {
        this(ModEntities.SOFA_SEAT.get(), level);
        setSofaPos(sofaPos, seatYOffset);
    }

    public void setSofaPos(BlockPos pos) {
        setSofaPos(pos, seatYOffset);
    }

    public void setSofaPos(BlockPos pos, double offset) {
        this.sofaPos = pos;
        this.seatYOffset = offset;
        updateSeatPosition(level().getBlockState(pos));
    }

    private void updateSeatPosition(BlockState state) {
        Vec3 offset = state.getBlock() instanceof FixedSeatFurnitureBlock furniture ? furniture.riderOffset(state)
                : state.getBlock() instanceof UprightPianoBlock piano ? piano.riderOffset(state) : Vec3.ZERO;
        if (state.getBlock() instanceof HaleyHouseBlock && HaleyHouseBlock.seat(sofaPos) != null)
            offset = HaleyHouseBlock.seat(sofaPos).offset();
        setPos(sofaPos.getX()+.5+offset.x, sofaPos.getY()+seatYOffset, sofaPos.getZ()+.5+offset.z);
    }

    public BlockPos getSofaPos() {
        return sofaPos;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }

        BlockState seatBlockState = level().getBlockState(sofaPos);
        if (!isSupportedSeatBlock(seatBlockState.getBlock())) {
            discard();
            return;
        }

        if (isVehicle()
            && (seatBlockState.getBlock() instanceof OfficeStoolBlock || seatBlockState.getBlock() instanceof OfficeChair2Block)
            && !getPassengers().isEmpty()) {
            if (level().getBlockEntity(sofaPos) instanceof OfficeStoolBlockEntity stoolBe) {
                stoolBe.setTopYawDegrees(getFirstPassenger().getYRot() + 180.0F);
            }
        }

        updateSeatPosition(seatBlockState);
        if (this.tickCount > 1 && !isVehicle()) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        int x = tag.getInt(TAG_X);
        int y = tag.getInt(TAG_Y);
        int z = tag.getInt(TAG_Z);
        this.seatYOffset = tag.contains(TAG_OFFSET) ? tag.getDouble(TAG_OFFSET) : DEFAULT_SEAT_Y_OFFSET;
        this.sofaPos = new BlockPos(x, y, z);
        this.setPos(x + 0.5D, y + seatYOffset, z + 0.5D);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt(TAG_X, sofaPos.getX());
        tag.putInt(TAG_Y, sofaPos.getY());
        tag.putInt(TAG_Z, sofaPos.getZ());
        tag.putDouble(TAG_OFFSET, seatYOffset);
    }

    // PORT(1.20.1): 1.20.1 has no getPassengerRidingPosition; replay the 1.21 positionRider with it.
    @Override protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (hasPassenger(passenger)) com.stardew.craft.port.PortEntities.positionRider(passenger, getPassengerRidingPosition(passenger), callback);
    }
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        return new Vec3(getX(), getY(), getZ());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        BlockState state = level().getBlockState(sofaPos);
        Direction front = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
        if (state.getBlock() instanceof HaleyHouseBlock && HaleyHouseBlock.seat(sofaPos) != null)
            front = HaleyHouseBlock.seat(sofaPos).facing();
        else if (state.getBlock() instanceof ChairBlock chair) front = chair.seatDirection(state);
        else if (state.getBlock() instanceof DyeableChairBlock chair) front = chair.seatDirection(state);
        else if (!(state.getBlock() instanceof SofaBlock) && !(state.getBlock() instanceof UprightPianoBlock) && !(state.getBlock() instanceof FixedSeatFurnitureBlock) && !(state.getBlock() instanceof com.stardew.craft.block.decor.ParkBenchBlock)
                && !(state.getBlock() instanceof com.stardew.craft.block.decor.DesertPrizeFurniture furniture && furniture.isChair()))
            front = front.getOpposite();
        Direction[] directions = {front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()};
        for (int radius = 1; radius <= 3; radius++) {
            // Try the adjacent aisle before stepping onto the furniture in front of a seat.
            for (int height : new int[]{0, 1, -1}) {
                for (Direction direction : directions) {
                    BlockPos target = sofaPos.relative(direction, radius).offset(0, height, 0);
                    if (!level().hasChunkAt(target)) continue;
                    Vec3 safe = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), target, true);
                    // The cottage rail reaches the top of its cell but occupies only the outermost pixel.
                    // Test the actual standing box over the solid floor before considering the tabletop.
                    if (safe == null && height == 0 && radius == 1
                            && level().getBlockState(target).getBlock() instanceof InteriorCellBlock
                            && level().getBlockState(target.below()).getBlock() instanceof InteriorCellBlock
                            && level().getBlockState(target.below()).isCollisionShapeFullBlock(level(), target.below())) {
                        safe = Vec3.atBottomCenterOf(target);
                    }
                    if (safe != null && level().noCollision(passenger,
                            passenger.getDimensions(passenger.getPose()).makeBoundingBox(safe))) return safe;
                }
            }
        }
        // A confined seat may have a safe standing surface above it, but never
        // deliberately return its occupied seat cavity as the first choice.
        for (int height = 1; height <= 3; height++) {
            Vec3 safe = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), sofaPos.above(height), true);
            if (safe != null) return safe;
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return !this.isVehicle();
    }

    @Override
    public boolean shouldRiderSit() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Nullable
    public static SofaSeatEntity getOrCreate(ServerLevel level, BlockPos sofaPos) {
        return getOrCreate(level, sofaPos, DEFAULT_SEAT_Y_OFFSET);
    }

    @Nullable
    public static SofaSeatEntity getOrCreate(ServerLevel level, BlockPos sofaPos, double seatYOffset) {
        AABB query = new AABB(sofaPos).inflate(0.3D);
        List<SofaSeatEntity> seats = level.getEntitiesOfClass(SofaSeatEntity.class, query, seat -> seat.getSofaPos().equals(sofaPos));
        SofaSeatEntity seat = seats.isEmpty() ? null : seats.get(0);
        if (seat == null || !seat.isAlive()) {
            seat = new SofaSeatEntity(level, sofaPos, seatYOffset);
            if (!level.addFreshEntity(seat)) {
                return null;
            }
        } else {
            seat.setSofaPos(sofaPos, seatYOffset);
        }
        return seat;
    }

    public static boolean occupied(ServerLevel level, BlockPos seat) {
        return level.getBlockState(seat).getBlock() instanceof DyeableChairBlock chair && chair.supportsNpcAtSeatHeight(level,seat)
                || com.stardew.craft.npc.runtime.NpcSupportTarget.occupied(level, seat)
                || !level.getEntitiesOfClass(SofaSeatEntity.class, new AABB(seat).inflate(.4),
                        entity -> entity.getSofaPos().equals(seat) && entity.isVehicle()).isEmpty();
    }

    private static boolean isSupportedSeatBlock(net.minecraft.world.level.block.Block block) {
        return block instanceof HaleyHouseBlock || block instanceof SofaBlock || block instanceof UprightPianoBlock || block instanceof FixedSeatFurnitureBlock
            || block instanceof com.stardew.craft.block.decor.DesertPrizeFurniture furniture && furniture.isChair()
            || block instanceof com.stardew.craft.block.decor.ParkBenchBlock
            || block instanceof ChairBlock
            || block instanceof CushionBlock
            || block instanceof OfficeStoolBlock
            || block instanceof OfficeChair2Block
            || block instanceof DyeableChairBlock;
    }

    public static void removeForPos(ServerLevel level, BlockPos sofaPos) {
        AABB query = new AABB(sofaPos).inflate(0.4D);
        for (SofaSeatEntity seat : level.getEntitiesOfClass(SofaSeatEntity.class, query, e -> e.getSofaPos().equals(sofaPos))) {
            seat.discard();
        }
    }
}
