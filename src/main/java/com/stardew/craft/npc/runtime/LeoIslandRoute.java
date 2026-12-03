package com.stardew.craft.npc.runtime;

import com.stardew.craft.gingerisland.HutFirstParrot;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.gingerisland.WillyDockLanding;
import com.stardew.craft.gingerisland.WillyDockRooms;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

import static com.stardew.craft.npc.runtime.NpcRoutePlanner.NpcRouteStep;

/** Connected footpaths in the authored island. Only the treehouse doorway crosses between floors. */
final class LeoIslandRoute {
    private static final Vec3 SOUTH_BEACH = new Vec3(175.5,60,1903.5);
    private static final Vec3 BAR_WEST = new Vec3(167.5,60,1894.5);
    private static final Vec3 BAR_AISLE = new Vec3(167.5,60,1891.5);
    static final String BOAT_CROSSING = "leo_boat_to_island";
    private static final TicketType<BlockPos> BOAT_ARRIVAL =
            TicketType.create("stardewcraft_leo_boat_arrival", BlockPos::compareTo, 40);
    private static final Vec3 INNER = new Vec3(229.5, 48.0625, 1827.5);
    private static final Vec3 OUTER = new Vec3(226.5, 75.125, 1826.5);

    private record Junction(int x, double y, int z, Junction parent) {
        Vec3 feet() { return new Vec3(x + .5, y, z + .5); }
        List<Junction> ancestors() {
            var path = new ArrayList<Junction>();
            for (var node = this; node != null; node = node.parent) path.add(node);
            return path;
        }
    }

    private static final Junction FOOT = new Junction(225, 63, 1852, null);
    private static final Junction STAIR = new Junction(225, 71, 1840, FOOT);
    private static final Junction BRIDGE = new Junction(226, 75, 1833, STAIR);
    private static final Junction LANDING = new Junction(226, 75, 1828, BRIDGE);
    private static final Junction GATE = new Junction(238, 63, 1854, FOOT);
    private static final Junction SHRINE = new Junction(244, 63, 1850, GATE);
    private static final Junction JUNGLE = new Junction(222, 63, 1862, FOOT);
    private static final Junction FERNS = new Junction(213, 63, 1863, JUNGLE);
    private static final Junction BEND = new Junction(216, 63, 1870, JUNGLE);
    private static final Junction SAND = new Junction(204, 61, 1879, BEND);
    private static final Junction BEACH = new Junction(195, 60, 1907, SAND);
    private static final Junction CROSSING = new Junction(175, 60, 1876, SAND);
    private static final Junction WEST = new Junction(162, 60, 1879, CROSSING);
    private static final Junction CLEARING = new Junction(175, 62, 1863, CROSSING);
    private static final Junction EAST_BANK = new Junction(184, 62, 1845, CLEARING);
    private static final Junction NORTH_PATH = new Junction(172, 62, 1833, EAST_BANK);
    private static final Junction VOLCANO = new Junction(169, 62, 1812, NORTH_PATH);
    private static final Junction WEST_BANK = new Junction(144, 62, 1798, VOLCANO);
    private static final List<Junction> PATHS = List.of(FOOT, STAIR, BRIDGE, LANDING, GATE, SHRINE,
            JUNGLE, FERNS, BEND, SAND, BEACH, CROSSING, WEST, CLEARING, EAST_BANK, NORTH_PATH, VOLCANO, WEST_BANK);

    private static Junction nearest(Vec3 pos) {
        Junction best = FOOT;
        for (var node : PATHS)
            if (node.feet().distanceToSqr(pos) < best.feet().distanceToSqr(pos)) best = node;
        return best;
    }

