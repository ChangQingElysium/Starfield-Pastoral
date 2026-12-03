package com.stardew.craft.communitycenter.quarry;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerPlayer;

public final class QuarryBridge {
    public static final String JUNIMO = "quarry_bridge_junimos";
    public static final String JOJA = "quarry_bridge_joja";
    private static final String REPAIR_DAY = "QuarryBridgeRepairDay";
    private static final String JOJA_CREW = "QuarryBridgeJojaCrew";

    private QuarryBridge() {}

    public static void schedule(ServerPlayer player, boolean joja) {
        var data = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        if (data.getStat(REPAIR_DAY) > 0) return;
        data.setStat(REPAIR_DAY, StardewTimeManager.get().getAbsoluteDay() + 1);
        data.setStat(JOJA_CREW, joja ? 1 : 0);
    }

    public static String nightScene(ServerPlayer player, int morning) {
        var data = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        if (data.getStat(REPAIR_DAY) != morning) return "";
        return data.getStat(JOJA_CREW) == 1 ? JOJA : JUNIMO;
    }

    public static boolean isScene(String id) {
        return JUNIMO.equals(id) || JOJA.equals(id);
    }

    public static boolean open(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(CommunityCenterOwnership.key(player.getUUID()));
        return data.hasMailFlag(CCStoryFlags.CC_CRAFTS_ROOM);
    }
}
