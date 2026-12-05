package com.stardew.craft.communitycenter.state;

import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.UUID;

/** The scheduled site, opening day and donor travel with the farm instance. */
public final class FarmCinema {
    public enum Site { NONE, FORMER_STORE, FORMER_COMMUNITY_CENTER }

    private FarmCinema() {}

    public static final String JUNIMO_NIGHT = "cinema_build_junimo";
    public static final String JOJA_NIGHT = "cinema_build_joja";

    public static boolean isBuildScene(String id) {
        return JUNIMO_NIGHT.equals(id) || JOJA_NIGHT.equals(id);
    }

    public static String buildScene(CommunityCenterSavedData data, UUID viewer, int day) {
        var record = data.getAddonData(viewer, CCStoryFlags.CINEMA_RECORD);
        if (record == null || day <= 0 || record.getInt("BuildDay") != day) return "";
        return record.getBoolean("Joja") ? JOJA_NIGHT : JUNIMO_NIGHT;
    }

    public static Site site(CommunityCenterSavedData data, UUID viewer, int day, boolean includeScheduled) {
        var record = data.getAddonData(viewer, CCStoryFlags.CINEMA_RECORD);
        if (record == null || record.getInt("BuildDay") < 1
                || (!includeScheduled && record.getInt("BuildDay") > day)) return Site.NONE;
        return record.getBoolean("Joja") ? Site.FORMER_COMMUNITY_CENTER : Site.FORMER_STORE;
    }

    /** Keep the legacy player-facing mail mirror aligned after login or a change of farm. */
    public static void syncMail(UUID farmer) {
        var record = CommunityCenterSavedData.get().getAddonData(farmer, CCStoryFlags.CINEMA_RECORD);
        var mail = PlayerDataManager.get().getOrCreateData(farmer);
        int today = StardewTimeManager.get().getAbsoluteDay();
        int day = record == null ? 0 : record.getInt("BuildDay");
        syncFlag(mail, CCStoryFlags.CC_MOVIE_THEATER, day, today);
        syncFlag(mail, CCStoryFlags.CC_MOVIE_THEATER_JOJA, record != null && record.getBoolean("Joja") ? day : 0, today);
    }

    private static void syncFlag(com.stardew.craft.player.PlayerStardewData mail, String flag, int day, int today) {
        if (day > 0 && day <= today) {
            if (!mail.hasMailFlag(flag)) mail.addMailFlag(flag);
        } else {
            mail.removeMailFlag(flag);
        }
        if (day > today) {
            if (!java.util.Objects.equals(mail.queuedMailFlagDay(flag), day - 1)) {
                mail.removeMailFlagForTomorrow(flag);
                mail.addMailFlagForTomorrow(flag, day - 1);
            }
        } else {
            mail.removeMailFlagForTomorrow(flag);
        }
    }

    /** Import mail-based saves once, while each farmer is still associated with the saved registry. */
    static void importLegacy(CommunityCenterSavedData data, java.util.Set<UUID> storedKeys) {
        var manager = PlayerDataManager.get();
        var farms = FarmInstanceRegistry.get();
        int today = StardewTimeManager.get().getAbsoluteDay();
        var records = new HashMap<UUID, CompoundTag>();
        for (var entry : manager.getAllPlayerData().entrySet()) {
            var farmer = entry.getKey();
            var mail = entry.getValue();
            boolean open = mail.hasMailFlag(CCStoryFlags.CC_MOVIE_THEATER);
            Integer orderDay = mail.queuedMailFlagDay(CCStoryFlags.CC_MOVIE_THEATER);
            if (!open && orderDay == null) continue;
            var farm = farms.getFarmForPlayer(farmer);
            UUID key = farm == null ? farmer : farm.getInstanceId();
            var state = records.computeIfAbsent(key, ignored -> new CompoundTag());
            int day = open ? today : orderDay + 1;
            if (!state.contains("BuildDay") || state.getInt("BuildDay") > day) state.putInt("BuildDay", day);
            if (mail.hasMailFlag(CCStoryFlags.CC_MOVIE_THEATER_JOJA)
                    || mail.hasMailFlagForTomorrow(CCStoryFlags.CC_MOVIE_THEATER_JOJA)) state.putBoolean("Joja", true);
        }
        for (var key : storedKeys) records.putIfAbsent(key, new CompoundTag());
        for (var entry : records.entrySet()) {
            // Address the stored row directly, including owners with a different active debug farm.
            data.importCinemaRecord(entry.getKey(), entry.getValue());
        }
    }
}