    static List<NpcRouteStep> steps(BlockPos current, String point, Vec3 destination) {
        var steps = new ArrayList<NpcRouteStep>();
        Vec3 start = Vec3.atBottomCenterOf(current);
        boolean inside = HutFirstParrot.ROOM.contains(start);
        boolean entering = HutFirstParrot.ROOM.contains(destination);
        if (inside && !entering) {
            steps.add(NpcRouteStep.walk("leo_hut_exit", INNER));
            steps.add(NpcRouteStep.warp("leo_hut_outside", OUTER));
            start = OUTER;
        }
        if (!inside || !entering) {
            var from = nearest(start).ancestors();
            var to = nearest(entering ? OUTER : destination).ancestors();
            var common = from.stream().filter(to::contains).findFirst().orElseThrow();
            for (int i = 0; i <= from.indexOf(common); i++) walk(steps, from.get(i));
            for (int i = to.indexOf(common) - 1; i >= 0; i--) walk(steps, to.get(i));
            if (entering) {
                steps.add(NpcRouteStep.walk("leo_hut_entrance", OUTER));
                steps.add(NpcRouteStep.warp("leo_hut_inside", INNER));
            } else if (com.stardew.craft.port.PortJava.getLast(steps).target.distanceToSqr(destination) < .01) com.stardew.craft.port.PortJava.removeLast(steps);
        }
        steps.add(NpcRouteStep.walk(point, destination));
        return steps;
    }

    /** In SDV a villager uses the fish shop's back door as the warp to IslandSouth. */
    static NpcRoutePlanner.NpcRouteContext toIsland(ServerLevel level,
            BlockPos current, NpcRuntimeState state, Vec3 destination) {
        if (IslandClimate.contains(level.dimension(), current))
            return NpcRoutePlanner.NpcRouteContext.ready(state.locationName(), steps(current, state.namedPointId(), destination));
        Vec3 backDoor = Vec3.atBottomCenterOf(WillyDockRooms.OUTSIDE);
        var route = NpcLocationGraph.findRoute("town", "fishshop");
        var toShop = NpcLocationGraph.toRouteSteps(level, route, backDoor);
        if (toShop.isEmpty()) return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(
                state.locationName(), "missing_fish_shop_route", "", "town->fishshop");
        var path = new ArrayList<>(toShop);
        BlockPos dock = WillyDockLanding.FEET;
        path.add(NpcRouteStep.warp(BOAT_CROSSING, Vec3.atBottomCenterOf(dock)));
        path.addAll(steps(dock, state.namedPointId(), destination));
        return NpcRoutePlanner.NpcRouteContext.ready(state.locationName(), path);
    }

    // Bends on the existing footpath: saloon square, town bridge, beach slope, fish-shop pier.
    private static final List<Vec3> BEACH_ROAD = List.of(
            new Vec3(40.5,64,18.5), new Vec3(42.5,64,28.5), new Vec3(45.5,64,42.5),
            new Vec3(46.5,64,53.5), new Vec3(46.5,64,63.5), new Vec3(45.5,64,71.5), new Vec3(47.5,64,81.5),
            new Vec3(47.5,60,95.5), new Vec3(47.5,60,110.5), new Vec3(50.5,60,126.5),
            new Vec3(55.5,60,133.5), new Vec3(55.5,60,150.5), new Vec3(61.5,60,151.5));

    // The smithy is east of the river. Cross the stone bridge before joining the beach approach.
    private static final List<Vec3> SMITH_ROAD = java.util.stream.Stream.concat(List.of(
            new Vec3(106.5,64,36.5), new Vec3(106.5,64,49.5), new Vec3(92.5,64,49.5),
            new Vec3(77.5,64,49.5), new Vec3(65.5,64,48.5), new Vec3(48.5,64,48.5)).stream(),
            BEACH_ROAD.stream().skip(3)).toList();

    private static final List<Vec3> WILLOW_LANE_ROAD = java.util.stream.Stream.concat(List.of(
            new Vec3(-24.5,64,41.5), new Vec3(-11.5,64,41.5),
            new Vec3(1.5,64,41.5), new Vec3(13.5,64,41.5), new Vec3(21.5,64,41.5),
            new Vec3(22.5,64,44.5), new Vec3(32.5,64,46.5), new Vec3(41.5,64,47.5)).stream(),
            BEACH_ROAD.stream().skip(3)).toList();

