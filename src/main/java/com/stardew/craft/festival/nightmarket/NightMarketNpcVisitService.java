package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import net.minecraft.server.level.ServerLevel;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class NightMarketNpcVisitService {
    private static final double RETURN_WALK_SPEED = 1.3;

    private static final Map<String, VisitEntry> DAY_1_VISITS = Map.ofEntries(
        entry(1, "linus", 1600, 2330, "night_market_day1_linus", 2),
        entry(1, "jas", 1450, 2300, "night_market_day1_jas", 2),
        entry(1, "shane", 1500, 2300, "night_market_day1_shane", 2),
        entry(1, "emily", 1430, 2430, "night_market_day1_emily", 2),
        entry(1, "abigail", 1430, 2400, "night_market_day1_abigail", 2),
        entry(1, "penny", 1600, 2350, "night_market_day1_penny", 2),
        entry(1, "clint", 1700, 2400, "night_market_day1_clint", 1),
        entry(1, "harvey", 1700, 2400, "night_market_day1_harvey", 0),
        entry(1, "leah", 1600, 2340, "night_market_day1_leah", 0)
    );

    private static final Map<String, VisitEntry> DAY_2_VISITS = Map.ofEntries(
        entry(2, "vincent", 1630, 2330, "night_market_day2_vincent", 2),
        entry(2, "robin", 1700, 2330, "night_market_day2_robin", 1),
        entry(2, "demetrius", 1540, 2330, "night_market_day2_demetrius", 3),
        entry(2, "maru", 1540, 2330, "night_market_day2_maru", 3),
        entry(2, "sebastian", 1650, 2340, "night_market_day2_sebastian", 2),
        entry(2, "caroline", 1600, 2330, "night_market_day2_caroline", 3),
        entry(2, "haley", 1630, 2400, "night_market_day2_haley", 2),
        entry(2, "lewis", 1620, 2300, "night_market_day2_lewis", 2),
        entry(2, "marnie", 1600, 2340, "night_market_day2_marnie", 0)
    );

    private static final Map<String, VisitEntry> DAY_3_VISITS = Map.ofEntries(
        entry(3, "jodi", 1630, 2330, "night_market_day3_jodi", 2),
        entry(3, "alex", 1500, 2400, "night_market_day3_alex", 1),
        entry(3, "sam", 1700, 2400, "night_market_day3_sam", 3),
        entry(3, "george", 1620, 2340, "george_schedule_07", 2),
        entry(3, "evelyn", 1630, 2340, "night_market_day3_evelyn", 2),
        entry(3, "elliott", 1650, 2500, "night_market_day3_elliott", 2)
    );

    private NightMarketNpcVisitService() {
    }

    public static VisitEntry currentVisit(String npcId, int scheduleClock) {
        if (!FestivalService.isPassiveFestivalDay(NightMarketPainterService.FESTIVAL_ID)) {
            return null;
        }
        VisitEntry visit = visitsForCurrentDay().get(normalize(npcId));
        if (visit == null || scheduleClock < visit.arrivalTime() || scheduleClock >= visit.departureTime()) {
            return null;
        }
        return visit;
    }

    /** The Minecraft route must fit between the visitor's departure and the overnight reset. */
    public static double returnWalkSpeed(String npcId, String destination) {
        // Only a mainland resident has this destination; island Leo keeps his ordinary route.
        if ("leo".equals(npcId) && "leotreehouse".equals(destination)
                && FestivalService.getDayOfPassiveFestival(NightMarketPainterService.FESTIVAL_ID) == 1
                && FestivalService.currentTimeOfDay() >= 2330) {
            return 1.85;
        }
        return returnWalkSpeed(npcId);
    }

    public static double returnWalkSpeed(String npcId) {
        VisitEntry visit = visitsForCurrentDay().get(normalize(npcId));
        if (visit == null) {
            return 1.0;
        }
        if (FestivalService.currentTimeOfDay() < visit.departureTime()) {
            return 1.0;
        }
        return switch (visit.pointId()) {
            // Emily leaves at 00:30 and crosses the stone bridge to Willow Lane.
            case "night_market_day1_emily" -> 1.45;
            // At the default pace Linus is still on the mountain road at the 02:00 reset.
            case "night_market_day1_linus" -> 1.7;
            // Marnie crosses the town bridge and still has to reach her bedroom before 02:00.
            case "night_market_day2_marnie" -> 1.55;
            // The carpenter's house has a second indoor flight to the bed.
            case "night_market_day2_demetrius" -> 2.15;
            case "night_market_day2_robin", "night_market_day2_maru" -> 1.85;
            // Both leave at midnight; leave room for the bedside approach and settling animation.
            case "night_market_day1_clint", "night_market_day3_sam" -> 1.45;
            // Sebastian leaves ten minutes later and walks on to the basement bedroom.
            case "night_market_day2_sebastian" -> 1.7;
            case "night_market_day1_leah" -> 1.65;
            default -> RETURN_WALK_SPEED;
        };
    }

    public static int forceRefreshNpcSchedules(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        Set<String> visitorIds = visitsForCurrentDay().keySet();
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
        int moved = 0;
        for (String npcId : visitorIds) {
            if (NpcSpawnManager.forceNpcToCurrentSchedule(level, npcId)) {
                moved++;
            }
        }
        return moved;
    }

    private static Map<String, VisitEntry> visitsForCurrentDay() {
        return switch (FestivalService.getDayOfPassiveFestival(NightMarketPainterService.FESTIVAL_ID)) {
            case 1 -> DAY_1_VISITS;
            case 2 -> DAY_2_VISITS;
            case 3 -> DAY_3_VISITS;
            default -> Map.of();
        };
    }

    private static Map.Entry<String, VisitEntry> entry(
            int festivalDay,
            String npcId,
            int arrivalTime,
            int departureTime,
            String pointId,
            int facing) {
        return Map.entry(npcId, new VisitEntry(
            "winter_" + (14 + festivalDay), arrivalTime, departureTime, pointId, facing
        ));
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public record VisitEntry(
        String scheduleKey,
        int arrivalTime,
        int departureTime,
        String pointId,
        int facing
    ) {
        public String dialogueKey(String npcId) {
            return "stardewcraft.festival.night_market.dialogue." + scheduleKey + "." + normalize(npcId);
        }
    }
}
