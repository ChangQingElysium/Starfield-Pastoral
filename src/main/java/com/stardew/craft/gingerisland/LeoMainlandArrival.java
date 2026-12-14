package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Event.end Leo requests a move now; its host mail becomes current the following morning. */
public final class LeoMainlandArrival {
    private static final String MOVED = "leoMoved";
    private LeoMainlandArrival() {}

    public static boolean hasDeparted(ServerLevel level) {
        return moved(level, true);
    }

    public static boolean hasMovedIn(ServerLevel level) {
        return moved(level, false);
    }

    /** For one farm's own island copy. */
    public static boolean hasDeparted(ServerLevel level, java.util.UUID farm) {
        return moved(level, java.util.Optional.of(farm), true);
    }

    public static boolean hasMovedIn(ServerLevel level, java.util.UUID farm) {
        return moved(level, java.util.Optional.of(farm), false);
    }

    private static boolean moved(ServerLevel level, boolean includeTomorrow) {
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley == null) return false;
        return moved(level, IslandWeather.host(valley, WillyDockLanding.FEET), includeTomorrow);
    }

    private static boolean moved(ServerLevel level, java.util.Optional<java.util.UUID> farm, boolean includeTomorrow) {
        return farm
                .map(id -> FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id))
                .filter(java.util.Objects::nonNull)
                .map(host -> PlayerDataManager.getPlayerData(host.getOwnerUUID()))
                .map(data -> data.hasMailFlag(MOVED) || (includeTomorrow ? data.hasMailFlagForTomorrow(MOVED)
                        : data.isQueuedMailFlagDue(MOVED, StardewTimeManager.get().getAbsoluteDay()))).orElse(false);
    }

    static void finish(ServerPlayer player) {
        var level = player.serverLevel();
        var host = IslandWeather.host(level, WillyDockLanding.FEET)
                .map(id -> FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id));
        if (host.isEmpty() || hasDeparted(level)) return;
        int day = StardewTimeManager.get().getAbsoluteDay();
        for (var id : host.get().getAllFarmers()) {
            var data = PlayerDataManager.getPlayerData(id);
            data.addMailFlagForTomorrow(MOVED, day);
            var online = player.server.getPlayerList().getPlayer(id);
            if (online != null) PlayerDataEventHandler.syncPlayerData(online, data);
        }
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
        if (!NpcSpawnManager.snapNpcToCurrentSchedule(level, "leo")) NpcSpawnManager.forceSpawnNpc("leo");
    }
}
