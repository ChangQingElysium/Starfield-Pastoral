package com.stardew.craft.npc.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.RequestNpcFriendshipOverviewPayload;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class NpcMarriage {
    public static final String CEREMONY = "npc_wedding";

    private NpcMarriage() {}

    public static boolean canInviteRoommate(ServerPlayer player) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var state = data.get(player.getUUID(), "krobus");
        return state != null && state.points() >= 2500 && !data.hasCommitment(player.getUUID()) && hasUpgradedHome(player);
    }

    public static boolean hasUpgradedHome(ServerPlayer player) {
        return proposalHome(player) != null;
    }

    static FarmInstance proposalHome(ServerPlayer player) {
        var farms = FarmInstanceRegistry.get(player.server);
        var home = farms.getFarmForPlayer(player.getUUID());
        if (home == null || !home.isFarmer(player.getUUID())
                || farms.getPendingDebugFarmDeletions().contains(home.getInstanceId())) return null;
        return FarmhouseUpgrades.get(player.server).residentTier(player.server, player.getUUID(), home) >= 1 ? home : null;
    }

    static int nextWeddingDay(ServerPlayer player) {
        int date = StardewTimeManager.get().getAbsoluteDay() + 3;
        while (!allowsWedding(player, date)) date++;
        return date;
    }

    static boolean allowsWedding(ServerPlayer player, int date) {
        int season = ((date - 1) / 28) % 4;
        int day = (date - 1) % 28 + 1;
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        return !FestivalService.isFestivalDay(day, season) && (season != 1 || valley == null
                || day != WeatherManager.greenRainDay(valley.getSeed(), (date - 1) / 112 + 1));
    }

    public static BlockPos weddingReturnPoint(ServerPlayer player) {
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        var friendships = NpcFriendshipDataManager.get(player.serverLevel());
        var home = friendships.farmers().commitment(player.getUUID()) != null
                ? FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID())
                : friendships.marriageFarm(player.serverLevel(), player.getUUID(), friendships.committedPartner(player.getUUID()));
        return home != null && valley != null ? home.weddingReturnPoint(valley, player.getUUID()) : null;
    }

    /** Game1.getAvailableWeddingEvent registers an online couple before the first scene command. */
    public static boolean beginPlayerCeremony(ServerPlayer proposer, ServerPlayer recipient) {
        var pairs = NpcFriendshipDataManager.get(proposer.serverLevel()).farmers();
        var pair = pairs.between(proposer.getUUID(), recipient.getUUID());
        if (pair == null || !weddingDue(proposer)
                || !pairs.finish(proposer.getUUID(), StardewTimeManager.get().getAbsoluteDay())) return false;
        for (var newlywed : java.util.List.of(proposer, recipient)) {
            FamilyNight.checkFullHouse(newlywed);
            RequestNpcFriendshipOverviewPayload.sendOverviewTo(newlywed);
        }
        RequestNpcFriendshipOverviewPayload.refreshOpenMenus(proposer.server, proposer.getUUID(), recipient.getUUID());
        return true;
    }

    /** Register NPC spouses before the morning schedule is rebuilt. Keep the invitation until playback starts. */
    public static void prepareNpcWeddingMorning(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || !weddingDue(player)) return;
        if (NpcFriendshipDataManager.get(player.serverLevel()).committedPartner(player.getUUID()) == null) return;
        // Preparing an interior can flush saved data. Store the invitation before preparing the home.
        com.stardew.craft.cutscene.server.WakeUpEventQueueData.get(player.serverLevel()).enqueueUnique(player.getUUID(), CEREMONY);
        registerNpcWedding(player);
    }

    static boolean registerNpcWedding(ServerPlayer player) {
        var friendships = NpcFriendshipDataManager.get(player.serverLevel());
        var farmer = player.getUUID();
        String partner = friendships.committedPartner(farmer);
        var state = friendships.get(farmer, partner);
        if (state == null || state.isRoommate() || !friendships.finishWedding(farmer, StardewTimeManager.get().getAbsoluteDay())) return false;
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley != null) {
            var home = com.stardew.craft.farm.SpouseResidence.of(valley, partner);
            if (home != null) {
                if (valley.hasChunkAt(home.position(9, 1, 8))) home.prepare(valley);
                if (home.cabin() == null && SpousePatioScenery.hasLayout(partner)) SpousePatioScenery.refresh(valley, home.farm());
            }
            NpcScheduleRuntimeService.invalidateCache();
        }
        var topics = NpcDialogueEventData.get(player.server);
        topics.activate(farmer, "married_" + Character.toUpperCase(partner.charAt(0)) + partner.substring(1));
        if (!topics.activate(farmer, "married")) topics.activate(farmer, "married_twice");
        FamilyNight.checkFullHouse(player);
        RequestNpcFriendshipOverviewPayload.sendOverviewTo(player);
        RequestNpcFriendshipOverviewPayload.refreshOpenMenus(player.server, farmer);
        return true;
    }

    public static boolean beginNpcCeremony(ServerPlayer farmer) {
        var friends = NpcFriendshipDataManager.get(farmer.serverLevel());
        var npc = friends.committedPartner(farmer.getUUID());
        var state = friends.get(farmer.getUUID(), npc);
        if (state == null || !state.isMarried() || state.isRoommate()
                || state.weddingDay() != StardewTimeManager.get().getAbsoluteDay()) return false;
        state.beginCeremony();
        friends.setDirty();
        NpcDialogueEventData.get(farmer.server).replaceCurrentDialogue(farmer.getUUID(), npc, null);
        return true;
    }

    public static void leaveCeremony(net.minecraft.server.level.ServerLevel level, java.util.UUID farmer, String npc) {
        if (level == null) return;
        var state = NpcFriendshipDataManager.get(level).get(farmer,npc);
        if (state != null && state.celebratingOn(StardewTimeManager.get().getAbsoluteDay())
                && com.stardew.craft.farm.SpouseResidence.of(level,npc) != null)
            NpcSpawnManager.forceNpcToCurrentSchedule(level,npc);
    }

    /** A wedding already recorded at dawn may still be waiting behind another ceremony. */
    public static boolean canPlayQueuedWedding(ServerPlayer player) {
        var friends = NpcFriendshipDataManager.get(player.serverLevel());
        var state = friends.get(player.getUUID(), friends.committedPartner(player.getUUID()));
        if (state != null && state.isMarried())
            return !state.isRoommate() && state.weddingDay() == StardewTimeManager.get().getAbsoluteDay();
        return weddingDue(player);
    }

    public static boolean weddingDue(ServerPlayer player) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var state = data.get(player.getUUID(), data.committedPartner(player.getUUID()));
        int today = StardewTimeManager.get().getAbsoluteDay();
        var pair = data.farmers().commitment(player.getUUID());
        if (pair != null) return pair.proposer().equals(player.getUUID()) && !pair.married()
                && player.server.getPlayerList().getPlayer(pair.other(player.getUUID())) != null
                && pair.weddingDay() <= today && allowsWedding(player, today);
        return state != null && !state.isRoommate() && !state.isMarried() && state.weddingDay() <= today && allowsWedding(player, today);
    }
}
