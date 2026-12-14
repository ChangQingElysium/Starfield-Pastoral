package com.stardew.craft.communitycenter.state;

import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.npc.runtime.TownCeremonyAwards;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Town landmarks belong to the farm which earned them, even after a member leaves. */
public final class FarmTownHistory {
    private static final String RECORD = "stardewcraft:town_landmarks";
    public static final String REOPENED = "community_reopened";
    private static final String WAREHOUSE_OPENED = "warehouse_opened";
    public static final String TOUR = "community_tour";

    public static boolean toured(UUID farmer) {
        return effective(CommunityCenterSavedData.get(), farmer, TOUR);
    }

    public static void unlockDoor(UUID farmer) {
        record(CommunityCenterSavedData.get(), farmer, CCStoryFlags.CC_DOOR_UNLOCKED, StardewTimeManager.get().getAbsoluteDay());
    }

    // Old saves only had personal mail and event history. Import once, never on later farm changes.
    static void importTour(CommunityCenterSavedData data, ServerLevel level) {
        var seen = EventSeenData.get(level);
        int day = StardewTimeManager.get().getAbsoluteDay();
        for (var entry : PlayerDataManager.get().getAllPlayerData().entrySet()) {
            var id = entry.getKey();
            boolean toured = seen.hasSeen(id, "611439") || seen.hasSeen(id, "lewis_cc_tour");
            if (toured || entry.getValue().hasMailFlag(CCStoryFlags.CC_DOOR_UNLOCKED))
                record(data, id, CCStoryFlags.CC_DOOR_UNLOCKED, day);
            if (toured) record(data, id, TOUR, day);
        }
    }

    private FarmTownHistory() {}

    // These are dated public works, including the two letters raised by a Joja purchase.
    // Cinema construction and the lightning strike already have their own farm records.
    private static final java.util.List<String> PROJECTS = java.util.List.of(
            CCStoryFlags.CC_PANTRY, CCStoryFlags.CC_CRAFTS_ROOM, CCStoryFlags.CC_FISH_TANK,
            CCStoryFlags.CC_BOILER_ROOM, CCStoryFlags.CC_VAULT, CCStoryFlags.CC_BULLETIN,
            CCStoryFlags.JOJA_PANTRY, CCStoryFlags.JOJA_CRAFTS_ROOM, CCStoryFlags.JOJA_FISH_TANK,
            CCStoryFlags.JOJA_BOILER_ROOM, CCStoryFlags.JOJA_VAULT);

    static boolean tracksMail(String flag) {
        return flag != null && (CCStoryFlags.JOJA_MEMBER.equals(flag) || CCStoryFlags.CC_IS_COMPLETE.equals(flag)
                || PROJECTS.contains(flag));
    }

    static void importProjects(CommunityCenterSavedData data) {
        int today = StardewTimeManager.get().getAbsoluteDay();
        for (var entry : PlayerDataManager.get().getAllPlayerData().entrySet()) {
            var mail = entry.getValue();
            for (String flag : PROJECTS) {
                Integer queued = mail.queuedMailFlagDay(flag);
                if (mail.hasMailFlag(flag)) record(data, entry.getKey(), flag, today);
                else if (queued != null) record(data, entry.getKey(), flag, queued + 1);
            }
        }
    }

    static void revokeCompletion(CommunityCenterSavedData data, UUID farmer) {
        var dates = data.getAddonData(farmer, RECORD);
        if (dates == null || !dates.contains(CCStoryFlags.CC_IS_COMPLETE)) return;
        dates.remove(CCStoryFlags.CC_IS_COMPLETE);
        data.putAddonData(farmer, RECORD, dates);
    }

    /** Mirror the selected farm for existing mail consumers. Never copy another member's former town. */
    static void syncMail(CommunityCenterSavedData data, UUID farmer, boolean changedFarm) {
        var dates = data.getAddonData(farmer, RECORD);
        var mail = PlayerDataManager.get().getOrCreateData(farmer);
        int today = StardewTimeManager.get().getAbsoluteDay();
        for (String flag : CCStoryFlags.FARM_ROUTE_FLAGS) {
            if (!tracksMail(flag)) continue;
            Integer due = dates != null && dates.contains(flag) ? dates.getInt(flag) : null;
            Integer queued = mail.queuedMailFlagDay(flag);
            // Login may precede MailService.flushOnLogin. Leave a due order for its delivery callbacks.
            if (!changedFarm && due != null && due <= today && queued != null && queued == due - 1) continue;
            if (due != null && due <= today) mail.addMailFlag(flag);
            else mail.removeMailFlag(flag);
            if (due != null && due > today) {
                if (queued == null || queued != due - 1) {
                    mail.removeMailFlagForTomorrow(flag);
                    mail.addMailFlagForTomorrow(flag, due - 1);
                }
            } else mail.removeMailFlagForTomorrow(flag);
        }
    }

    public static final String RACCOON_SONG = "raccoon_family_gathering";
    private static final String RACCOON_MAIL = "seenRaccoonFinishEvent";

    // Keep each spectator's attendance in the town they are leaving. This also captures
    // old saves on their first move, before the registry changes the progress key.
    private static final java.util.List<String> CEREMONIES = java.util.List.of(
            TownCeremonyAwards.COMMUNITY, TownCeremonyAwards.JOJA, RACCOON_SONG);

