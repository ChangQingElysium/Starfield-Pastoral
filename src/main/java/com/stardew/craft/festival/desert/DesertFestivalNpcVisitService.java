package com.stardew.craft.festival.desert;

import com.stardew.craft.festival.FestivalService;

import java.util.Locale;
import java.util.Map;

public final class DesertFestivalNpcVisitService {
    public static final int CLOSE_TIME = 2400;
    private static final double RETURN_WALK_SPEED = 1.5;

    private static final Map<String, VisitEntry> GENERAL_VISITS = Map.of(
        "emily", visit("DesertFestival", 800, "desert_festival_visit_emily", 2,
            "dialogue:stardewcraft.npc.schedule.emily.desert_festival"),
        "harvey", visit("DesertFestival", 700, "desert_festival_visit_harvey", 2,
            "dialogue:conversation:0/2:stardewcraft.npc.schedule.harvey.desert_festival"),
        "sandy", visit("DesertFestival", 830, "desert_festival_visit_sandy", 2,
            "dialogue:stardewcraft.npc.schedule.sandy.desert_festival")
    );

    private static final Map<String, VisitEntry> DAY_1_VISITS = Map.ofEntries(
        Map.entry("abigail", visit("DesertFestival_1", 830, "desert_festival_visit_abigail", 3,
            "dialogue:conversation:0/2:stardewcraft.npc.schedule.abigail.desert_festival")),
        Map.entry("alex", visit("DesertFestival_1", 900, "desert_festival_visit_alex", 2,
                "dialogue:stardewcraft.npc.schedule.alex.desertfestival_alex")),
        Map.entry("caroline", visit("DesertFestival_1", 900, "desert_festival_visit_caroline", 2,
            "dialogue:stardewcraft.npc.schedule.caroline.desertfestival_caroline")),
        Map.entry("elliott", visit("DesertFestival_1", 900, "desert_festival_visit_elliott", 2,
                "dialogue:stardewcraft.npc.schedule.elliott.desertfestival_elliott")),
        Map.entry("gus", visit("DesertFestival_1", 900, "desert_festival_visit_gus", 3,
            "dialogue:stardewcraft.npc.schedule.gus.desertfestival_gus")),
        Map.entry("haley", visit("DesertFestival_1", 900, "haley_desert_walk", 2, "square_5_3 dialogue:stardewcraft.npc.schedule.haley.desertfestival_haley")),
        Map.entry("leah", visit("DesertFestival_1", 900, "desert_festival_visit_leah", 1,
            "dialogue:stardewcraft.npc.schedule.leah.desert_festival")),
        Map.entry("lewis", visit("DesertFestival_1", 800, "desert_festival_visit_lewis_day1", 2,
            "dialogue:stardewcraft.npc.schedule.lewis.desert_festival")),
        Map.entry("pierre", visit("DesertFestival_1", 1700, "desert_festival_visit_pierre", 2,
            "dialogue:conversation:0/2:stardewcraft.npc.schedule.pierre.desert_festival")),
        Map.entry("sam", visit("DesertFestival_1", 830, "desert_festival_visit_sam", 2,
            "dialogue:stardewcraft.npc.schedule.sam.desertfestival_sam")),
        Map.entry("sebastian", visit("DesertFestival_1", 830, "desert_festival_visit_sebastian", 1,
            "sebastian_smoking dialogue:stardewcraft.npc.schedule.sebastian.desert_festival"))
    );

    private static final Map<String, VisitEntry> DAY_2_VISITS = Map.ofEntries(
        Map.entry("clint", visit("DesertFestival_2", 910, "desert_festival_visit_clint", 1,
            "dialogue:stardewcraft.npc.schedule.clint.desertfestival_clint")),
        Map.entry("demetrius", visit("DesertFestival_2", 910, "desert_festival_visit_demetrius", 2,
            "dialogue:conversation:0/2:stardewcraft.npc.schedule.demetrius.desertfestival_demetrius")),
        Map.entry("haley", visit("DesertFestival_2", 900, "desert_festival_visit_haley", 2, "haley_desert_festival dialogue:stardewcraft.npc.schedule.haley.desertfestival_haley2")),
        Map.entry("lewis", visit("DesertFestival_2", 800, "desert_festival_visit_lewis_day2", 3,
            "dialogue:stardewcraft.npc.schedule.lewis.desert_festival2")),
        Map.entry("linus", visit("DesertFestival_2", 700, "desert_festival_visit_linus", 1,
            "dialogue:stardewcraft.npc.schedule.linus.desert_festival")),
        Map.entry("maru", visit("DesertFestival_2", 1000, "desert_festival_visit_maru", 1, "square_1_5_1")),
        Map.entry("pam", visit("DesertFestival_2", 900, "desert_festival_visit_pam", 0,
            "dialogue:source:Strings/1_6_Strings:DesertFestival_Pam")),
        Map.entry("penny", visit("DesertFestival_2", 1000, "desert_festival_visit_penny", 2,
            "dialogue:source:Strings/1_6_Strings:DesertFestival_Penny")),
        Map.entry("robin", visit("DesertFestival_2", 900, "desert_festival_visit_robin", 0,
            "dialogue:stardewcraft.npc.schedule.robin.desert_festival"))
    );

