package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcCentralMovementService.*;

import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.interior.InteriorSubspaceManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Fixed detours added to built plans: bridges, beach walks, festival stalls, market aisles and interior exits.
 * Moved verbatim out of {@link NpcCentralMovementService} (docs/refactor-roadmap-2026-12.md, step 2c).
 */
final class NpcPlanDetours {
    private NpcPlanDetours() {
    }

    static boolean startsWithInteriorExit(List<NpcRoutePlanner.NpcRouteStep> steps, String interior) {
        int index = 0;
        while (index < steps.size() && walksWithinInterior(steps.get(index), interior)) index++;
        if (index == 0 || index == steps.size()) return false;
        var exit = steps.get(index);
        return exit.mode == NpcRoutePlanner.RouteStepMode.WARP
                && !interior.equals(InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(exit.target)));
    }


    static boolean walksWithinInterior(NpcRoutePlanner.NpcRouteStep step, String interior) {
        return step.mode == NpcRoutePlanner.RouteStepMode.WALK
                && interior.equals(InteriorRegionRegistry.fixedInteriorIdAt(BlockPos.containing(step.target)));
    }


    static void addSouthBridgeCrossing(ServerLevel level, Vec3 origin,
            NpcRoutePlanner.NpcRouteContext route, List<NpcRoutePlanner.NpcRouteStep> steps) {
        // From the beach and the south riverbank, the front door is across the
        // river. Route through the bridge before the local entrance approach.
        boolean willowLaneHome = "samhouse".equals(route.canonicalLocation) || "haleyhouse".equals(route.canonicalLocation);
        boolean beachToRanch = "animalshop".equals(route.canonicalLocation) && origin.z >= 90 && origin.x >= 35;
        boolean wheelchairLeavingPier = "george_schedule_03".equals(route.destinationSteps.get(route.destinationSteps.size() - 1).pointId)
                && origin.x >= 33 && origin.x <= 39 && origin.z >= 126 && origin.z <= 162;
        if ((!willowLaneHome && !beachToRanch && !wheelchairLeavingPier) || origin.z < 60 || origin.z > 175
                || origin.x < -50 || origin.x > 142 || origin.y < 58 || origin.y > 76) return;
        String south = "town_south_bridge_landing";
        String north = "town_south_bridge_approach_north";
        Vec3 southLanding = NpcRoutePlanner.pointFromConfig(level, south, null);
        Vec3 northLanding = NpcRoutePlanner.pointFromConfig(level, north, null);
        if (southLanding == null || northLanding == null) return;
        if (wheelchairLeavingPier) {
            // Three existing half-slab crossings climb from sand to town without a full-block step.
            steps.add(NpcRoutePlanner.NpcRouteStep.via("west_pier_shore", new Vec3(37.5, 60, 103.5)));
            steps.add(NpcRoutePlanner.NpcRouteStep.via("beach_lower_slab_entry", new Vec3(63.5, 61, 80.5)));
            steps.add(NpcRoutePlanner.NpcRouteStep.via("beach_lower_slab_exit", new Vec3(62.5, 62, 79.5)));
            steps.add(NpcRoutePlanner.NpcRouteStep.via("beach_middle_slab_exit", new Vec3(55.5, 63, 77.5)));
            steps.add(NpcRoutePlanner.NpcRouteStep.via("beach_upper_slab_exit", new Vec3(47.5, 64, 74.5)));
        }
        if (origin.z >= 63 || Math.abs(origin.x - southLanding.x) > 1.5) {
            steps.add(NpcRoutePlanner.NpcRouteStep.via(south, southLanding));
        }
        steps.add(NpcRoutePlanner.NpcRouteStep.via(north, northLanding));
    }


    static void addLeahBeachWalk(Vec3 origin, List<NpcRoutePlanner.NpcRouteStep> steps) {
        EastBeachBridge.routeSketchWalk(origin, steps);
        if (steps.isEmpty() || !"leah_house_sleep".equals(steps.get(steps.size() - 1).pointId)
                || origin.y < 59 || origin.y > 61.5 || origin.x < 45 || origin.x > 90
                || origin.z < 94 || origin.z > 157) return;
        // The painting stall is on the east arm of the pier. Its shore exit is on the west arm.
        int index = 0;
        if (origin.z > 140) steps.add(index++, NpcRoutePlanner.NpcRouteStep.via(
                "beach_west_pier", new Vec3(56.5, 60, 140.5)));
        if (origin.z > 128) steps.add(index++, NpcRoutePlanner.NpcRouteStep.via(
                "beach_pier_shore", new Vec3(56.5, 60, 127.5)));
        steps.add(index, EastBeachBridge.BEACH_PATH);
    }


    /** Both stalls have solid side panels and a level opening behind the counter. */
    static void addFestivalStallEntrance(Vec3 origin, List<NpcRoutePlanner.NpcRouteStep> steps) {
        for (int i = 0; i < steps.size(); i++) {
            var step = steps.get(i);
            if (!step.pointId.startsWith("desert_festival_stall_") && !"graph_outdoor_warp_depart_busstop".equals(step.pointId)) continue;
            for (int slot = 0; slot < 2; slot++) {
                var point = com.stardew.craft.festival.desert.DesertFestivalVendorService.stallPointForSlot(slot);
                var stand = Vec3.atBottomCenterOf(com.stardew.craft.festival.desert.DesertFestivalMap.tile(slot == 0 ? 15 : 26, 40));
                boolean entry = point.equals(step.pointId);
                boolean exit = "graph_outdoor_warp_depart_busstop".equals(step.pointId)
                        && Math.abs(origin.x - stand.x) < 3 && Math.abs(origin.z - stand.z) < 3;
                if (!entry && !exit) continue;
                Vec3 rear = stand.add(0, 0, -5);
                steps.add(i, NpcRoutePlanner.NpcRouteStep.via("desert_stall_rear", rear));
                if (entry) steps.set(i + 1, NpcRoutePlanner.NpcRouteStep.walk(point, stand.add(0, 1.0 / 16, 0)));
                return;
            }
        }
    }


    /** The east stall has walkable wooden counters. Follow the market aisle on both legs. */
    static void addDesertMarketAisle(ServerLevel level, Vec3 origin, List<NpcRoutePlanner.NpcRouteStep> steps) {
        for (int i = 0; i < steps.size(); i++) {
            var step = steps.get(i);
            boolean visiting = "desert_festival_visit_caroline".equals(step.pointId) || "desert_festival_visit_pam".equals(step.pointId);
            boolean leaving = "graph_outdoor_warp_depart_busstop".equals(step.pointId)
                    && com.stardew.craft.festival.desert.DesertFestivalService.isFestivalDay();
            if (!visiting && !leaving) continue;
            Vec3 from = i == 0 ? origin : steps.get(i - 1).target;
            var gate = NpcRoutePlanner.pointFromConfig(level, "desert_festival_market_gate", null);
            var aisle = NpcRoutePlanner.pointFromConfig(level, "desert_festival_market_aisle", null);
            if (gate == null || aisle == null) return;
            if (visiting && from.z < aisle.z - 1 && (from.z < gate.z + 1 || from.x < aisle.x + 3)) {
                if (from.z < gate.z - 1) steps.add(i++, NpcRoutePlanner.NpcRouteStep.via("desert_festival_market_gate", gate));
                steps.add(i, NpcRoutePlanner.NpcRouteStep.via("desert_festival_market_aisle", aisle));
            } else if (leaving && from.z > gate.z + 1) {
                if (from.x > aisle.x + 1)
                    steps.add(i++, NpcRoutePlanner.NpcRouteStep.via("desert_festival_market_aisle", aisle));
                steps.add(i, NpcRoutePlanner.NpcRouteStep.via("desert_festival_market_gate", gate));
            }
            return;
        }
    }


    static Vec3 interiorExit(ServerLevel level, String location, java.util.UUID centerOwner) {
        if (centerOwner == null) return NpcRoutePlanner.indoorExitForLocation(level,location);
        var origin = com.stardew.craft.interior.PlayerInteriorAllocator.get(level).getCCOrigin(centerOwner);
        return Vec3.atBottomCenterOf(origin.offset(com.stardew.craft.interior.InteriorSubspaceManager.CC_INDOOR_EXIT_PORTAL_OFFSET));
    }
}
