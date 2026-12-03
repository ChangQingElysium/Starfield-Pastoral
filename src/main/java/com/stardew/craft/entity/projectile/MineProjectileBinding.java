package com.stardew.craft.entity.projectile;

import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.monster.MonsterSpawnContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** A shot stays with its original physical room after the shooter is gone. */
record MineProjectileBinding(MineFloorAddress room, UUID generation) {
    static MineProjectileBinding from(MonsterSpawnContext context) {
        return context.generation() == null ? null : new MineProjectileBinding(context.address(), context.generation());
    }

    static MineProjectileBinding load(CompoundTag tag, BlockPos position) {
        if (!tag.getBoolean("MineOwned")) return null;
        // Before the wing was saved, the entity's position was the only record of it.
        int wing = tag.contains("MineWing") ? tag.getInt("MineWing") : MineFloorAddress.at(position).wing();
        return new MineProjectileBinding(new MineFloorAddress(wing, tag.getInt("MineFloor")),
                tag.hasUUID("MineGeneration") ? tag.getUUID("MineGeneration") : null);
    }

    void save(CompoundTag tag) {
        tag.putBoolean("MineOwned", true);
        tag.putInt("MineFloor", room.number());
        tag.putInt("MineWing", room.wing());
        if (generation != null) tag.putUUID("MineGeneration", generation);
    }

    boolean exists(ServerLevel level) {
        var floor = MineFloorDataManager.get(level).getFloorData(room);
        return floor != null && generation != null && generation.equals(floor.generationId());
    }
}
