package com.stardew.craft.communitycenter.reward;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Dispatches per-area completion rewards for a specific player after the
 * corresponding CC area is marked complete.
 * <p>
 * SDV parity: {@code CommunityCenter.answerLetter*} / area-specific mail triggers
 * (see StardewValley.Locations/CommunityCenter.cs:737–745).
 * <p>
 * Willy presents the Fish Tank reward in Mountain event 404798.
 */
public final class AreaRewardDispatcher {

    private AreaRewardDispatcher() {}

    public static void onAreaComplete(ServerPlayer player, int areaId, ServerLevel level) {
        if (areaId == 5) BulletinReward.onAreaComplete(player);
    }
}