    // Original shop condition is Host 502261. Preserve that unlock on succession without
    // granting anyone personal attendance, a soda machine or Morris's cinema dialogue.
    public static boolean warehouseStockUnlocked(ServerLevel level, UUID farmer) {
        return effective(CommunityCenterSavedData.get(level), farmer, WAREHOUSE_OPENED)
                || EventSeenData.get(level).hasSeen(CommunityCenterOwnership.key(farmer), "502261");
    }

    public static void finishRaccoonSong(net.minecraft.server.level.ServerPlayer player) {
        var data = CommunityCenterSavedData.get(player.serverLevel());
        String key = "stardewcraft:ceremonies/" + player.getUUID();
        var visits = data.getAddonData(player.getUUID(), key);
        if (visits == null) visits = new CompoundTag();
        visits.putBoolean(RACCOON_SONG, true);
        data.putAddonData(player.getUUID(), key, visits);
        var personal = PlayerDataManager.getPlayerData(player);
        personal.addMailFlag(RACCOON_MAIL);
        com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, personal);
    }

    public static void leavingFarm(CommunityCenterSavedData data, UUID farmer) {
        var seen = EventSeenData.get();
        // Called before the registry changes. This also covers saves made before the landmark existed.
        if (farmer.equals(CommunityCenterOwnership.key(farmer)) && seen.hasSeen(farmer, "502261"))
            record(data, farmer, WAREHOUSE_OPENED, StardewTimeManager.get().getAbsoluteDay());
        var visits = new CompoundTag();
        for (String id : CEREMONIES) if (seen.hasSeen(farmer, id)) visits.putBoolean(id, true);
        // Older versions set the mail as the song started, before recording the seen event.
        var personal = PlayerDataManager.get().getData(farmer);
        if (personal != null && personal.hasMailFlag(RACCOON_MAIL)) visits.putBoolean(RACCOON_SONG, true);
        String key = "stardewcraft:ceremonies/" + farmer;
        if (visits.isEmpty()) data.removeAddonData(farmer, key);
        else data.putAddonData(farmer, key, visits);
    }

    public static void changedFarm(UUID farmer) {
        var data = CommunityCenterSavedData.get();
        var visits = data.getAddonData(farmer, "stardewcraft:ceremonies/" + farmer);
        var seen = EventSeenData.get();
        for (String id : CEREMONIES) {
            boolean attended = visits != null && visits.getBoolean(id);
            if (attended && !seen.hasSeen(farmer, id)) seen.markSeen(farmer, id);
            else if (!attended) seen.clearSeen(farmer, id);
        }
        var personal = PlayerDataManager.get().getData(farmer);
        if (personal == null) return;
        if (visits != null && visits.getBoolean(RACCOON_SONG)) personal.addMailFlag(RACCOON_MAIL);
        else personal.removeMailFlag(RACCOON_MAIL);
        syncMail(data, farmer, true);
        FarmCinema.syncMail(farmer);
    }

    /** Overnight work can run for an unattended farm or one its owner hasn't selected. */
    public static boolean pantryEffective(ServerLevel level, com.stardew.craft.farm.FarmInstance farm, int day) {
        var dates = CommunityCenterSavedData.get(level).getFarmAddonData(farm.getInstanceId(), RECORD);
        return dates != null && dates.contains(CCStoryFlags.CC_PANTRY) && dates.getInt(CCStoryFlags.CC_PANTRY) <= day;
    }

    public static boolean scheduled(CommunityCenterSavedData data, UUID farmer, String milestone) {
        var dates = data.getAddonData(farmer, RECORD);
        return dates != null && dates.contains(milestone);
    }

    public static boolean effective(CommunityCenterSavedData data, UUID farmer, String milestone) {
        var dates = data.getAddonData(farmer, RECORD);
        return dates != null && dates.contains(milestone) && dates.getInt(milestone) <= StardewTimeManager.get().getAbsoluteDay();
    }

    public static void record(CommunityCenterSavedData data, UUID farmer, String milestone, int day) {
        if (!TOUR.equals(milestone) && !CCStoryFlags.CC_DOOR_UNLOCKED.equals(milestone)
                && !REOPENED.equals(milestone) && !WAREHOUSE_OPENED.equals(milestone) && !tracksMail(milestone)) return;
        var dates = data.getAddonData(farmer, RECORD);
        if (dates == null) dates = new CompoundTag();
        if (dates.contains(milestone) && dates.getInt(milestone) <= day) return;
        dates.putInt(milestone, day);
        data.putAddonData(farmer, RECORD, dates);
    }

    static void importLegacy(CommunityCenterSavedData data, ServerLevel level) {
        int day = StardewTimeManager.get().getAbsoluteDay();
        var seen = EventSeenData.get(level);
        for (var entry : PlayerDataManager.get().getAllPlayerData().entrySet()) {
            var id = entry.getKey();
            for (var flag : new String[]{CCStoryFlags.JOJA_MEMBER, CCStoryFlags.CC_IS_COMPLETE}) {
                var mail = entry.getValue();
                Integer queued = mail.queuedMailFlagDay(flag);
                if (mail.hasMailFlag(flag)) record(data, id, flag, day);
                else if (queued != null) record(data, id, flag, queued+1);
            }
            if (seen.hasSeen(id, TownCeremonyAwards.COMMUNITY) || seen.hasSeen(id, "191393")) record(data, id, REOPENED, day);
        }
    }
}
