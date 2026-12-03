package com.stardew.craft.farm;

import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.building.runtime.UtilityBuildings;
import com.stardew.craft.interior.door.TownDoorDefinitions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Entity;
import java.util.ArrayList;
import java.util.List;

/** A cabin's furnished room keeps its address across ownership changes and exterior rotations. */
public record CabinRoom(int slot, BlockPos origin, int tier, int flags, int paid, String spouseRoom, boolean open) {
    public CabinRoom(int slot, BlockPos origin, int tier, int flags, int paid) { this(slot,origin,tier,flags,paid,"",false); }
    public CabinRoom(int slot, BlockPos origin) { this(slot, origin, 0, 0, 0); }
    public CabinRoom {
        if (tier < 0 || tier > 3) throw new IllegalArgumentException("Invalid cabin tier " + tier);
    }
    public CabinRoom withTier(int nextTier) { return new CabinRoom(slot,origin,nextTier,flags,paid,spouseRoom,open); }
    public CabinRoom renovated(int nextFlags, int nextPaid) { return new CabinRoom(slot,origin,tier,nextFlags,nextPaid,spouseRoom,open); }
    public BlockPos door() { return origin.offset(9, 1, 9); }
    public BuildingBounds bounds() { return bounds(origin, tier, flags, !spouseRoom.isEmpty()); }

    static BuildingBounds bounds(BlockPos origin, int tier, int flags, boolean hasSpouseRoom) { return switch (tier) {
        case 0 -> new BuildingBounds(origin.offset(6,0,0), origin.offset(18,6,10));
        case 1 -> new BuildingBounds(origin, origin.offset(hasSpouseRoom ? 36 : 29,6,10));
        default -> {
            int minX = FarmhouseRenovation.DINING.installed(flags) ? -15 : 0;
            int minY = tier == 3 ? -9 : FarmhouseRenovation.SOUTHERN.installed(flags) ? -3 : 0;
            int minZ = FarmhouseRenovation.ATTIC.installed(flags) ? -20 : FarmhouseRenovation.EXTENDED.installed(flags) ? -19 : -10;
            int maxX = FarmhouseRenovation.EXTENDED.installed(flags) ? 62 : FarmhouseRenovation.CORNER.installed(flags) ? 50 : 39;
            int maxY = FarmhouseRenovation.ATTIC.installed(flags) ? 12 : 9;
            int maxZ = tier == 3 ? 30 : FarmhouseRenovation.SOUTHERN.installed(flags) ? 20
                    : FarmhouseRenovation.DINING.installed(flags) ? 13 : FarmhouseRenovation.CUBBY.installed(flags) ? 12 : 10;
            yield new BuildingBounds(origin.offset(minX,minY,minZ), origin.offset(maxX,maxY,maxZ));
        }
    }; }

    public static BlockPos outside(BuildingRecord cabin) {
        var door = UtilityBuildings.authoredCabin(cabin.family()) ? new BlockPos(0,2,0) : new BlockPos(2,1,1);
        return PrefabDefinitions.world(door, BlockPos.ZERO, cabin.anchor(), PrefabDefinitions.rotation(cabin.facing()));
    }

    /** The new porches have posts on each side of the pressure plate and an open step in front. */
    public static BlockPos porchStandingSpot(BuildingRecord cabin) {
        var facing = cabin.facing();
        int distance = UtilityBuildings.authoredCabin(cabin.family()) ? 2 : 1;
        return outside(cabin).relative(facing,distance).relative(facing.getClockWise());
    }

    public static boolean doorAvailable(BuildingWorldData data, BuildingRecord cabin) {
        var lift = data.moveLift(cabin.id());
        return cabin.phase() == BuildingRecord.Phase.READY && data.transfer(cabin.id()) == null
                && (lift == null || lift.snapshot().extras().getBoolean("KeepCabinDoor"));
    }

