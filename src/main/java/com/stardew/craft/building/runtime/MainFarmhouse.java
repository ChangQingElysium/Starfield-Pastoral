package com.stardew.craft.building.runtime;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** A farm has one fixed main house. Cabins and movable prefabs retain their own building identities. */
public record MainFarmhouse(UUID farmId, BlockPos frontDoor, BlockPos interiorOrigin, boolean westFacing) {
    public MainFarmhouse {
        frontDoor = frontDoor.immutable();
        interiorOrigin = interiorOrigin.immutable();
    }

    public MainFarmhouse(UUID farmId, BlockPos frontDoor, BlockPos interiorOrigin) {
        this(farmId,frontDoor,interiorOrigin,false);
    }

    boolean overlaps(BuildingBounds other) {
        var exterior = westFacing ? new BuildingBounds(frontDoor.offset(-3,-1,-10),frontDoor.offset(12,15,8)) : new BuildingBounds(frontDoor.offset(-13,-1,-11), frontDoor.offset(8,15,4));
        var interior = westFacing ? new BuildingBounds(interiorOrigin.offset(-29,-9,-15),interiorOrigin.offset(21,12,62)) : new BuildingBounds(interiorOrigin.offset(-15,-9,-20), interiorOrigin.offset(62,12,30));
        return exterior.intersects(other) || interior.intersects(other);
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putUUID("Farm", farmId);
        tag.putBoolean("WestFacing",westFacing);
        tag.putLong("FrontDoor", frontDoor.asLong());
        tag.putLong("InteriorOrigin", interiorOrigin.asLong());
        return tag;
    }

    static MainFarmhouse load(CompoundTag tag) {
        return new MainFarmhouse(tag.getUUID("Farm"), BlockPos.of(tag.getLong("FrontDoor")),
                BlockPos.of(tag.getLong("InteriorOrigin")),tag.getBoolean("WestFacing"));
    }
}
