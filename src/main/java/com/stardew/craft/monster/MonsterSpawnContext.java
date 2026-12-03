package com.stardew.craft.monster;

import com.stardew.craft.mining.MineFloorData;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MiningDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import java.util.UUID;

/** Snapshot of creation inputs, not a lookup against whichever player happens to be nearby later. */
public record MonsterSpawnContext(Source source, int floor, boolean bottomReached, UUID generation, int wing, int difficulty) {
    public enum Source { COMMAND, ORDINARY_MINE, SKULL_CAVERN, WORLD, OFFSPRING }
    public MonsterSpawnContext {
        if (floor < 1) throw new IllegalArgumentException("Monster source floor must be positive");
    }
    public MonsterSpawnContext(Source source, int floor, boolean bottomReached, UUID generation) {
        this(source,floor,bottomReached,generation,0);
    }
    public MonsterSpawnContext(Source source, int floor, boolean bottomReached, UUID generation, int wing) {
        this(source, floor, bottomReached, generation, wing, 0);
    }
    public static MonsterSpawnContext capture(ServerLevel level, Source source, int floor) {
        boolean bottom = level.getServer().getPlayerList().getPlayers().stream()
                .anyMatch(p -> MiningDataManager.getPlayerData(p).getMaxFloorReached() >= 120);
        return new MonsterSpawnContext(source, Math.max(1, floor), bottom, null);
    }
    public static MonsterSpawnContext mine(ServerLevel level, int floor, MineFloorData data) {
        return mine(level,MineFloorAddress.normal(floor),data);
    }
    public static MonsterSpawnContext mine(ServerLevel level, MineFloorAddress address, MineFloorData data) {
        boolean bottom = address.party(level).stream()
                .anyMatch(p -> MiningDataManager.getPlayerData(p).getMaxFloorReached() >= 120);
        int floor=address.number();
        return new MonsterSpawnContext(floor > 120 ? Source.SKULL_CAVERN : Source.ORDINARY_MINE, floor, bottom,
                data.generationId(), address.wing(), data.difficulty());
    }
    public MineFloorAddress address() { return new MineFloorAddress(wing,floor); }
    public boolean isOnFloor(BlockPos pos) { return address().equals(MineFloorAddress.at(pos)); }
    public MonsterSpawnContext offspring() {
        return new MonsterSpawnContext(Source.OFFSPRING, floor, bottomReached, generation, wing, difficulty);
    }
    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("Source", source.name()); tag.putInt("Floor", floor); tag.putBoolean("BottomReached", bottomReached);
        if (generation != null) tag.putUUID("Generation", generation);
        if (wing != 0) tag.putInt("Wing", wing);
        if (difficulty > 0) tag.putInt("Difficulty", difficulty);
        return tag;
    }
    public static MonsterSpawnContext load(CompoundTag tag) {
        return new MonsterSpawnContext(Source.valueOf(tag.getString("Source")), tag.getInt("Floor"),
                tag.getBoolean("BottomReached"), tag.hasUUID("Generation") ? tag.getUUID("Generation") : null,
                tag.getInt("Wing"), tag.getInt("Difficulty"));
    }
}
