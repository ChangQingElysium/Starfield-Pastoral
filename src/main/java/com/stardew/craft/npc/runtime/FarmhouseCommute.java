package com.stardew.craft.npc.runtime;

import com.stardew.craft.event.InteriorPortalInteractionEvents;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.farm.FarmhouseInterior;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;

/** Connects the public bus stop to the assigned farm's own entrance and front door. */
final class FarmhouseCommute {
    static final String ENTER = "main_farmhouse_enter";

    static final String PORCH = "spouse_porch";

    static final String HOME = "spouseHome";

    static boolean headingHome(NpcRuntimeState state) {
        return HOME.equals(state.activeScheduleKey()) || "alexMarriedHome".equals(state.activeScheduleKey());
    }

    private FarmhouseCommute() {}

    static NpcRoutePlanner.NpcRouteContext route(ServerLevel level, NpcRuntimeState state, BlockPos actor,
            NpcScheduleRuntimeService.TargetPoint target, SpouseResidence home) {
        var farm = home.farm();
        boolean headingHome = headingHome(state);
        var sourceFarm = FarmhouseInterior.farmAt(level,actor);
        boolean atFarm = farm.equals(sourceFarm);
        if (!headingHome && sourceFarm == null) return null;
        var destination = state.locationName();
        var steps = new ArrayList<NpcRoutePlanner.NpcRouteStep>();
        var inside = Vec3.atBottomCenterOf(home.position(9,1,8));
        var homePorch = home.porchOrNull();
        // A farm without a resolvable front door (uninitialized, or its house plan unsupported) has no porch to route
        // through. Wait for coordinates like any other unresolved commute instead of failing the server tick.
        if (homePorch == null)
            return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(destination,"missing_farmhouse_door","","");
        var porch = Vec3.atBottomCenterOf(homePorch);
        var privateGate = Vec3.atBottomCenterOf(farm.getWestEntryPos());
        var townGate = Vec3.atBottomCenterOf(InteriorPortalInteractionEvents.publicFarmExitTarget());
        var inHouse = home.contains(actor);
        if (sourceFarm != null && !inHouse) {
            var former = SpouseResidence.interiorAt(level,sourceFarm,actor);
            if (former != null) {
                var formerPorch = former.porchOrNull();
                if (formerPorch == null)
                    return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(destination,"missing_farmhouse_door","","");
                steps.add(NpcRoutePlanner.NpcRouteStep.walk("farmhouse_threshold",Vec3.atBottomCenterOf(former.position(9,1,8))));
                steps.add(NpcRoutePlanner.NpcRouteStep.warp("farmhouse_leave",Vec3.atBottomCenterOf(formerPorch)));
            }
        }
        if (headingHome) {
            if (sourceFarm != null && !atFarm) {
                steps.add(NpcRoutePlanner.NpcRouteStep.walk("former_farm_gate",Vec3.atBottomCenterOf(sourceFarm.getWestEntryPos())));
                steps.add(NpcRoutePlanner.NpcRouteStep.warp("town_farm_entry",townGate));
                steps.add(NpcRoutePlanner.NpcRouteStep.warp("farm_west_entry",privateGate));
            } else if (!atFarm) {
                String source = NpcRoutePlanner.fixedInteriorLocationAt(actor);
                if (com.stardew.craft.gingerisland.IslandClimate.contains(level.dimension(),actor)) {
                    LeoIslandRoute.leaveResort(steps,actor,state.npcId());
                    source = "fishshop";
                } else if (source.isBlank()) source = NpcRoutePlanner.outdoorSourceLocation(actor);
                var path = NpcLocationGraph.findRoute(source, "busstop");
                if (path == null && !source.equals("busstop"))
                    return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(destination,"missing_farm_commute","",source);
                var approach = NpcLocationGraph.toRouteSteps(level,path,townGate);
                if (approach.isEmpty()) {
                    if (path != null && !path.edges().isEmpty())
                        return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(destination,"missing_farm_gate_route","",source);
                    steps.add(NpcRoutePlanner.NpcRouteStep.walk("town_farm_gate", townGate));
                } else if ("fishshop".equals(source)) {
                    LeoIslandRoute.addBeachRoad(steps,approach,actor,false,"busstop");
                } else steps.addAll(approach);
                steps.add(NpcRoutePlanner.NpcRouteStep.warp("farm_west_entry", privateGate));
            }
            if (PORCH.equals(state.namedPointId()) || SpousePatio.POINT.equals(state.namedPointId())) {
                if (inHouse) {
                    steps.add(NpcRoutePlanner.NpcRouteStep.walk("main_farmhouse_threshold",inside));
                    steps.add(NpcRoutePlanner.NpcRouteStep.warp("main_farmhouse_leave",porch));
                }
            } else if (!inHouse) {
                steps.add(NpcRoutePlanner.NpcRouteStep.walk("main_farmhouse_porch", porch));
                steps.add(NpcRoutePlanner.NpcRouteStep.warp(ENTER, inside));
            }
            steps.add(NpcRoutePlanner.NpcRouteStep.walk(state.namedPointId(),target.position()));
        } else {
            if (inHouse) {
                steps.add(NpcRoutePlanner.NpcRouteStep.walk("main_farmhouse_threshold", inside));
                steps.add(NpcRoutePlanner.NpcRouteStep.warp("main_farmhouse_leave", porch));
            }
            steps.add(NpcRoutePlanner.NpcRouteStep.walk("farm_west_gate", Vec3.atBottomCenterOf(sourceFarm.getWestEntryPos())));
            steps.add(NpcRoutePlanner.NpcRouteStep.warp("town_farm_entry", townGate));
            if ("islandsouth".equals(destination) && "island".equals(state.activeScheduleKey()) && ResortGuest.of(state.npcId()) != null) {
                var ferry = LeoIslandRoute.resort(level,BlockPos.containing(townGate),state,target.position(),"busstop");
                if (!ferry.ready()) return ferry;
                steps.addAll(ferry.destinationSteps);
                return NpcRoutePlanner.NpcRouteContext.ready(destination,steps);
            }
            var path = NpcLocationGraph.findRoute("busstop", NpcRoutePlanner.canonicalLocation(destination));
            var onward = NpcLocationGraph.toRouteSteps(level, path, target.position());
            if (onward.isEmpty() && !destination.equals("busstop"))
                return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(destination,"missing_town_commute","",destination);
            steps.addAll(onward);
            if (onward.isEmpty()) steps.add(NpcRoutePlanner.NpcRouteStep.walk(state.namedPointId(),target.position()));
            else steps.set(steps.size()-1, NpcRoutePlanner.NpcRouteStep.walk(state.namedPointId(),target.position()));
        }
        return NpcRoutePlanner.NpcRouteContext.ready(destination,steps);
    }
}
