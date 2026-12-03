package com.stardew.craft.mining;

import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Farm-specific mine difficulty and elevator progress; the two lobbies remain shared. */
public final class DangerousMines {
    private DangerousMines() {}

    public enum Kind {
        MINES("MINE_HARD", 0),
        SKULL("SC_HARD", SkullCavernRuntime.LOBBY);

        private final String rule;
        private final int lobby;

        Kind(String rule, int lobby) {
            this.rule = rule;
            this.lobby = lobby;
        }

        static Kind at(int floor) { return floor > 120 ? SKULL : MINES; }
    }

    private static int today() { return StardewTimeManager.get().getAbsoluteDay(); }

    private static UUID selectedFarm(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.isFarmer(player.getUUID()) ? farm.getInstanceId() : null;
    }

    /** The owner of a generated wing also owns its shared island discoveries, including bomb drops. */
    public static FarmInstance farmAt(ServerLevel level, BlockPos pos) {
        if (level.dimension() != ModMiningDimensions.STARDEW_MINING) return null;
        UUID id = DangerousMineData.get(level.getServer()).owner(MineFloorAddress.at(pos).wing());
        return id == null ? null : FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id);
    }

    static List<ServerPlayer> party(MinecraftServer server, int wing) {
        UUID owner = DangerousMineData.get(server).owner(wing);
        return owner == null ? List.of() : server.getPlayerList().getPlayers().stream()
                .filter(player -> owner.equals(selectedFarm(player))).toList();
    }

    static DangerousMineData.FarmMines stateFor(ServerPlayer player) {
        UUID farm = selectedFarm(player);
        return farm == null ? null : DangerousMineData.get(player.server).farm(farm);
    }

    public static MineFloorAddress destination(ServerPlayer player, int floor) {
        if (floor <= 0) return MineFloorAddress.normal(floor);
        return destination(stateFor(player), floor, today());
    }

    static MineFloorAddress destination(DangerousMineData.FarmMines farm, int floor, int day) {
        return farm != null && (farm.state(Kind.at(floor)).difficulty(day) > 0
                || floor == MineChallengeShrine.FLOOR && farm.mines().shrineRevealed())
                ? new MineFloorAddress(farm.wing(), floor) : MineFloorAddress.normal(floor);
    }

    static int difficulty(ServerLevel level, MineFloorAddress floor) {
        if (floor.wing() == 0 || floor.number() <= 0) return 0;
        var data = DangerousMineData.get(level.getServer());
        var farm = data.farm(data.owner(floor.wing()));
        return farm == null ? 0 : farm.state(Kind.at(floor.number())).difficulty(today());
    }

    public static boolean canUseRoom(ServerPlayer player, MineFloorAddress floor) {
        if (!destination(player, floor.number()).equals(floor)) return false;
        if (floor.wing() == 0) return true;
        var generation = MineFloorDataManager.get(player.serverLevel()).getFloorData(floor);
        return generation != null && generation.difficulty() == difficulty(player.serverLevel(), floor);
    }

    public static int elevatorDepth(ServerPlayer player) {
        var farm = stateFor(player);
        int normalDepth = MiningDataManager.getPlayerData(player).getMaxFloorReached();
        return elevatorDepth(farm, normalDepth, today());
    }

    public static boolean recordsPersonalDepth(ServerPlayer player, int floor) {
        if (floor <= 0 || floor > 120) return true;
        var farm = stateFor(player);
        return farm == null || !farm.mines().inChallenge(today());
    }

    static int elevatorDepth(DangerousMineData.FarmMines farm, int normalDepth, int day) {
        return farm != null && farm.mines().inChallenge(day) ? farm.mines().orderDepth() : normalDepth;
    }

    public static boolean mayStart(MinecraftServer server, UUID farm, List<String> rules) {
        for (var kind : Kind.values()) {
            if (!rules.contains(kind.rule)) continue;
            var data = DangerousMineData.get(server);
            var state = data.farm(farm);
            if (!data.hasRoom(farm) || (state != null && state.state(kind).inChallenge(today()))) return false;
        }
        return true;
    }

    public static void onAccepted(MinecraftServer server, UUID farmId, List<String> rules, int dueDay) {
        for (var kind : Kind.values()) {
            if (!rules.contains(kind.rule)) continue;
            var data = DangerousMineData.get(server);
            var farm = data.allocate(farmId);
            farm.state(kind).start(dueDay);
            data.setDirty();
            var mine = server.getLevel(ModMiningDimensions.STARDEW_MINING);
            if (mine == null) continue;
            for (var player : List.copyOf(mine.players())) {
                int floor = MineFloorAddress.at(player.blockPosition()).number();
                if (floor > 0 && Kind.at(floor) == kind && farmId.equals(selectedFarm(player))) {
                    returnToLobby(player, floor);
                }
            }
        }
    }

    public static boolean recordArrival(ServerPlayer player, MineFloorAddress room) {
        if (!canUseRoom(player, room)) return false;
        if (room.wing() == 0) return true;
        var data = DangerousMineData.get(player.server);
        var kind = Kind.at(room.number());
        var state = data.farm(data.owner(room.wing())).state(kind);
        int day = today();
        if (state.inChallenge(day) && state.reach(room.number())) data.setDirty();
        if (room.number() == MineChallengeShrine.FLOOR && state.difficulty(day) > 0
                && player.level().dimension() == ModMiningDimensions.STARDEW_MINING
                && MineFloorAddress.at(player.blockPosition()).equals(room)) {
            com.stardew.craft.player.HatShopAchievements.reachedDangerousMineBottom(player);
            if (state.unlockShrine(day + 1)) data.setDirty();
            MineChallengeShrine.refresh(player.serverLevel(), room, state);
        }
        return true;
    }

    public static boolean countsForOrder(ServerPlayer player, MineFloorAddress room, List<String> rules) {
        if (!rules.contains(Kind.at(room.number()).rule)) return true;
        var farm = stateFor(player);
        return farm != null && room.wing() == farm.wing() && farm.state(Kind.at(room.number())).inChallenge(today());
    }

    public static void onCompleted(MinecraftServer server, UUID farmId, List<String> rules) {
        var data = DangerousMineData.get(server);
        var farm = data.farm(farmId);
        if (farm == null) return;
        for (var kind : Kind.values()) {
            if (!rules.contains(kind.rule)) continue;
            var state = farm.state(kind);
            state.finish(today());
            if (kind == Kind.SKULL) state.unlockShrine(today());
            data.setDirty();
        }
    }

    public static void onNewDay(MinecraftServer server, int day) {
        DangerousMineData.get(server).advanceDay(day);
        var mine = server.getLevel(ModMiningDimensions.STARDEW_MINING);
        if (mine != null) checkOccupants(mine);
    }

    static void checkOccupants(ServerLevel mine) {
        for (var player : List.copyOf(mine.players())) {
            var room = MineFloorAddress.at(player.blockPosition());
            if (room.number() > 0 && !canUseRoom(player, room)) returnToLobby(player, room.number());
        }
    }

    public static void returnToLobby(ServerPlayer player, int floor) {
        var level = player.serverLevel();
        var kind = Kind.at(floor);
        player.stopUsingItem();
        player.closeContainer();
        if (kind == Kind.SKULL) SkullCavernSessionManager.onPlayerLeave(player, level);
        MiningCoordinates.teleportPlayerToFloor(player, level, kind.lobby);
    }
}
