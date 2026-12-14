package com.stardew.craft.npc.runtime;

import com.stardew.craft.gingerisland.ResortVisitors;
import java.util.Map;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** The visitor's return schedule and, for those with beach attire, a changing room. */
record ResortGuest(String home, String bed, String sleep, int facing, ChangingRoom room, int preferredStation, int departure) {
    private static final Map<String,ResortGuest> GUESTS = Map.ofEntries(
            Map.entry("sam", new ResortGuest("samhouse", "sam_schedule_06", "sam_sleep", 0, ChangingRoom.MEN, 0, 715)),
            Map.entry("jodi", new ResortGuest("samhouse", "jodi_bed", "jodi_sleep", 1, ChangingRoom.WOMEN, 0, 710)),
            Map.entry("kent", new ResortGuest("samhouse", "kent_bed", "kent_sleep", 3, null, 0, 705)),
            Map.entry("vincent", new ResortGuest("samhouse", "vincent_samhouse_sleep", "vincent_sleep", 3, null, 0, 700)),
            Map.entry("abigail", new ResortGuest("seedshop", "abigail_seedshop_sleep", "abigail_sleep", 0, ChangingRoom.WOMEN, 0, 745)),
            Map.entry("pierre", new ResortGuest("seedshop", "pierre_schedule_07", "pierre_sleep", 1, ChangingRoom.MEN, 0, 720)),
            Map.entry("caroline", new ResortGuest("seedshop", "caroline_schedule_05", "caroline_sleep", 2, ChangingRoom.WOMEN, 0, 730)),
            Map.entry("pam", new ResortGuest("trailer", "pam_trailer_sleep", "pam_sleep", 2, ChangingRoom.WOMEN, 0, 710)),
            Map.entry("penny", new ResortGuest("trailer", "penny_trailer_sleep", "", 0, ChangingRoom.WOMEN, 1, 715)),
            Map.entry("clint", new ResortGuest("blacksmith", "clint_blacksmith_sleep", "clint_sleep", 2, ChangingRoom.MEN, 0, 830)),
            Map.entry("lewis", new ResortGuest("manorhouse", "lewis_manorhouse_bedroom", "lewis_sleep", 2, ChangingRoom.MEN, 1, 835)),
            Map.entry("marnie", new ResortGuest("animalshop", "marnie_animalshop_sleep", "marnie_sleep", 3, ChangingRoom.WOMEN, 1, 635)),
            Map.entry("robin", new ResortGuest("sciencehouse", "robin_sciencehouse_sleep", "", 2, ChangingRoom.WOMEN, 0, 600)),
            Map.entry("demetrius", new ResortGuest("sciencehouse", "demetrius_sciencehouse_sleep", "demetrius_sleep", 2, ChangingRoom.MEN, 0, 620)),
            Map.entry("maru", new ResortGuest("sciencehouse", "maru_sciencehouse_sleep", "maru_sleep", 2, ChangingRoom.WOMEN, 1, 630)),
            Map.entry("sebastian", new ResortGuest("sebastianroom", "sebastian_room_bed", "sebastian_sleep", 0, ChangingRoom.MEN, 1, 605)),
            Map.entry("alex", new ResortGuest("joshhouse", "alex_bed", "alex_sleep", 1, ChangingRoom.MEN, 0, 715)),
            Map.entry("elliott", new ResortGuest("elliotthouse", "elliott_house_sleep", "elliott_sleep", 2, ChangingRoom.MEN, 1, 845)),
            Map.entry("emily", new ResortGuest("haleyhouse", "emily_haleyhouse_sleep", "emily_sleep", 2, ChangingRoom.WOMEN, 0, 715)),
            Map.entry("haley", new ResortGuest("haleyhouse", "haley_haleyhouse_sleep", "haley_sleep", 2, ChangingRoom.WOMEN, 1, 725)),
            Map.entry("harvey", new ResortGuest("hospital", "harvey_room_sleep", "harvey_sleep", 2, ChangingRoom.MEN, 0, 715)),
            Map.entry("jas", new ResortGuest("animalshop", "jas_animalshop_sleep", "jas_sleep", 3, null, 0, 625)),
            Map.entry("leah", new ResortGuest("leahhouse", "leah_house_sleep", "leah_sleep", 2, ChangingRoom.WOMEN, 0, 625)),
            Map.entry("shane", new ResortGuest("animalshop", "shane_animalshop_sleep", "", 2, ChangingRoom.MEN, 0, 620)));

    static ResortGuest of(String npcId) { return GUESTS.get(npcId); }

    boolean hasIslandAttire(ServerLevel level, String npcId) {
        return hasIslandAttire(level, npcId, null);
    }

    boolean hasIslandAttire(ServerLevel level, String npcId, com.stardew.craft.farm.FarmInstance host) {
        return room != null && (!"lewis".equals(npcId) || ResortVisitors.lewisHasIslandAttire(level, host));
    }

    String changingPoint(ServerLevel level, List<String> roster, String npcId, com.stardew.craft.farm.FarmInstance host) {
        if (!hasIslandAttire(level, npcId, host)) return "";
        // The daily roster is persisted in draw order, so the stations survive a reload.
        boolean[] occupied = new boolean[ChangingRoom.STATIONS.size()];
        for (String visitor : roster) {
            var guest = of(visitor);
            if (guest == null || guest.room != room || !guest.hasIslandAttire(level, visitor, host)) continue;
            int station = guest.preferredStation;
            if (occupied[station]) {
                station = 0;
                while (station < occupied.length && occupied[station]) station++;
            }
            if (station == occupied.length) break;
            if (npcId.equals(visitor)) return room.prefix + ChangingRoom.STATIONS.get(station);
            occupied[station] = true;
        }
        return "";
    }

    enum ChangingRoom {
        MEN("ginger_resort_men", 185, 186.5),
        WOMEN("ginger_resort_women", 180, 182.5);

        private static final List<String> STATIONS = List.of(
                "_west", "_east", "_west_back", "_east_back", "_side_north", "_side_south");
        private final String prefix;
        private final int leftX;
        private final Vec3 aisle;

        ChangingRoom(String prefix, int leftX, double doorX) {
            this.prefix = prefix;
            this.leftX = leftX;
            this.aisle = new Vec3(doorX, 60, 1895.5);
        }

        boolean contains(BlockPos pos) {
            return pos.getX() >= leftX && pos.getX() < leftX + 4
                    && pos.getZ() >= 1888 && pos.getZ() <= 1892 && pos.getY() == 60;
        }

        boolean hasStation(String pointId) { return pointId.startsWith(prefix + "_"); }
        Vec3 aisle() { return aisle; }
    }
}
