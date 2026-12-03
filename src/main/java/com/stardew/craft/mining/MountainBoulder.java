package com.stardew.craft.mining;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerPlayer;

/** The stream is a farm unlock; opening the public mine entrance is a separate calendar event. */
public final class MountainBoulder {
    public static final String JUNIMO = "mountain_boulder_junimos";
    public static final String JOJA = "mountain_boulder_joja";
    public static final int OPEN_CHANNEL_TICK = 126;
    private static final String MORNING = "MountainBoulderClearDay";
    private static final String CREW = "MountainBoulderJojaCrew";

    private MountainBoulder() {}

    private static PlayerStardewData owner(ServerPlayer player) {
        var id = FarmInstanceRegistry.get(player.server).getOwnerForPlayer(player.getUUID());
        return PlayerDataManager.getPlayerData(id == null ? player.getUUID() : id);
    }

    public static void schedule(ServerPlayer player, boolean joja) {
        var owner = owner(player);
        if (owner.getStat(MORNING) != 0) return;
        owner.setStat(MORNING, StardewTimeManager.get().getAbsoluteDay() + 1);
        owner.setStat(CREW, joja ? 1 : 0);
    }

    public static boolean cleared(ServerPlayer player) {
        var owner = owner(player);
        int due = owner.getStat(MORNING);
        return due == 0 ? owner.hasMailFlag(CCStoryFlags.CC_FISH_TANK)
                : StardewTimeManager.get().getAbsoluteDay() >= due;
    }

    public static String nightScene(ServerPlayer player, int day) {
        var owner = owner(player);
        if (owner.getStat(MORNING) != day) return "";
        return owner.getStat(CREW) == 1 ? JOJA : JUNIMO;
    }

    public static boolean isScene(String event) { return JUNIMO.equals(event) || JOJA.equals(event); }
}