    private static final List<Vec3> RANCH_ROAD = java.util.stream.Stream.concat(List.of(
            new Vec3(-91.5,64,25.5), new Vec3(-85.5,64,25.5), new Vec3(-85.5,64,31.5),
            new Vec3(-76.5,64,31.5), new Vec3(-66.5,64,31.5), new Vec3(-56.5,64,32.5),
            new Vec3(-52.5,64,34.5), new Vec3(-44.5,64,38.5), new Vec3(-39.5,64,39.5),
            new Vec3(-35.5,64,41.5)).stream(), WILLOW_LANE_ROAD.stream()).toList();

    private static final List<Vec3> LEAH_ROAD = java.util.stream.Stream.concat(List.of(
            new Vec3(-79.5,64,47.5), new Vec3(-78.5,64,39.5), new Vec3(-77.5,64,36.5)).stream(),
            RANCH_ROAD.stream().skip(3)).toList();

    // Elliott's cabin is already on the beach, north-east of the boardwalk.
    private static final List<Vec3> ELLIOTT_ROAD = java.util.stream.Stream.concat(List.of(
            new Vec3(80.5,60,105.5), new Vec3(78.5,60,114.5), new Vec3(73.5,60,123.5),
            new Vec3(66.5,60,127.5), new Vec3(56.5,60,129.5)).stream(),
            BEACH_ROAD.stream().skip(10)).toList();

    // Follow the hillside stairs from the carpenter's exterior entrance to the town road.
    private static final List<Vec3> MOUNTAIN_ROAD = java.util.stream.Stream.concat(List.of(
            new Vec3(28.5,81,-110.5), new Vec3(28.5,81,-101.5), new Vec3(31.5,81,-95.5),
            new Vec3(31.5,81,-85.5), new Vec3(32.5,79,-79.5), new Vec3(37.5,79,-79.5),
            new Vec3(41.5,77,-77.5), new Vec3(42.5,71,-72.5), new Vec3(41.5,67,-69.5),
            new Vec3(41.5,66,-59.5), new Vec3(41.5,66,-47.5), new Vec3(41.5,66,-35.5),
            new Vec3(41.5,66,-25.5), new Vec3(42.5,64,-16.5), new Vec3(42.5,64,-11.5),
            new Vec3(40.5,64,-7.5), new Vec3(40.5,64,5.5), new Vec3(37.5,64,9.5),
            new Vec3(37.5,64,15.5)).stream(), BEACH_ROAD.stream()).toList();

    private static final List<Vec3> SCIENCEHOUSE_STAIRS = List.of(
            new Vec3(33.5,51,-118.5), new Vec3(35.5,50,-119.5), new Vec3(35.5,50,-122.5),
            new Vec3(35.5,52,-125.5), new Vec3(37.5,53,-127.5), new Vec3(37.5,54,-129.5),
            new Vec3(35.5,55,-129.5), new Vec3(35.5,56,-127.5), new Vec3(35.5,57,-124.5),
            new Vec3(36.5,57,-118.5));

    private static void sciencehouseStairs(List<NpcRouteStep> steps, Vec3 start, double doorX, boolean upstairs) {
        // The last two hall cells are stairs, so use the level landing before them.
        var hall = new Vec3(doorX <= 30 ? 31.5 : 38.5,57,-118.5);
        var bedroom = new Vec3(doorX,58,-121.5);
        if (upstairs && start.y >= 58) return;
        if (!upstairs && start.y >= 57) steps.add(NpcRouteStep.via("resort_bedroom_hall",hall));

        var stairs = upstairs ? SCIENCEHOUSE_STAIRS : com.stardew.craft.port.PortJava.reversed(SCIENCEHOUSE_STAIRS);
        int first = 0;
        for (int i=1; i<stairs.size(); i++) {
            // The return flights overlap in plan. Choose the flight on the current floor.
            if (stairDistance(start,stairs.get(i)) < stairDistance(start,stairs.get(first))) first = i;
        }
        for (int i=first; i<stairs.size(); i++) steps.add(NpcRouteStep.via("resort_house_stair_"+i,stairs.get(i)));
        if (upstairs) {
            steps.add(NpcRouteStep.via("resort_bedroom_hall",hall));
            steps.add(NpcRouteStep.via("resort_bedroom_door",bedroom));
        }
    }

    private static double stairDistance(Vec3 start, Vec3 landing) {
        double y = start.y - landing.y;
        return start.distanceToSqr(landing) + 16 * y * y;
    }

