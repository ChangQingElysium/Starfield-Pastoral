package com.stardew.craft.minecart;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class MinecartRepair {
    public static final String JUNIMO = "minecart_repair_junimos";
    public static final String JOJA = "minecart_repair_joja";
    public static final BlockPos WATCH = new BlockPos(127, 64, 28);
    public static final BlockPos POWER_UNIT = new BlockPos(124, 64, 25);
    private static final String MORNING = "MinecartRepairDay";
    private static final String CREW = "MinecartRepairJojaCrew";

    private MinecartRepair() {}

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
        return data.hasMailFlag(CCStoryFlags.CC_BOILER_ROOM);
    }
}
