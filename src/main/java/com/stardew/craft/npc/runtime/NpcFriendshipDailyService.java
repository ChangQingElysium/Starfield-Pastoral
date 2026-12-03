package com.stardew.craft.npc.runtime;

import com.stardew.craft.api.v1.npc.StardewNpcProfiles;
import com.stardew.craft.npc.data.NpcDataRegistry;
import net.minecraft.server.level.ServerLevel;

/**
 * Source-parity friendship settlement for friendships and dating relationships.
 */
public final class NpcFriendshipDailyService {
    static final int DATABLE_DECAY_LIMIT = 2_000;
    static final int NON_DATABLE_DECAY_LIMIT = 2_500;

    private NpcFriendshipDailyService() {
    }

    public static void onNewDay(ServerLevel level, int previousDayKey, int newDayKey) {
        var valley = level.getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var friends = NpcFriendshipDataManager.get(level);
        var server = level.getServer();
        var participants = server.getPlayerList().getPlayers().stream().map(player -> player.getUUID())
                .collect(java.util.stream.Collectors.toSet());
        HouseholdChildren.get(server).settleDay(previousDayKey,participants);
        // Farmer.dayupdate ages existing topics before the morning's divorces and move-ins.
        NpcDialogueEventData.get(server).onNewDay();
        friends.settleDivorces(valley == null ? level : valley);
        if (valley != null) {
            var elliott = NpcRuntimeDataManager.get(valley).states().get("elliott");
            if (elliott != null && elliott.isHiddenOnDay(newDayKey)) NpcSpawnManager.hideForToday(valley, "elliott");
            SpouseAffection.newDay(valley,newDayKey);
        }
        friends.settleNewDay(
                previousDayKey,
                newDayKey / 7,
                NpcFriendshipDailyService::isKnownNpc,
                NpcInteractionService::isDatableNpc,
                NpcInteractionService::getMaxFriendshipPointsFor
        );
        if (valley != null) {
            for (var player : server.getPlayerList().getPlayers()) NpcMarriage.prepareNpcWeddingMorning(player);
        }
        friends.moveInRoommates(valley == null ? level : valley, newDayKey);
        // Restore the stand before the dawn schedule places its returning shopkeeper.
        if (valley != null) com.stardew.craft.shop.KrobusCashBoxBlock.refresh(valley);
    }

    static int calculateDailyFriendshipDelta(int points, boolean talkedYesterday, boolean datable, boolean dating) {
        if (talkedYesterday) {
            return 0;
        }
        // Farmer.resetFriendshipsForNewDay applies the dating penalty (-8) and normal decay (-2).
        if (dating) return points < NON_DATABLE_DECAY_LIMIT ? -10 : 0;
        int decayLimit = datable ? DATABLE_DECAY_LIMIT : NON_DATABLE_DECAY_LIMIT;
        return points < decayLimit ? -2 : 0;
    }

    private static boolean isKnownNpc(String npcId) {
        return StardewNpcProfiles.resolve(npcId).isPresent()
                || NpcDataRegistry.capabilities().containsKey(npcId);
    }
}
