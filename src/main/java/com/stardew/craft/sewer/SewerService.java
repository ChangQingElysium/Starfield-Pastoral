package com.stardew.craft.sewer;

import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.HouseholdFarmVisit;
import com.stardew.craft.farm.FarmInstanceRegistry;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.museum.MuseumDonationData;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

public final class SewerService {
    private static final int RUSTY_KEY_DONATION_THRESHOLD = 60;

    private SewerService() {
    }

    public static boolean hasRustyKey(PlayerStardewData data) {
        return data != null
            && (data.hasMailFlag(SewerStoryFlags.HAS_RUSTY_KEY)
                || data.hasSpecialItem(SewerStoryFlags.RUSTY_KEY_SPECIAL_ITEM));
    }

    public static boolean grantRustyKey(ServerPlayer player) {
        return grantRustyKey(player, true);
    }

    public static boolean grantRustyKey(ServerPlayer player, boolean notify) {
        if (player == null) {
            return false;
        }
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        boolean alreadyHadKey = hasRustyKey(data);
        if (!data.hasMailFlag(SewerStoryFlags.HAS_RUSTY_KEY)) {
            data.addMailFlag(SewerStoryFlags.HAS_RUSTY_KEY);
        }
        if (!data.hasSpecialItem(SewerStoryFlags.RUSTY_KEY_SPECIAL_ITEM)) {
            data.addSpecialItem(SewerStoryFlags.RUSTY_KEY_SPECIAL_ITEM);
        }
        PlayerDataManager.get().savePlayerData(player.getUUID(), data);
        PlayerDataEventHandler.syncPlayerData(player, data);

        if (notify && !alreadyHadKey) {
            player.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
            player.sendSystemMessage(Component.translatable("stardewcraft.item.rusty_key.obtained"));
            HoldUpItemPayload.sendTo(player, new ItemStack(ModItems.RUSTY_KEY.get()));
        }
        return !alreadyHadKey;
    }

    /** Farm/66 stores the key in the host's wallet; include offline farmhands in the saved award. */
    public static void grantFarmRustyKey(ServerPlayer viewer) {
        var farm = FarmInstanceRegistry.get(viewer.server).getFarmForPlayer(viewer.getUUID());
        var farmers = farm == null ? List.of(viewer.getUUID()) : farm.getAllFarmers();
        for (var farmer : farmers) syncKey(viewer, farmer);
    }

    private static void syncKey(ServerPlayer viewer, UUID farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        if (data.hasMailFlag(SewerStoryFlags.HAS_RUSTY_KEY)
                && data.hasSpecialItem(SewerStoryFlags.RUSTY_KEY_SPECIAL_ITEM)) return;
        data.addMailFlag(SewerStoryFlags.HAS_RUSTY_KEY);
        data.addSpecialItem(SewerStoryFlags.RUSTY_KEY_SPECIAL_ITEM);
        PlayerDataManager.get().savePlayerData(farmer, data);
        var online = viewer.server.getPlayerList().getPlayer(farmer);
        if (online != null) PlayerDataEventHandler.syncPlayerData(online, data);
    }

    /** Museum displays are per player in MC. Count distinct exhibits across this household for the host reward. */
    public static void updateRustyKeyEligibility(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var owner = farm == null ? player.getUUID() : farm.getOwnerUUID();
        if (hasRustyKey(PlayerDataManager.getPlayerData(owner))) {
            syncKey(player, player.getUUID());
            return;
        }
        var seen = EventSeenData.get(player.serverLevel());
        if (seen.hasSeen(owner, HouseholdFarmVisit.GUNTHER) || seen.hasSeen(owner, SewerStoryFlags.RUSTY_KEY_EVENT_READY)) return;
        var museum = MuseumDonationData.get(player.serverLevel());
        var farmers = farm == null ? List.of(owner) : farm.getAllFarmers();
        var distinct = new HashSet<String>();
        for (var farmer : farmers) {
            distinct.addAll(museum.getDonatedItems(farmer));
            if (distinct.size() >= RUSTY_KEY_DONATION_THRESHOLD || seen.hasSeen(farmer, SewerStoryFlags.RUSTY_KEY_EVENT_READY)) {
                seen.markSeen(owner, SewerStoryFlags.RUSTY_KEY_EVENT_READY);
                return;
            }
        }
    }

    public static void markOpenedSewer(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag(SewerStoryFlags.OPENED_SEWER)) {
            return;
        }
        data.addMailFlag(SewerStoryFlags.OPENED_SEWER);
        PlayerDataManager.get().savePlayerData(player.getUUID(), data);
        PlayerDataEventHandler.syncPlayerData(player, data);
    }
}