    private static final Map<String, VisitEntry> DAY_3_VISITS = Map.ofEntries(
        Map.entry("jas", visit("DesertFestival_3", 900, "desert_festival_visit_jas", 2,
            "dialogue:stardewcraft.npc.schedule.jas.desertfestival_jas")),
        Map.entry("jodi", visit("DesertFestival_3", 900, "desert_festival_visit_jodi", 1,
            "dialogue:stardewcraft.npc.schedule.jodi.desertfestival_jodi")),
        Map.entry("kent", visit("DesertFestival_3", 900, "desert_festival_visit_kent", 0,
            "dialogue:stardewcraft.npc.schedule.kent.desertfestival_kent")),
        Map.entry("lewis", visit("DesertFestival_3", 800, "desert_festival_visit_lewis_day3", 2,
            "dialogue:stardewcraft.npc.schedule.lewis.desert_festival3")),
        Map.entry("marnie", visit("DesertFestival_3", 900, "desert_festival_visit_marnie", 2,
                "dialogue:stardewcraft.npc.schedule.marnie.desertfestival_marnie")),
        Map.entry("shane", visit("DesertFestival_3", 900, "desert_festival_visit_shane", 2,
            "dialogue:stardewcraft.npc.schedule.shane.desert_festival")),
        Map.entry("vincent", visit("DesertFestival_3", 900, "desert_festival_visit_vincent", 1, "square_1_3_1 dialogue:stardewcraft.npc.schedule.vincent.desertfestival_vincent"))
    );

    private DesertFestivalNpcVisitService() {
    }

    private static final java.util.List<MarriedVisit> MARRIED = java.util.List.of(
            new MarriedVisit("abigail", "marriage_DesertFestival_1", 800, "desert_festival_visit_abigail_married", 2),
            new MarriedVisit("alex", "marriage_DesertFestival_1", 800, "desert_festival_visit_alex", 2),
            new MarriedVisit("elliott", "marriage_DesertFestival_1", 830, "desert_festival_visit_elliott_married", 2),
            new MarriedVisit("emily", "marriage_DesertFestival_1", 800, "desert_festival_visit_emily", 2),
            new MarriedVisit("emily", "marriage_DesertFestival_2", 800, "desert_festival_visit_emily", 2),
            new MarriedVisit("emily", "marriage_DesertFestival_3", 800, "desert_festival_visit_emily", 2),
            new MarriedVisit("haley", "marriage_DesertFestival_1", 900, "haley_desert_walk", 2),
            new MarriedVisit("haley", "marriage_DesertFestival_2", 900, "desert_festival_visit_haley", 2),
            new MarriedVisit("harvey", "marriage_DesertFestival", 900, "desert_festival_visit_harvey", 2),
            new MarriedVisit("leah", "marriage_DesertFestival_1", 900, "desert_festival_visit_leah_married", 1),
            new MarriedVisit("maru", "marriage_DesertFestival_2", 1000, "desert_festival_visit_maru", 1),
            new MarriedVisit("penny", "marriage_DesertFestival_2", 1000, "desert_festival_visit_penny", 2),
            new MarriedVisit("sam", "marriage_DesertFestival_1", 1020, "desert_festival_visit_sam", 2),
            new MarriedVisit("sebastian", "marriage_DesertFestival_1", 830, "desert_festival_visit_sebastian_married", 3),
            new MarriedVisit("shane", "marriage_DesertFestival_3", 800, "desert_festival_visit_shane", 2)
    );
    private record MarriedVisit(String npc, String key, int clock, String point, int facing) {}