    static void addBeachRoad(List<NpcRouteStep> route, List<NpcRouteStep> graph, BlockPos from, boolean outbound, String home) {
        List<Vec3> path = switch (home) {
            case "blacksmith" -> SMITH_ROAD;
            case "animalshop" -> RANCH_ROAD;
            case "samhouse" -> WILLOW_LANE_ROAD;
            case "haleyhouse" -> WILLOW_LANE_ROAD.subList(1, WILLOW_LANE_ROAD.size());
            case "leahhouse" -> LEAH_ROAD;
            case "elliotthouse" -> ELLIOTT_ROAD;
            case "sciencehouse", "sebastianroom" -> MOUNTAIN_ROAD;
            default -> BEACH_ROAD;
        };
        var road = outbound ? path : com.stardew.craft.port.PortJava.reversed(path);
        for (var step : graph) {
            String door = outbound ? "graph_outdoor_fishshop" : "graph_outdoor_" + home;
            if (step.pointId.equals(door)) {
                int first = 0;
                if (route.isEmpty() || outbound) {
                    Vec3 start = outbound && !route.isEmpty() && com.stardew.craft.port.PortJava.getLast(route).pointId.startsWith("graph_outdoor_exit_")
                            ? com.stardew.craft.port.PortJava.getLast(route).target : Vec3.atBottomCenterOf(from);
                    for (int i = 1; i < road.size(); i++)
                        if (road.get(i).distanceToSqr(start) < road.get(first).distanceToSqr(start)) first = i;
                }
                // Visitors leaving the upstairs bedrooms have the longest walk
                // to the ferry. Keep the beach and door approaches at normal pace.
                double speed = outbound && path == MOUNTAIN_ROAD ? 1.15 : 1.0;
                for (int i = first; i < road.size(); i++) {
                    route.add(NpcRouteStep.via("resort_coast_road_" + i, road.get(i), speed));
                }
            }
            route.add(step);
            if (!outbound && home.equals("busstop") && step.pointId.equals("graph_outdoor_exit_fishshop"))
                for (int i=0;i<road.size();i++) route.add(NpcRouteStep.via("resort_coast_road_"+i,road.get(i)));
        }
    }

