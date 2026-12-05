package com.stardew.craft.communitycenter;

import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** A farm's programme is shared; each farmer and invited patron has their own weekly attendance. */
final class CinemaAttendance {
    private static final String KEY="stardewcraft:cinema_attendance";
    private CinemaAttendance() {}

    private static CompoundTag week(ServerPlayer p) {
        int week=Math.floorDiv(StardewTimeManager.get().getAbsoluteDay()-1,7);
        var tag=CommunityCenterSavedData.get(p.serverLevel()).getAddonData(p.getUUID(),KEY);
        if (tag!=null && tag.getInt("Week")==week) return tag;
        var fresh=new CompoundTag();
        fresh.putInt("Week",week);
        return fresh;
    }

    static boolean watched(ServerPlayer p) { return week(p).contains(p.getStringUUID()); }
    static boolean guestWatched(ServerPlayer p,String npc) { return week(p).contains("npc/"+npc); }

    static void guestStarted(ServerPlayer host, int movie, String npc) {
        if (npc.isEmpty()) return;
        var tag = week(host);
        String key = "npc/" + npc;
        if (tag.contains(key)) return;
        tag.putInt(key, movie);
        CommunityCenterSavedData.get(host.serverLevel()).putAddonData(host.getUUID(), KEY, tag);
    }

    static void awardResponse(ServerPlayer player, String guest, boolean snack, int points) {
        if (points <= 0 || guest.isEmpty()) return;
        var tag = week(player);
        String receipt = (snack ? "snack_reward/" : "film_reward/") + guest;
        if (tag.contains(player.getStringUUID()) || tag.contains(receipt)) return;
        tag.putInt(receipt, points);
        CommunityCenterSavedData.get(player.serverLevel()).putAddonData(player.getUUID(), KEY, tag);
        NpcInteractionService.applyScriptFriendship(player, guest, points);
    }

    static void finish(ServerPlayer p,int movie) {
        var tag=week(p);
        if (tag.contains(p.getStringUUID())) return;
        tag.putInt(p.getStringUUID(),movie);
        CommunityCenterSavedData.get(p.serverLevel()).putAddonData(p.getUUID(),KEY,tag);
    }

}