    public static VisitEntry currentVisit(net.minecraft.server.level.ServerLevel level, String npcId, int clock) {
        var regular = currentVisit(npcId, clock);
        if (!DesertFestivalService.isFestivalDay() || clock >= CLOSE_TIME) return regular;
        // Her 09:00 ranch-to-market walk can outlast the 11:30 timetable slot in MC.
        // Finish that stop once before switching to the southern oasis.
        if ("jas".equals(npcId) && regular != null && "jas_southern_oasis".equals(regular.pointId())) {
            var first = daySpecificVisit(npcId);
            var state = com.stardew.craft.npc.runtime.NpcRuntimeDataManager.get(level).states().get(npcId);
            if (first != null && state != null && first.pointId().equals(state.namedPointId())
                    && com.stardew.craft.npc.runtime.NpcSpawnManager.getTrackedNpcAtPoint(level,npcId,first.pointId()) == null)
                return first;
        }
        if ("kent".equals(npcId) && com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() < 2) return null;
        var friendship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level);
        if (!friendship.isMarriedToOther(null, npcId)) return regular;
        int day = FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID);
        for (var visit : MARRIED) {
            if (!visit.npc.equals(npcId) || !(visit.key.endsWith("_" + day) || visit.key.endsWith("Festival"))) continue;
            if (clock < visit.clock || ("haley".equals(npcId) && day == 2 && clock >= 2100)) return null;
            var original = regular != null ? regular : daySpecificVisit(npcId);
            return new VisitEntry(visit.key, visit.clock, visit.point, visit.facing, original == null ? "" : original.behavior);
        }
        return regular;
    }

    public static VisitEntry currentVisit(String npcId, int scheduleClock) {
        if (!DesertFestivalService.isFestivalDay() || scheduleClock >= CLOSE_TIME) {
            return null;
        }
        VisitEntry daySpecific = daySpecificVisit(npcId);
        if (daySpecific != null && "haley".equals(normalize(npcId))
                && "DesertFestival_2".equals(daySpecific.scheduleKey()) && scheduleClock >= 2100) return null;
        if (daySpecific != null && "jas".equals(normalize(npcId))) {
            if (scheduleClock >= 2330) return null;
            if (scheduleClock >= 2250) {
                return visit(daySpecific.scheduleKey(), 2250, daySpecific.pointId(), 2, daySpecific.behavior());
            }
            if (scheduleClock >= 1130) {
                return visit(daySpecific.scheduleKey(), 1130, "jas_southern_oasis", 2, daySpecific.behavior());
            }
        }
        if (daySpecific != null
            && "DesertFestival_3".equals(daySpecific.scheduleKey())
            && (("marnie".equals(normalize(npcId)) && scheduleClock >= 2330)
                || ("vincent".equals(normalize(npcId)) && scheduleClock >= 2350))) {
            return null;
        }
        if (daySpecific != null && scheduleClock >= daySpecific.arrivalTime()) {
            return daySpecific;
        }
        VisitEntry general = GENERAL_VISITS.get(normalize(npcId));
        if (general != null && scheduleClock >= general.arrivalTime() && !DesertFestivalVendorService.isSelectedVendor(npcId)) {
            return general;
        }
        return null;
    }

    /** Fit both walks to and from the bus into the time before the overnight reset. */
    public static double returnWalkSpeed(String npcId) {
        if (FestivalService.currentTimeOfDay() < 2300 || !DesertFestivalService.isFestivalDay()) {
            return 1.0;
        }
        boolean visitor = daySpecificVisit(npcId) != null || GENERAL_VISITS.containsKey(normalize(npcId));
        var schedule = com.stardew.craft.npc.data.NpcDataRegistry.schedules().get("leo".equals(npcId) ? "leo_mainland" : normalize(npcId));
        int day = FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID);
        boolean scheduledVisit = schedule != null && schedule.has("DesertFestival_" + day);
        return visitor || scheduledVisit || DesertFestivalVendorService.isSelectedVendor(npcId) ? RETURN_WALK_SPEED : 1.0;
    }

    private static VisitEntry daySpecificVisit(String npcId) {
        int day = Math.max(1, FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID));
        return daySpecificVisit(day, npcId);
    }

    static VisitEntry daySpecificVisit(int day, String npcId) {
        String normalized = normalize(npcId);
        return switch (day) {
            case 1 -> DAY_1_VISITS.get(normalized);
            case 2 -> DAY_2_VISITS.get(normalized);
            case 3 -> DAY_3_VISITS.get(normalized);
            default -> null;
        };
    }

    private static VisitEntry visit(String scheduleKey, int arrivalTime, String pointId, int facing, String behavior) {
        return new VisitEntry(scheduleKey, arrivalTime, pointId, facing, behavior == null ? "" : behavior);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public record VisitEntry(String scheduleKey, int arrivalTime, String pointId, int facing, String behavior) {
    }
}
