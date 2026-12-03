package com.stardew.craft.greenhouse;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.network.overnight.OvernightSettlementTracker;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.UUID;

/** The farm regains its entrance when the overnight repair completes, including unattended farms. */
public final class GreenhouseRepair {
    public static final String JUNIMO = "greenhouse_repair_junimos";
    public static final String JOJA = "greenhouse_repair_joja";
    public static final String ANCHOR = "greenhouse_repair";
    public static final int INSTALL_TICK = 138;
    private static final String MORNING = "GreenhouseRepairDay";
    private static final String CREW = "GreenhouseRepairJojaCrew";
    private static final String RELEASED = "GreenhouseRepairReleased";

    private GreenhouseRepair() {}

    public static void schedule(ServerPlayer player, boolean joja) {
        UUID owner = CommunityCenterOwnership.key(player.getUUID());
        var data = PlayerDataManager.getPlayerData(owner);
        if (data.getStat(MORNING) != 0) return;
        data.setStat(MORNING, StardewTimeManager.get().getAbsoluteDay() + 1);
        data.setStat(CREW, joja ? 1 : 0);
    }

    public static String nightScene(ServerPlayer player, int day) {
        var level = player.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (level == null || farm == null || !farm.isInitialized()
                || GreenhouseBuildings.findForFarm(level, farm.getInstanceId()) != null) return "";
        var data = PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        if (data.getStat(MORNING) != day || data.getStat(RELEASED) != 0) return "";
        return data.getStat(CREW) == 1 ? JOJA : JUNIMO;
    }

    public static boolean isScene(String id) {
        return JUNIMO.equals(id) || JOJA.equals(id);
    }

    public static boolean canInstall(ServerLevel level, UUID owner) {
        var data = PlayerDataManager.getPlayerData(owner);
        int due = data.getStat(MORNING);
        if (due > 0) return data.getStat(RELEASED) == due || due < StardewTimeManager.get().getAbsoluteDay();
        return data.hasMailFlag(CCStoryFlags.CC_PANTRY) || CommunityCenterSavedData.get(level).isAreaComplete(owner, 0);
    }

    public static void finish(ServerLevel level, UUID owner) {
        if (level == null || owner == null) return;
        var data = PlayerDataManager.getPlayerData(owner);
        int due = data.getStat(MORNING);
        if (due <= 0 || due > StardewTimeManager.get().getAbsoluteDay()
                || GreenhouseManager.get(level).isRepairedForPlayer(owner)) return;
        var farm = FarmInstanceRegistry.get(level.getServer()).getFarm(owner);
        if (farm != null && farm.isInitialized()) GreenhouseManager.get(level).repairForPlayer(level, owner);
        data.setStat(RELEASED, due);
    }

    public static void finishUnwatched(ServerLevel level, int morning) {
        var server = level.getServer();
        for (var farm : FarmInstanceRegistry.get(server).getAllFarms()) {
            UUID owner = farm.getOwnerUUID();
            int due = PlayerDataManager.getPlayerData(owner).getStat(MORNING);
            if (due <= 0 || due > morning || GreenhouseManager.get(level).isRepairedForPlayer(owner)) continue;
            boolean viewer = server.getPlayerList().getPlayers().stream()
                    .filter(p -> Objects.equals(owner, CommunityCenterOwnership.key(p.getUUID())))
                    .map(OvernightSettlementTracker::peekPendingSettlement)
                    .anyMatch(p -> p != null && isScene(p.context().greenhouseScene()));
            if (!viewer) finish(level, owner);
        }
    }
}
