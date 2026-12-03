package com.stardew.craft.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Separates the displayed mine level from the physical room and its saved generation. */
public record MineFloorAddress(int wing, int number) {
    private static final int WING_SPACING = 1024;
    private static final int WORLD_LIMIT = 29_999_984;
    static final int MAX_WING = WORLD_LIMIT / WING_SPACING;

    public MineFloorAddress {
        if (wing < 0 || wing > MAX_WING || number < SkullCavernRuntime.LOBBY) {
            throw new IllegalArgumentException("Invalid mine floor: " + wing + "/" + number);
        }
    }

    public static MineFloorAddress normal(int number) {
        return new MineFloorAddress(0, number);
    }

    public static MineFloorAddress at(BlockPos pos) {
        int wing = Math.max(0, Math.floorDiv(pos.getX() + WING_SPACING / 2, WING_SPACING));
        return new MineFloorAddress(Math.min(MAX_WING, wing), OrdinaryMineRuntime.floorAt(pos));
    }

    public int x() {
        return wing * WING_SPACING;
    }

    public MineFloorAddress onFloor(int floor) {
        return new MineFloorAddress(wing, floor);
    }

    public List<ServerPlayer> party(ServerLevel level) {
        if (wing == 0) return level.getServer().getPlayerList().getPlayers().stream()
                .filter(player -> player.serverLevel() != level || at(player.blockPosition()).wing() == 0).toList();
        return DangerousMines.party(level.getServer(), wing);
    }

    String savedKey() {
        return wing == 0 ? Integer.toString(number) : wing + "/" + number;
    }

    static MineFloorAddress fromSavedKey(String key) {
        int separator = key.indexOf('/');
        return separator < 0 ? normal(Integer.parseInt(key))
                : new MineFloorAddress(Integer.parseInt(key.substring(0,separator)), Integer.parseInt(key.substring(separator+1)));
    }
}
