package com.stardew.craft.minigame.rail;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

final class RailArcadeRecords extends SavedData {
    private final CompoundTag scores;

    private RailArcadeRecords(CompoundTag scores) {
        this.scores = scores;
    }

    static RailArcadeRecords get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(() -> new RailArcadeRecords(new CompoundTag()),
                        (data, registries) -> new RailArcadeRecords(data.getCompound("Scores").copy()))), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(() -> new RailArcadeRecords(new CompoundTag()),
                        (data, registries) -> new RailArcadeRecords(data.getCompound("Scores").copy()))),
                "stardew_rail_arcade");
    }

    int best(UUID player) { return scores.getInt(player.toString()); }

    void record(UUID player, int score) {
        if (score <= best(player)) return;
        scores.putInt(player.toString(), score);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.put("Scores", scores.copy());
        return tag;
    }
}
