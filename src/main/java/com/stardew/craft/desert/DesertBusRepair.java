package com.stardew.craft.desert;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class DesertBusRepair {
    public static final String JUNIMO = "desert_bus_repair_junimos";
    public static final String JOJA = "desert_bus_repair_joja";
    public static final BlockPos BUS = new BlockPos(-60, 64, -65);
    public static final BlockPos WATCH = new BlockPos(-57, 64, -57);
    private static final String MORNING = "DesertBusRepairDay";
    private static final String CREW = "DesertBusRepairJojaCrew";

    private DesertBusRepair() {}

    public static void schedule(ServerPlayer player, boolean joja) {
        var data = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        if (data.getStat(MORNING) != 0) return;
        data.setStat(MORNING, StardewTimeManager.get().getAbsoluteDay() + 1);
        data.setStat(CREW, joja ? 1 : 0);
    }

    public static String nightScene(ServerPlayer player, int day) {
        var data = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        if (data.getStat(MORNING) != day) return "";
        return data.getStat(CREW) == 1 ? JOJA : JUNIMO;
    }

    public static boolean isScene(String id) {
        return JOJA.equals(id) || JUNIMO.equals(id);
    }

    public static boolean operational(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        return data.hasMailFlag(CCStoryFlags.CC_VAULT);
    }
}
