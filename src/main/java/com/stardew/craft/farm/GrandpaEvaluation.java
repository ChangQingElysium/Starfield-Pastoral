package com.stardew.craft.farm;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.pet.PetWorldData;
import com.stardew.craft.player.HatShopAchievements;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.sewer.SewerService;
import net.minecraft.server.level.ServerPlayer;

/** Utility.getGrandpaScore evaluates the host's permanent progression. */
public final class GrandpaEvaluation {
    public static final String FIRST_VISIT = "558291";

    public static final String REEVALUATION = "558292";
    public static final String LIGHT_CANDLES = "2146991";

    public static boolean isDream(String event) { return FIRST_VISIT.equals(event) || REEVALUATION.equals(event); }
    public static boolean isFamilyEvent(String event) { return isDream(event) || LIGHT_CANDLES.equals(event); }

    private GrandpaEvaluation() {}

    public static boolean firstVisitDue(ServerPlayer player) {
        if (com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() < 3
                || player.level().dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) return false;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && !farm.receivedGrandpaEvaluation() && farm.getOwnerUUID().equals(player.getUUID())
                && FarmhouseInterior.contains(farm, player.blockPosition());
    }

    public static boolean reevaluationDue(ServerPlayer player) {
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        if (clock.getCurrentYear() < 3 || clock.getCurrentTime() < 360 || clock.getCurrentTime() > 380
                || player.level().dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) return false;
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.grandpaReevaluation() && farm.getOwnerUUID().equals(player.getUUID())
                && FarmhouseInterior.contains(farm, player.blockPosition());
    }

    public static boolean dreamDue(ServerPlayer player, String id) {
        return FIRST_VISIT.equals(id) ? firstVisitDue(player) : REEVALUATION.equals(id) && reevaluationDue(player);
    }

    public static boolean candlesDue(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.getOwnerUUID().equals(player.getUUID()) && GrandpaShrine.site(farm) != null
                && farm.grandpaCandles() == 0 && !farm.grandpaReevaluation()
                && com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() >= 3;
    }

    public static void enterHouse(ServerPlayer player) {
        String dream = firstVisitDue(player) ? FIRST_VISIT : reevaluationDue(player) ? REEVALUATION : null;
        if (dream == null) return;
        com.stardew.craft.cutscene.server.WakeUpEventQueueData.get(player.serverLevel()).enqueueUnique(player.getUUID(), dream);
        com.stardew.craft.cutscene.server.WakeUpEventScheduler.dispatchNext(player);
    }

    public static int candles(ServerPlayer owner, FarmInstance farm) {
        return candlesForScore(score(owner, farm));
    }

    static int candlesForScore(int score) {
        if (score >= 12) return 4;
        if (score >= 8) return 3;
        if (score >= 4) return 2;
        return 1;
    }

    static int score(ServerPlayer owner, FarmInstance farm) {
        var data = PlayerDataManager.getPlayerData(owner);
        long earnings = data.getTotalMoneyEarned();
        int points = 0;
        for (int threshold : new int[]{50_000, 100_000, 200_000, 300_000, 500_000})
            if (earnings >= threshold) points++;
        if (earnings >= 1_000_000) points += 2;
        for (int achievement : new int[]{5, 26, 34})
            if (HatShopAchievements.earned(data, achievement)) points++;
        if (data.hasMailFlag(CCStoryFlags.HAS_SKULL_KEY)) points++;
        if (SewerService.hasRustyKey(data)) points++;
        if (EventSeenData.get(owner.serverLevel()).hasSeen(owner.getUUID(), "191393")) points += 3;
        else if (data.hasMailFlag("ccBoilerRoom") && data.hasMailFlag("ccCraftsRoom")
                && data.hasMailFlag("ccPantry") && data.hasMailFlag("ccFishTank")
                && data.hasMailFlag("ccVault") && data.hasMailFlag("ccBulletin")) points++;
        var social = NpcFriendshipDataManager.get(owner.serverLevel());
        String partner = social.committedPartner(owner.getUUID());
        if (partner != null && social.get(owner.getUUID(), partner).isMarried()
                && FarmhouseUpgrades.get(owner.server).tier(farm.getInstanceId()) >= 2) points++;
        long friends = social.getPointsForPlayer(owner.getUUID()).values().stream()
                .filter(value -> value >= 1975 && value <= 999999).count();
        if (friends >= 5) points++;
        if (friends >= 10) points++;
        int skillLevels = 0;
        for (SkillType skill : SkillType.values()) skillLevels += data.getRawSkillLevel(skill);
        if (skillLevels >= 30) points++;
        if (skillLevels >= 50) points++;
        if (data.hasMailFlag("petLoveMessage") || PetWorldData.get(owner.server).loved(farm.getInstanceId())) points++;
        return points;
    }
}
