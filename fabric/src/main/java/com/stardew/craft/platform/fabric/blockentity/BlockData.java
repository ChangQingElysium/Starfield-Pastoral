package com.stardew.craft.platform.fabric.blockentity;

import net.minecraft.nbt.CompoundTag;

public interface BlockData {
    static CompoundTag get(net.minecraft.world.level.block.entity.BlockEntity entity) {
        return ((BlockData) entity).stardewcraft$data();
    }

    CompoundTag stardewcraft$data();
}