    /** Resort staff use the same ferry as Leo. Walk round the west end of the bar to reach its service side. */
    static NpcRoutePlanner.NpcRouteContext resort(ServerLevel level, BlockPos current, NpcRuntimeState state, Vec3 target, String outdoorOrigin) {
        boolean onIsland = IslandClimate.contains(level.dimension(), current);
        boolean gus = "gus".equals(state.npcId());
        var guest = ResortGuest.of(state.npcId());
        if (!gus && guest == null) return null;
        String hometown = gus ? "saloon" : guest.home();
        boolean outbound = "islandsouth".equals(state.locationName());
        boolean upperBedroom = hometown.equals("sciencehouse");
        var interior = NpcRoutePlanner.fixedInteriorLocationAt(current);
        if ((upperBedroom || hometown.equals("sebastianroom"))
                && "carpenter_shop".equals(com.stardew.craft.interior.InteriorRegionRegistry.fixedInteriorIdAt(current))) {
            interior = hometown;
        }
        double bedroomDoorX = "maru".equals(state.npcId()) ? 29.5 : 40.5;
        if (!onIsland && !outbound && hometown.equals(interior)) {
            var steps = new ArrayList<NpcRouteStep>();
            if (upperBedroom) sciencehouseStairs(steps,Vec3.atBottomCenterOf(current),bedroomDoorX,true);
            steps.add(NpcRouteStep.walk(state.namedPointId(),target));
            return NpcRoutePlanner.NpcRouteContext.ready(state.locationName(),steps);
        }
        if (!onIsland && !outbound && !interior.isBlank() && !"fishshop".equals(interior)) return null;
        var route = new ArrayList<NpcRouteStep>();
        Vec3 quay = Vec3.atBottomCenterOf(WillyDockLanding.FEET);
        Vec3 backDoor = Vec3.atBottomCenterOf(WillyDockRooms.OUTSIDE);
        var room = guest == null ? null : guest.room();
        boolean inChangingRoom = room != null && room.contains(current);
        if (outbound) {
            if (!onIsland) {
                if (!"fishshop".equals(interior)) {
                    var graph = NpcLocationGraph.findRoute(interior.isBlank() ? outdoorOrigin : interior, "fishshop");
                    var approach = NpcLocationGraph.toRouteSteps(level, graph, backDoor);
                    if (approach.isEmpty()) return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(
                            state.locationName(), "missing_fish_shop_route", "", "resort departure");
                    if (upperBedroom && hometown.equals(interior) && current.getY() >= 53)
                        sciencehouseStairs(route,Vec3.atBottomCenterOf(current),bedroomDoorX,false);
                    addBeachRoad(route, approach, current, true, outdoorOrigin.equals("busstop") ? outdoorOrigin : hometown);
                } else route.add(NpcRouteStep.walk("resort_fishshop_door", backDoor));
                route.add(NpcRouteStep.warp(BOAT_CROSSING, quay));
            }
            if (!onIsland || current.getZ() > 1903) route.add(NpcRouteStep.via("resort_beach", SOUTH_BEACH));
            if (gus) {
                if (!onIsland || current.getZ() > 1892) route.add(NpcRouteStep.via("resort_bar_west", BAR_WEST));
                route.add(NpcRouteStep.via("resort_bar_service_aisle", BAR_AISLE));
            } else if (room != null && (inChangingRoom || room.hasStation(state.namedPointId()))) {
                route.add(NpcRouteStep.via("resort_changing_aisle", room.aisle()));
            }
            route.add(NpcRouteStep.walk(state.namedPointId(), target));
        } else {
            if (onIsland) leaveResort(route,current,state.npcId());
            String origin = onIsland || "fishshop".equals(interior) ? "fishshop" : "town";
            var home = NpcLocationGraph.toRouteSteps(level, NpcLocationGraph.findRoute(origin, hometown), null);
            if (home.isEmpty()) return NpcRoutePlanner.NpcRouteContext.waitingForCoordinates(
                    state.locationName(), "missing_" + hometown + "_route", "", "resort return");
            addBeachRoad(route, home, current, false, hometown);
            if (upperBedroom) sciencehouseStairs(route,com.stardew.craft.port.PortJava.getLast(home).target,bedroomDoorX,true);
            route.add(NpcRouteStep.walk(state.namedPointId(),target));
        }
        return NpcRoutePlanner.NpcRouteContext.ready(state.locationName(), route);
    }

    static void leaveResort(List<NpcRouteStep> route, BlockPos current, String npc) {
        var guest = ResortGuest.of(npc);
        var room = guest == null ? null : guest.room();
        if (room != null && room.contains(current)) route.add(NpcRouteStep.via("resort_changing_aisle",room.aisle()));
        if ("gus".equals(npc) && current.getZ()<1893) route.add(NpcRouteStep.via("resort_bar_service_aisle",BAR_AISLE));
        if ("gus".equals(npc) && current.getZ()<1895) route.add(NpcRouteStep.via("resort_bar_west",BAR_WEST));
        if (current.getZ()<1903) route.add(NpcRouteStep.via("resort_beach",SOUTH_BEACH));
        route.add(NpcRouteStep.walk("resort_quay",net.minecraft.world.phys.Vec3.atBottomCenterOf(WillyDockLanding.FEET)));
        route.add(NpcRouteStep.warp("resort_return_to_fishshop",net.minecraft.world.phys.Vec3.atBottomCenterOf(WillyDockRooms.OUTSIDE)));
    }

    /** Stream the quay for the crossing. The island has no resident NPC chunk lease. */
    static boolean quayReady(ServerLevel level) {
        var quay = WillyDockLanding.FEET;
        if (level.isPositionEntityTicking(quay)) return true;
        level.getChunkSource().addRegionTicket(BOAT_ARRIVAL, new ChunkPos(quay), 2, quay);
        return false;
    }

    private static void walk(List<NpcRouteStep> steps, Junction junction) {
        steps.add(NpcRouteStep.walk("leo_path_" + junction.x + "_" + junction.z, junction.feet()));
    }
}
