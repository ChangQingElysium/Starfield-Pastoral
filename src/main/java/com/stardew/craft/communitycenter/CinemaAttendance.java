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

    static void finish(ServerPlayer p,int movie,String guest,int points) {
        var tag=week(p);
        if (tag.contains(p.getStringUUID())) return;
        tag.putInt(p.getStringUUID(),movie);
        boolean award=!guest.isEmpty() && !tag.contains("npc/"+guest);
        if (award) tag.putInt("npc/"+guest,movie);
        CommunityCenterSavedData.get(p.serverLevel()).putAddonData(p.getUUID(),KEY,tag);
        if (award && points>0) NpcInteractionService.applyScriptFriendship(p,guest,points);
    }

    static int snackTaste(String item, String npc) {
        return switch (item) {
            case "stardewcraft:cinema_pizza" -> switch(npc) {
                case "pierre","sam","shane" -> 2;
                case "evelyn","caroline","harvey","emily","haley","dwarf","wizard","leah","elliott" -> 0;
                default -> 1;
            };
            case "stardewcraft:cinema_popcorn" -> switch(npc) {
                case "kent","demetrius" -> 2;
                case "evelyn","harvey","emily","haley","dwarf","wizard","jas","leah","elliott" -> 0;
                default -> 1;
            };
            default -> 0;
        };
    }
}
