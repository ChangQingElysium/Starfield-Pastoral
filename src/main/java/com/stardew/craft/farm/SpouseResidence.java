package com.stardew.craft.farm;

import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

import java.util.UUID;

/** The player's home in the farm bound to this marriage, even while that player is offline. */
public record SpouseResidence(FarmInstance farm, BuildingRecord building, CabinRoom cabin) {
    public static SpouseResidence main(FarmInstance farm) { return new SpouseResidence(farm,null,null); }

    public static SpouseResidence of(ServerLevel level, String npc) {
        return of(level, npc, true);
    }

    public static SpouseResidence of(ServerLevel level, String npc, boolean bindHome) {
        var friendships = NpcFriendshipDataManager.get(level);
        var spouse = friendships.spouseOwner(npc);
        if (spouse == null) return null;
        var farm = friendships.marriageFarm(level, spouse, npc, bindHome);
        return ofResident(level, farm, spouse);
    }

    public static SpouseResidence ofResident(ServerLevel level, FarmInstance farm, UUID spouse) {
        if (farm == null || !farm.isFarmer(spouse)) return null;
        if (farm.getOwnerUUID().equals(spouse))
            return farm.farmhouseFrontDoor() != null && FarmhouseUpgrades.get(level.getServer()).tier(farm.getInstanceId()) >= 1
                    ? main(farm) : null;
        var data = BuildingWorldData.get(level.getServer());
        var house = data.cabinFor(farm.getInstanceId(),spouse);
        if (house == null || !CabinRoom.doorAvailable(data,house) || data.cabinUnfinished(house.id())) return null;
        var room = data.cabinRoom(house.id());
        return room != null && room.tier() >= 1 ? new SpouseResidence(farm,house,room) : null;
    }

    public static SpouseResidence interiorAt(ServerLevel level,FarmInstance farm,BlockPos actor) {
        if (FarmhouseInterior.contains(farm,actor)) return main(farm);
        var buildings = BuildingWorldData.get(level.getServer());
        var room = buildings.cabinRoomAt(actor);
        if (room == null) return null;
        for (var house : buildings.cabins(farm.getInstanceId()))
            if (room.equals(buildings.cabinRoom(house.id()))) return new SpouseResidence(farm,house,room);
        return null;
    }

    public UUID id() { return cabin == null ? farm.getInstanceId() : building.id(); }

    BlockPos position(BlockPos local) {
        return cabin == null ? FarmhouseInterior.position(farm,local) : cabin.origin().offset(local);
    }
    public BlockPos position(int x,int y,int z) { return position(new BlockPos(x,y,z)); }
    public Direction interiorFacing(Direction local) { return rotation().rotate(local); }

    BlockPos localPosition(BlockPos world) {
        return cabin == null ? FarmhouseInterior.local(farm, world) : world.subtract(cabin.origin());
    }

    public boolean hasChildFloor(ServerLevel level,BlockPos feet) {
        var local = localPosition(feet);
        var homes = FarmhouseUpgrades.get(level.getServer());
        int layout = cabin == null ? homes.layout(id()) : cabin.tier();
        int flags = cabin == null ? homes.renovations(id()) : cabin.flags();
        if (FarmhouseFloorPlan.authoredSurface(level,local.below(),layout,flags,true)) return true;
        return local.getY()==1 && local.getX()>=29 && local.getX()<35 && local.getZ()>0 && local.getZ()<8
                && !installed(level).isEmpty();
    }
    public BlockPos cribPosition() { return position(FarmhouseFloorPlan.CRIB_MAIN); }
    public boolean contains(BlockPos actor) {
        return cabin == null ? FarmhouseInterior.contains(farm,actor) : cabin.bounds().contains(actor);
    }
    public BlockPos porch() {
        var door = cabin == null ? farm.farmhouseFrontDoor() : CabinRoom.outside(building);
        return door.relative(porchFacing());
    }
    /** The porch cell, or null while the farmhouse front door cannot be resolved (an uninitialized or unsupported farm). */
    public BlockPos porchOrNull() {
        var door = cabin == null ? farm.farmhouseFrontDoor() : CabinRoom.outside(building);
        return door == null ? null : door.relative(porchFacing());
    }
    public Direction porchFacing() {
        return cabin == null ? (farm.westFacingHouse() ? Direction.WEST : Direction.SOUTH) : building.facing();
    }

    public BlockPos porchStandingSpot() {
        var facing = porchFacing();
        if (cabin != null) return CabinRoom.porchStandingSpot(building);
        return farm.farmhouseFrontDoor().relative(facing,2).relative(facing.getCounterClockWise(),2);
    }

    Rotation rotation() { return cabin == null ? FarmhouseInterior.rotation(farm) : Rotation.NONE; }
    String installed(ServerLevel level) {
        return cabin == null ? FarmhouseUpgrades.get(level.getServer()).installedRoom(id()) : cabin.spouseRoom();
    }
    long[] taken(ServerLevel level,String npc) {
        return cabin == null ? FarmhouseUpgrades.get(level.getServer()).takenRoomFurniture(id(),npc)
                : BuildingWorldData.get(level.getServer()).takenCabinFurniture(cabin,npc);
    }
    void rememberTaken(ServerLevel level,String npc,long[] taken) {
        if (cabin == null) FarmhouseUpgrades.get(level.getServer()).recordTakenRoomFurniture(id(),npc,taken);
        else BuildingWorldData.get(level.getServer()).rememberCabinFurniture(cabin,npc,taken);
    }
    void installed(ServerLevel level,String npc) {
        if (cabin == null) FarmhouseUpgrades.get(level.getServer()).setInstalledRoom(id(),npc);
        else BuildingWorldData.get(level.getServer()).setCabinSpouseRoom(id(),npc,cabin.open());
    }
    public boolean hasRescuedFrogHabitat(ServerLevel level) {
        return "sebastian_frog".equals(installed(level));
    }

    public boolean installRescuedFrogHabitat(ServerLevel level) {
        String room = installed(level);
        return "sebastian_frog".equals(room) || ("sebastian".equals(room)
                && FarmhouseFloorPlan.changeSpouseRoom(level, this, "sebastian_frog"));
    }

    public boolean prepare(ServerLevel level) {
        return cabin == null ? FarmhouseInterior.prepare(level,farm) : FarmhouseInterior.prepareCabin(level,this);
    }
}