    public static List<TownDoorDefinitions.Definition> nearby(ServerPlayer player) {
        var level = player.serverLevel();
        var farm = FarmhouseInterior.farmAt(level, player.blockPosition());
        if (farm == null) return List.of();
        var data = BuildingWorldData.peek(player.server);
        if (data == null) data = BuildingWorldData.get(player.server);
        var found = new ArrayList<TownDoorDefinitions.Definition>();
        for (var cabin : data.cabins(farm.getInstanceId())) {
            if (!doorAvailable(data,cabin)) continue;
            var outer = outside(cabin);
            var room = data.cabinRoom(cabin.id());
            if (room == null || data.cabinUnfinished(cabin.id())) {
                if (!outer.closerToCenterThan(player.position(), 8)) continue;
                room = prepare(level, data, cabin, farm);
            }
            if (room != null && room.tier() >= 1 && (outer.closerToCenterThan(player.position(),32) || room.bounds().contains(player.blockPosition()))) {
                FarmhouseInterior.prepareCabin(level,new SpouseResidence(farm,cabin,room));
            }
            if (room != null && data.cabinNeedsNurseryBeds(cabin.id()) && room.bounds().contains(player.blockPosition())
                    && FarmhouseFloorPlan.repairNurseryBeds(level, new SpouseResidence(farm,cabin,room)))
                data.finishNurseryBeds(cabin.id());
            if (room != null && data.cabinNeedsDiningRepair(cabin.id()) && room.bounds().contains(player.blockPosition())
                    && FarmhouseFloorPlan.repairDiningFixtures(level,farm,room,room.tier(),room.flags()))
                data.finishDiningRepair(cabin.id());
            if (room != null && (outer.closerToCenterThan(player.position(), 32) || room.door().closerToCenterThan(player.position(), 32)))
                found.add(TownDoorDefinitions.cabin(room.slot(), outer, room.door(), cabin.facing()));
        }
        return found;
    }

    /** Put a new room underneath its front door when possible, inside the same player's tracked columns. */
    public static CabinRoom prepare(ServerLevel level, BuildingWorldData data, BuildingRecord cabin, FarmInstance farm) {
        var existing = data.cabinRoom(cabin.id());
        if (existing != null) return finish(level, data, cabin, farm, existing);
        if (!UtilityBuildings.isCabin(cabin.family()) || !cabin.farmId().equals(farm.getInstanceId())
                || cabin.phase() != BuildingRecord.Phase.READY) return null;
        var base = outside(cabin).offset(-9,0,-9);
        for (int radius = 0; radius <= FarmInstanceAllocator.FARM_SLOT_SIZE / 16; radius++) {
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                for (int floor : new int[]{-24, -48}) {
                    var room = new CabinRoom(data.nextCabinSlot(), base.offset(16*x,0,16*z).atY(floor));
                    var bounds = room.reservation();
                    if (FarmInstanceAllocator.getSlotIndexAt(bounds.min()) != farm.getSlotIndex()
                            || FarmInstanceAllocator.getSlotIndexAt(bounds.maxInclusive()) != farm.getSlotIndex()
                            || data.conflicting(cabin.dimension(), bounds) != null) continue;
                    if (!room.empty(level)) continue;
                    data.registerCabinRoom(cabin.id(), room);
                    level.getServer().overworld().getDataStorage().save();
                    return finish(level, data, cabin, farm, room);
                }
            }
        }
        return null;
    }

    // Keep the entire family home, cellar, spouse room and optional wings inside this farm slot.
    public BuildingBounds reservation() {
        return new BuildingBounds(origin.offset(-15,-9,-20), origin.offset(62,12,30));
    }

    private boolean empty(ServerLevel level) {
        var b = reservation();
        var min = b.min();
        var max = b.maxInclusive();
        // Old rooms can outlive their building record. Check future wings and cellar as well as the entry room.
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                var chunk = level.getChunk(cx, cz);
                for (int sy = min.getY() >> 4; sy <= max.getY() >> 4; sy++) {
                    var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir()) continue;
                    int x0 = cx << 4, y0 = sy << 4, z0 = cz << 4;
                    var start = new BlockPos(Math.max(min.getX(), x0), Math.max(min.getY(), y0), Math.max(min.getZ(), z0));
                    var end = new BlockPos(Math.min(max.getX(), x0+15), Math.min(max.getY(), y0+15), Math.min(max.getZ(), z0+15));
                    for (var pos : BlockPos.betweenClosed(start,end))
                        if (!section.getBlockState(pos.getX() & 15,pos.getY() & 15,pos.getZ() & 15).isAir()) return false;
                }
            }
        }
        return level.getEntities((Entity)null, net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(min, max)), Entity::isAlive).isEmpty();
    }

    private static CabinRoom finish(ServerLevel level, BuildingWorldData data, BuildingRecord cabin, FarmInstance farm, CabinRoom room) {
        if (data.cabinUnfinished(cabin.id())) {
            if (!FarmhouseFloorPlan.installCabin(level, farm, room)) return null;
            level.getChunkSource().save(true);
            data.finishCabinRoom(cabin.id());
        }
        return room;
    }

    public List<BlockPos> demolitionCells(ServerLevel level) {
        return FarmhouseFloorPlan.cabinRemoval(level, this);
    }
}
