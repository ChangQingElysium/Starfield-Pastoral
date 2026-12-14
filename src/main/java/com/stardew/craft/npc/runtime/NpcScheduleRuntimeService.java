package com.stardew.craft.npc.runtime;

import com.stardew.craft.server.ServerScopedState;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.api.v1.world.StardewWorldAnchors;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.npc.data.NpcCapabilityProfile;
import com.stardew.craft.npc.data.NpcScheduleCompiler;
import com.stardew.craft.npc.data.NpcLocationAnchor;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.festival.FestivalDefinition;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.desert.DesertFestivalNpcVisitService;
import com.stardew.craft.festival.desert.DesertFestivalService;
import com.stardew.craft.festival.desert.DesertFestivalVendorService;
import com.stardew.craft.festival.nightmarket.NightMarketNpcVisitService;
import com.stardew.craft.festival.squid.SquidFestService;
import com.stardew.craft.festival.trout.TroutDerbyService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Comparator;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Prototype schedule runtime: resolves the active checkpoint from schedule data by Stardew time.
 */
@SuppressWarnings("null")
public final class NpcScheduleRuntimeService {
    private static final String[] WEEKDAY_NAMES = {"monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"};
    private static final String[] WEEKDAY_SHORT = {"mon", "tue", "wed", "thu", "fri", "sat", "sun"};
    private static boolean warnedMissingTownAnchor;
    private static final Map<String, ScheduleKeyTrace> LAST_KEY_TRACE = ServerScopedState.track("NpcScheduleRuntimeService.LAST_KEY_TRACE", new LinkedHashMap<>());
    private static final Set<String> MAIL_POLICY_LOGGED = ServerScopedState.track("NpcScheduleRuntimeService.MAIL_POLICY_LOGGED", new HashSet<>());
    private static final Set<String> UNKNOWN_CONDITION_LOGGED = ServerScopedState.track("NpcScheduleRuntimeService.UNKNOWN_CONDITION_LOGGED", new HashSet<>());

    // Schedule resolution cache: only re-resolve when game clock changes.
    private static long cachedClockRevision = -1;
    private static int cachedScheduleClock = Integer.MIN_VALUE;
    private static String cachedWeather = "";
    private static int cachedAbsoluteDay = Integer.MIN_VALUE;
    private static boolean cachedDesertFestivalDay;
    private static boolean cachedTroutDerbyDay;
    private static boolean cachedSquidFestDay;
    private static long cachedDataRevision = -1;
    private static long lastResolutionTick = Long.MIN_VALUE;
    private static final Map<String, CursorEntry> CURSORS = ServerScopedState.track("NpcScheduleRuntimeService.CURSORS", new java.util.HashMap<>());
    private record CursorEntry(String plan, NpcScheduleCursor cursor) {}

    public static void clearExecutionState() { CURSORS.clear(); invalidateCache(); }

    private NpcScheduleRuntimeService() {
    }

    public static void tick(ServerLevel level) {
        StardewTimeManager timeManager = StardewTimeManager.get();
        int currentTime = minutesToScheduleClock(timeManager.getCurrentTime());
        int absoluteDay = timeManager.getAbsoluteDay();
        boolean desertFestivalDay = DesertFestivalService.isFestivalDay();
        boolean troutDerbyDay = TroutDerbyService.isFestivalDay();
        boolean squidFestDay = SquidFestService.isFestivalDay();
        String activeWeather = WeatherManager.getCurrentWeather(level);
        if (activeWeather == null) activeWeather = "";

        // Skip full re-resolution if clock and weather haven't changed since last tick.
        if (lastResolutionTick != Long.MIN_VALUE && level.getGameTime()-lastResolutionTick < 20
            && cachedClockRevision == timeManager.getClockRevision()
            && cachedDataRevision == NpcDataRegistry.revision() && currentTime == cachedScheduleClock && activeWeather.equals(cachedWeather)
            && absoluteDay == cachedAbsoluteDay && desertFestivalDay == cachedDesertFestivalDay
            && troutDerbyDay == cachedTroutDerbyDay && squidFestDay == cachedSquidFestDay) {
            return;
        }
        lastResolutionTick = level.getGameTime();
        cachedScheduleClock = currentTime;
        cachedClockRevision = timeManager.getClockRevision();
        cachedDataRevision = NpcDataRegistry.revision();
        cachedWeather = activeWeather;
        cachedAbsoluteDay = absoluteDay;
        cachedDesertFestivalDay = desertFestivalDay;
        cachedTroutDerbyDay = troutDerbyDay;
        cachedSquidFestDay = squidFestDay;

        NpcRuntimeDataManager runtimeData = NpcRuntimeDataManager.get(level);
        boolean changed = false;

        for (Map.Entry<String, NpcCapabilityProfile> entry : NpcDataRegistry.capabilities().entrySet()) {
            NpcCapabilityProfile profile = entry.getValue();
            if (!profile.implemented()) {
                continue;
            }

            String npcId = profile.npcId();
            NpcRuntimeState state = runtimeData.getOrCreate(npcId);
            if (state.restsAfterFestival(absoluteDay) || state.isHiddenOnDay(absoluteDay)) {
                changed |= state.clearSchedule();
                CURSORS.remove(npcId);
                continue;
            }
            ScheduleNode activeNode = resolveActiveNode(level, npcId, NpcDataRegistry.schedules().get(npcId), currentTime, timeManager, activeWeather);
            if (activeNode == null) {
                changed |= state.clearSchedule();
                CURSORS.remove(npcId);
                continue;
            }

            boolean stateChanged = false;
            if (!activeNode.scheduleKey().equalsIgnoreCase(state.activeScheduleKey())) {
                state.setActiveScheduleKey(activeNode.scheduleKey());
                stateChanged = true;
            }
            if (state.scheduleCheckpoint() != activeNode.checkpoint()) {
                state.setScheduleCheckpoint(activeNode.checkpoint());
                stateChanged = true;
            }
            if (!activeNode.locationName().equalsIgnoreCase(state.locationName())) {
                state.setLocationName(activeNode.locationName());
                stateChanged = true;
            }
            if (state.tileX() != activeNode.tileX()) {
                state.setTileX(activeNode.tileX());
                stateChanged = true;
            }
            if (state.tileY() != activeNode.tileY()) {
                state.setTileY(activeNode.tileY());
                stateChanged = true;
            }
            if (state.facing() != activeNode.facing()) {
                state.setFacing(activeNode.facing());
                stateChanged = true;
            }
            if (state.scheduleNodeIndex() != activeNode.index()) {
                state.setScheduleNodeIndex(activeNode.index());
                stateChanged = true;
            }
            if (!activeNode.routeBehaviorToken().equals(state.routeBehaviorToken())) {
                state.setRouteBehaviorToken(activeNode.routeBehaviorToken());
                stateChanged = true;
            }
            if (!activeNode.namedPointId().equals(state.namedPointId())) {
                state.setNamedPointId(activeNode.namedPointId());
                stateChanged = true;
            }

            if (stateChanged) {
                changed = true;
            }
        }

        if (changed) {
            runtimeData.setDirty();
        }
    }

    /** Force cache invalidation (e.g. after server context reset or data reload). */
    public static void invalidateCache() {
        cachedDataRevision = -1;
        NpcSchedulePlans.clear();
        cachedScheduleClock = Integer.MIN_VALUE;
        cachedWeather = "";
        cachedAbsoluteDay = Integer.MIN_VALUE;
        cachedDesertFestivalDay = false;
        cachedTroutDerbyDay = false;
        cachedSquidFestDay = false;
    }

    public static boolean isDesertFestivalMarlonOverride(String npcId) {
        return npcId != null && "marlon".equalsIgnoreCase(npcId) && DesertFestivalService.isFestivalDay();
    }

    public static TargetPoint resolveDesertFestivalMarlonTarget() {
        return new TargetPoint(Vec3.atBottomCenterOf(com.stardew.craft.festival.desert.DesertFestivalMap.tile(19, 6)), false, false);
    }

    public static int desertFestivalMarlonFacing() {
        return 2;
    }

    public static TargetPoint resolveWorldTarget(ServerLevel level, NpcRuntimeState state, Vec3 defaultPosition) {
        if (state == null) {
            return defaultPosition == null ? null : new TargetPoint(defaultPosition, true, false);
        }

        if (state.activeScheduleKey().isBlank()) return null;
        if (FarmhouseCommute.headingHome(state)) {
            var farm = com.stardew.craft.farm.SpouseResidence.of(level, state.npcId());
            if (farm == null) return null;
            if (SpousePatio.POINT.equals(state.namedPointId())) {
                var patio = SpousePatio.of(state.npcId());
                var spot = patio == null ? null : patio.spot(farm);
                return spot == null ? null : new TargetPoint(net.minecraft.world.phys.Vec3.atBottomCenterOf(spot), false, false);
            }
            var position = FarmhouseCommute.PORCH.equals(state.namedPointId()) ? net.minecraft.world.phys.Vec3.atBottomCenterOf(farm.porchStandingSpot())
                    : FamilyMorning.targetAt(level, farm, state.npcId(), state.namedPointId());
            return position == null ? null : new TargetPoint(position, false, true);
        }
        if (FarmhouseUpgrades.ROBIN_WORK_POINT.equals(state.namedPointId())) {
            var work = FarmhouseUpgrades.activeRobinWork(level);
            return work == null ? null : new TargetPoint(work.position(), false, false);
        }
        // --- Named-point override (project-native "@point_id" schedule format) ---
        // This bypasses anchor lookup and returns the exact world position from route_points.json.
        String pointId = state.namedPointId();
        if (pointId != null && !pointId.isBlank()) {
            var registered=StardewWorldAnchors.resolve(pointId);
            Vec3 position=NpcRoutePlanner.pointFromConfig(level,pointId,null);
            if(position==null) return null;
            var point=NpcSupportTarget.point(pointId);
            boolean indoor=registered.isPresent()?registered.get().indoor():point!=null && point.has("indoor") && point.get("indoor").getAsBoolean();
            position=NpcSupportTarget.routePosition(level,pointId,position);
            return position==null?null:new TargetPoint(position,false,indoor);
        }

        // --- Anchor lookup (legacy tile-offset or per-location anchor) ---
        String location = canonicalLocation(state.locationName());
        NpcLocationAnchor anchor = NpcDataRegistry.locationAnchors().get(location);
        if (anchor != null) {
            if (anchor.useScheduleTileOffset()) {
                double x = anchor.x() + state.tileX();
                double z = anchor.z() + state.tileY();
                Vec3 position=NpcTargetSurface.resolve(level,new Vec3(x,anchor.y(),z),anchor.useGroundHeight(),anchor.indoor());
                return position==null?null:new TargetPoint(position,false,anchor.indoor());
            }

            String reference=anchor.indoor()?anchor.indoorEntryPoint():anchor.outdoorDoorPoint();
            if(!reference.isBlank() && NpcRoutePlanner.pointFromConfig(level,reference,null)==null) return null;
            Vec3 anchorPosition = NpcRoutePlanner.anchorPosition(location, anchor);
            if (anchorPosition == null) {
                return null;
            }
            boolean useGroundHeight = anchor.portalTarget().isBlank() && anchor.useGroundHeight();
            Vec3 position=NpcTargetSurface.resolve(level,anchorPosition,useGroundHeight,anchor.indoor());
            return position==null?null:new TargetPoint(position,false,anchor.indoor());
        }

        if ("town".equals(location) && !warnedMissingTownAnchor) {
            warnedMissingTownAnchor = true;
        }
        return null;
    }

    public static ScheduleKeyTrace getLastKeyTrace(String npcId) {
        if (npcId == null) {
            return null;
        }
        return LAST_KEY_TRACE.get(npcId.toLowerCase(Locale.ROOT));
    }

    private static String canonicalLocation(String locationName) {
        if (locationName == null || locationName.isBlank()) {
            return "";
        }
        String raw = locationName.trim().toLowerCase(Locale.ROOT);
        return NpcDataRegistry.locationAliases().getOrDefault(raw, raw);
    }

    private static ScheduleNode weddingDay(ServerLevel level, String npc, com.stardew.craft.farm.SpouseResidence home,
                                            int day, int clock) {
        var friends = NpcFriendshipDataManager.get(level);
        var farmer = friends.spouseOwner(npc);
        var bond = friends.get(farmer,npc);
        if (bond.weddingDay() != day || bond.isRoommate()) return null;
        if (com.stardew.craft.cutscene.server.WakeUpEventQueueData.get(level).getQueue(farmer).contains(NpcMarriage.CEREMONY)
                || com.stardew.craft.cutscene.server.WeddingProcession.atAltar(npc))
            return new ScheduleNode(FarmhouseCommute.HOME,600,"farmhouse",0,0,2,"",FarmhouseInterior.BEDSIDE,0);
        if (!bond.celebratingOn(day)) return null;
        if (clock < 1300) {
            int facing = (home.porchFacing().get2DDataValue()+2)%4;
            return new ScheduleNode(FarmhouseCommute.HOME,600,"farm",0,0,facing,"",FarmhouseCommute.PORCH,1);
        }
        if (clock < 2200) return new ScheduleNode(FarmhouseCommute.HOME,1300,"farmhouse",0,0,0,"",FarmhouseInterior.KITCHEN,2);
        return new ScheduleNode(FarmhouseCommute.HOME,2200,"farmhouse",0,0,0,npc+"_sleep",FarmhouseInterior.BED,3);
    }

    private static ScheduleNode resolveActiveNode(ServerLevel level,
                                                  String npcId,
                                                  JsonObject scheduleRoot,
                                                  int currentTime,
                                                  StardewTimeManager timeManager,
                                                  String activeWeather) {
        var spouseHome = com.stardew.craft.farm.SpouseResidence.of(level, npcId);
        if (spouseHome != null) {
            var wedding = weddingDay(level, npcId, spouseHome, timeManager.getAbsoluteDay(), currentTime);
            if (wedding != null) return wedding;
        }
        boolean hasRainShelter = timeManager.getCurrentYear() == 1 && "GreenRain".equalsIgnoreCase(activeWeather)
                && scheduleRoot != null && scheduleRoot.has("GreenRain");
        boolean marriedDesertDay = spouseHome != null && DesertFestivalService.isFestivalDay();
        if ("leo".equals(npcId)) {
            if (!com.stardew.craft.gingerisland.HutFirstParrot.leoLivesOnIsland(level)) return null;
            if (com.stardew.craft.gingerisland.LeoMainlandArrival.hasMovedIn(level)) {
                scheduleRoot = NpcDataRegistry.schedules().get("leo_mainland");
                var festivalStall = festivalScheduleNode(level, npcId, currentTime, scheduleRoot);
                if (festivalStall != null) {
                    CURSORS.remove(npcId);
                    return festivalStall;
                }
            } else if (com.stardew.craft.gingerisland.LeoMainlandArrival.hasDeparted(level)) {
                return new ScheduleNode("leoArrival", 600, "mountain", 16, 8, 2, "", "leo_mountain_arrival", 0);
            } else {
                activeWeather = com.stardew.craft.gingerisland.IslandWeather.host(level, com.stardew.craft.gingerisland.HutFirstParrot.PERCH)
                    .map(id -> com.stardew.craft.gingerisland.IslandWeather.forecast(level, id).rain() ? "rain" : "sun")
                    .orElse("sun");
            }
        } else if (!hasRainShelter) {
            // NPC.TryLoadSchedule gives first-year shelter priority over island visits and Robin's work.
            ScheduleNode festival = null;
            if (spouseHome == null) {
                festival = festivalScheduleNode(level, npcId, currentTime, scheduleRoot);
            } else if (marriedDesertDay && DesertFestivalVendorService.isSelectedVendor(npcId)) {
                // SetupMerchantSchedule ends with /2400 bed. Married bed routes lead to the farm.
                festival = currentTime >= DesertFestivalVendorService.closeTime()
                        ? new ScheduleNode(FarmhouseCommute.HOME, DesertFestivalVendorService.closeTime(),
                                "farmhouse", 0, 0, 0, npcId + "_sleep", FarmhouseInterior.BED, 0)
                        : resolveDesertFestivalVendorNode(npcId, currentTime);
            }
            if (festival != null) {
                // On departure, resume at the current time instead of replaying the morning route.
                CURSORS.remove(npcId);
                return festival;
            }
            if ("robin".equals(npcId)) {
                var work = FarmhouseUpgrades.activeRobinWork(level);
                if (work != null) return new ScheduleNode("farmhouseConstruction", 600, work.location(),
                        0, 0, work.facing(), "robin_farmhouse_hammer", FarmhouseUpgrades.ROBIN_WORK_POINT, 0);
            }
            var resortGuest = ResortGuest.of(npcId);
            if (resortGuest != null) {
                var visitor = resortVisit(level,npcId,resortGuest,currentTime);
                if (visitor != null) {
                    if (spouseHome != null && currentTime >= 1800 && visitor.namedPointId().equals(resortGuest.bed()))
                        return new ScheduleNode(FarmhouseCommute.HOME, currentTime >= 2200 ? 2200 : 1800, "farmhouse", 0, 0, 0,
                                currentTime >= 2200 ? npcId + "_sleep" : "", currentTime >= 2200
                                        ? FarmhouseInterior.BED : FarmhouseInterior.KITCHEN, 0);
                    return visitor;
                }
            }
            if ("gus".equals(npcId) && currentTime >= 900
                    && com.stardew.craft.gingerisland.ResortVisitors.visitingToday(level, npcId)) {
                if (currentTime < 1800) return new ScheduleNode("island", 900, "islandsouth", 14, 21, 2, "dialogue:stardewcraft.npc.gus.islandsouth_14_21", "ginger_resort_bar", 0);
                if (currentTime < 2430) return new ScheduleNode("island", 1800, "saloon", 10, 18, 2, "", "gus_schedule_02", 1);
                return new ScheduleNode("island", 2430, "saloon", 0, 0, 1, "gus_sleep", "gus_schedule_05", 2);
            }
        }
        if (spouseHome != null && !hasRainShelter) {
            var plan = marriedDay(level, npcId, scheduleRoot, timeManager, activeWeather, marriedDesertDay);
            String outing = plan.key();
            NpcScheduleCompiler.Node active = null;
            int departure = 610;
            for (var node : plan.nodes()) {
                int next = plan.departure(node, spouseHome, departure);
                if (next > currentTime) break;
                active = node;
                departure = next;
            }
            if (active != null && !active.location().equals("farmhouse"))
                return new ScheduleNode(outing, departure, active.location(), active.tileX(),
                        active.tileY(), active.facing(), active.behavior(), active.point(), active.index());
            int day = timeManager.getAbsoluteDay();
            var actor = NpcSpawnManager.getTrackedNpc(level, npcId);
            boolean visitedKitchen = actor != null && actor.getPersistentData().getInt("FarmhouseKitchenDay") == day;
            boolean roommate = "krobus".equals(npcId);
            boolean night = currentTime >= 2200 || currentTime < 600;
            var duty = night ? null : FamilyMorning.resolve(level,npcId,spouseHome,outing,activeWeather,timeManager);
            if (duty != null) {
                if (duty.furnitureSpot() != null) {
                    int facing = (spouseHome.interiorFacing(duty.localFacing()).get2DDataValue() + 2) % 4;
                    return new ScheduleNode(FarmhouseCommute.HOME,600,"farmhouse",0,0,facing,"",FamilyMorning.FURNITURE,0);
                }
                if (duty.topic().startsWith("spouseRoom_") && visitedKitchen) {
                    boolean frog = duty.localFacing() == net.minecraft.core.Direction.SOUTH && spouseHome.hasRescuedFrogHabitat(level);
                    var direction = spouseHome.interiorFacing(frog ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
                    return new ScheduleNode(FarmhouseCommute.HOME,600,"farmhouse",0,0,(direction.get2DDataValue()+2)%4,"",
                            frog ? FarmhouseInterior.FROG_SPOT : FarmhouseInterior.ROOM,1);
                }
                String point = duty.bedside() ? (roommate ? FarmhouseInterior.ROOM : FarmhouseInterior.BEDSIDE) : FarmhouseInterior.KITCHEN;
                int facing = duty.bedside() ? (spouseHome.interiorFacing(net.minecraft.core.Direction.EAST).get2DDataValue() + 2) % 4 : 0;
                return new ScheduleNode(FarmhouseCommute.HOME,600,"farmhouse",0,0,facing,"",point,0);
            }
            var patio = SpousePatio.of(npcId);
            if (currentTime >= 600 && patio != null) {
                var visit = patio.visit(level,npcId,spouseHome,timeManager,activeWeather,outing);
                if (visit == SpousePatio.Visit.OUTSIDE)
                    return new ScheduleNode(FarmhouseCommute.HOME,600,"farm",0,0,patio.facing(),patio.activity(),SpousePatio.POINT,0);
                if (visit == SpousePatio.Visit.KITCHEN)
                    return new ScheduleNode(FarmhouseCommute.HOME,currentTime < 1300 ? 600 : 1300,"farmhouse",0,0,0,"",FarmhouseInterior.KITCHEN,1);
            }
            if (currentTime >= 600 && currentTime < 1300
                    && SpousePorch.visit(level,npcId,spouseHome,timeManager,activeWeather,outing)) {
                int facing = (spouseHome.porchFacing().get2DDataValue()+2)%4;
                return new ScheduleNode(FarmhouseCommute.HOME,600,"farm",0,0,facing,"",FarmhouseCommute.PORCH,0);
            }
            if (roommate && night)
                return new ScheduleNode(FarmhouseCommute.HOME, 2200, "farmhouse", 0, 0, 2, "", FarmhouseInterior.ROOM, 2);
            String point = night ? FarmhouseInterior.BED : FarmhouseInterior.KITCHEN;
            return new ScheduleNode(FarmhouseCommute.HOME, night ? 2200 : 600, "farmhouse",
                    0, 0, 0, night ? npcId + "_sleep" : "", point, night ? 2 : 0);
        }
        if (scheduleRoot == null) {
            return null;
        }

        String scheduleKey = selectScheduleKey(level, npcId, scheduleRoot, timeManager, activeWeather);
        if (scheduleKey == null) {
            return null;
        }

        JsonObject activeSchedule = resolveScheduleObjectWithGoto(level, npcId, scheduleRoot, scheduleKey);
        if (activeSchedule == null) {
            return null;
        }
        // NPC.changeScheduleForLocationAccessibility replaces the entire day, even before
        // the first railroad stop. Shipped vanilla schedules have no Railroad_Replacement.
        if (timeManager.getAbsoluteDay() <= 31 && NpcSchedulePlans.nodes(activeSchedule).stream()
                .anyMatch(node -> "railroad".equals(node.location()))) {
            scheduleKey = scheduleRoot.has("default") ? "default" : "spring";
            activeSchedule = resolveScheduleObjectWithGoto(level, npcId, scheduleRoot, scheduleKey);
            if (activeSchedule == null) return null;
        }
        List<ScheduleNode> nodes = new ArrayList<>();
        for (var node : NpcSchedulePlans.nodes(activeSchedule)) {
            nodes.add(new ScheduleNode(scheduleKey,node.time(),node.location(),node.tileX(),node.tileY(),
                    node.facing(),node.behavior(),node.point(),node.index()));
        }

        if (nodes.isEmpty()) {
            return null;
        }

        nodes.sort(Comparator.comparingInt(ScheduleNode::checkpoint));
        for (int i = 0; i < nodes.size(); i++) {
            ScheduleNode node = nodes.get(i);
            nodes.set(i, node.withIndex(i));
        }

        String planId = timeManager.getAbsoluteDay()+":"+NpcDataRegistry.revision()+":"+scheduleKey
                +":"+timeManager.getClockRevision();
        CursorEntry cursor = CURSORS.get(npcId);
        if (cursor == null || !cursor.plan().equals(planId)) {
            var execution=new NpcScheduleCursor();
            var saved=NpcRuntimeDataManager.get(level).states().get(npcId);
            if (cursor==null && timeManager.getClockRevision()==0 && saved!=null && saved.actualPosition()!=null
                    && saved.actualPosition().day()==timeManager.getAbsoluteDay()
                    && saved.activeScheduleKey().equals(scheduleKey)) {
                int savedIndex=saved.scheduleNodeIndex();
                if (savedIndex>=0 && savedIndex<nodes.size()
                        && saved.scheduleCheckpoint()<=currentTime
                        && nodes.get(savedIndex).checkpoint()==saved.scheduleCheckpoint())
                    execution.resume(savedIndex,currentTime);
            }
            cursor = new CursorEntry(planId,execution);
            CURSORS.put(npcId,cursor);
        }
        boolean arrived = false;
        var npc = NpcSpawnManager.getTrackedNpc(level,npcId);
        var previous = NpcRuntimeDataManager.get(level).states().get(npcId);
        if (npc != null && previous != null) {
            arrived = NpcCentralMovementService.hasReachedScheduleTarget(level,npc,previous);
        }
        var checkpoints=nodes.stream().map(ScheduleNode::checkpoint).toList();
        if (("leo".equals(npcId) && npc == null) || NpcTravelStatus.maySkip(npcId,level.getGameTime())) {
            cursor.cursor().skipToDue(checkpoints,currentTime);
            NpcTravelStatus.clear(npcId);
        }
        int selected = cursor.cursor().select(checkpoints,currentTime,arrived);
        if (selected < 0) return null;
        ScheduleNode active = nodes.get(selected);
        if (scheduleRoot.has("_point_replacements")) for (var replacement : scheduleRoot.getAsJsonArray("_point_replacements")) {
            var rule = replacement.getAsJsonObject();
            if (active.namedPointId().equals(rule.get("from").getAsString())
                    && NpcScheduleRules.matches(rule,ruleContext(level,npcId,scheduleRoot,timeManager,activeWeather)))
                active = new ScheduleNode(active.scheduleKey(),active.checkpoint(),rule.get("location").getAsString(),
                        0,0,rule.get("facing").getAsInt(),active.routeBehaviorToken(),rule.get("to").getAsString(),active.index());
        }
        return active;
    }

    private static ScheduleNode resortVisit(ServerLevel level, String npcId, ResortGuest profile, int clock) {
        return resortVisit(level, npcId, profile, clock, NpcSpawnManager.getTrackedNpc(level,npcId), null, false);
    }

    /** {@code host} null is the resort of the valley's island copy; otherwise that farm's island copy. */
    private static ScheduleNode resortVisit(ServerLevel level, String npcId, ResortGuest profile, int clock,
                                            com.stardew.craft.entity.npc.StardewNpcEntity npc, com.stardew.craft.farm.FarmInstance host, boolean freshDressed) {
        var roster = clock < profile.departure() ? List.<String>of()
                : com.stardew.craft.gingerisland.ResortVisitors.roster(level, host);
        if (!roster.contains(npcId)) {
            if (npc != null && npc.wearsBeachAttire()) npc.setBeachAttire(false);
            return null;
        }
        String changingPoint = profile.changingPoint(level, roster, npcId, host);
        boolean hasChangingRoom = !changingPoint.isEmpty();
        var room = hasChangingRoom ? NpcRoutePlanner.pointFromConfig(level, changingPoint, null) : null;
        // A stand-in body first seen mid-afternoon is already changed, as the villager would be.
        boolean dressed = npc != null ? npc.wearsBeachAttire() : freshDressed && hasChangingRoom;
        if (dressed && !hasChangingRoom) {
            npc.setBeachAttire(false);
            dressed = false;
            NpcActorPersistence.capture(npc);
        }
        boolean changing = npc != null && room != null && npc.position().distanceToSqr(room) < .65
                && profile.room().contains(npc.blockPosition());
        if (changing && clock >= 1150) {
            dressed = clock < 1730;
            if (npc.wearsBeachAttire() != dressed) {
                npc.setBeachAttire(dressed);
                NpcActorPersistence.capture(npc);
            }
        }
        if (clock >= 1800 && (!hasChangingRoom || !dressed))
            return new ScheduleNode("island",1800,profile.home(),0,0,profile.facing(),profile.sleep(),profile.bed(),5);
        // The source uses an arrival time (a1730). Allow for the walk from the furthest shore.
        boolean evening = clock >= 1705;
        if (hasChangingRoom && (clock < 1200 || !dressed || evening)) {
            return new ScheduleNode("island",evening ? 1730 : profile.departure(),"islandsouth",0,0,2,
                    "",changingPoint,evening ? 4 : 0);
        }
        int slot = clock >= 1600 ? 1600 : clock >= 1400 ? 1400 : 1200;
        var spot = com.stardew.craft.gingerisland.ResortVisitors.activity(level,host,npcId,slot);
        if (spot.isEmpty()) {
            String waitingPoint = hasChangingRoom ? changingPoint : "ginger_resort_17_33";
            return new ScheduleNode("island",slot,"islandsouth",0,0,2,"",waitingPoint,(slot-1200)/200+1);
        }
        int x = spot.getInt("x"), y = spot.getInt("y");
        String dialogue = spot.getString("dialogue");
        String behavior = (spot.getString("animation") + (dialogue.isEmpty() ? "" : " dialogue:" + dialogue)).trim();
        return new ScheduleNode("island",slot,"islandsouth",x,y,2,behavior,"ginger_resort_"+x+"_"+y,(slot-1200)/200+1);
    }

    record MarriedDay(String key, List<NpcScheduleCompiler.Node> nodes) {
        static final MarriedDay AT_HOME = new MarriedDay(null, List.of());
        static final MarriedDay ISLAND = new MarriedDay("island", List.of());

        /** NPC.parseMasterScheduleImpl backs departure up from an arrival appointment. */
        int departure(NpcScheduleCompiler.Node node, SpouseResidence home, int previous) {
            double ticks = node.spouseArrivalWalkTicks();
            if (ticks == 0) return node.time();
            if (node.index() == 0 || nodes.get(node.index() - 1).location().equals("farmhouse")) {
                // The measured public leg begins at the farm gate. Private doors move with the house.
                double indoors = Math.sqrt(home.position(4,1,3).distSqr(home.position(9,1,8)));
                double outdoors = Math.sqrt(home.porch().distSqr(home.farm().getWestEntryPos()));
                // The standard farm's kitchen-to-gate walk covers 58 blocks in about 650 ticks.
                ticks += (indoors + outdoors) * 11.2;
            }
            double clockSpeed = com.stardew.craft.Config.TIME_SPEED_MULTIPLIER.get();
            int due = node.time() / 100 * 60 + node.time() % 100;
            // The source rounds travel to the nearest ten-minute clock slot.
            int walkingMinutes = 10 * (int)Math.rint(ticks * clockSpeed * 6 / 1000);
            return Math.max(previous, minutesToScheduleClock(due - walkingMinutes));
        }
    }

    static MarriedDay marriedDay(ServerLevel level, String npcId, JsonObject schedule, StardewTimeManager time,
                                String weather, boolean desert) {
        return marriedDay(level, npcId, schedule, time, weather, desert, true);
    }

    static MarriedDay marriedDay(ServerLevel level, String npcId, JsonObject schedule, StardewTimeManager time,
                                 String weather, boolean desert, boolean saveSchedule) {
        // The island itinerary owns the entire day, including the hours before departure and after return.
        if (com.stardew.craft.gingerisland.ResortVisitors.visitingToday(level,npcId,saveSchedule)
                && !(time.getCurrentYear()==1 && "GreenRain".equalsIgnoreCase(weather) && schedule!=null && schedule.has("GreenRain")))
            return MarriedDay.ISLAND;
        String key = marriedScheduleKey(npcId, schedule, time, weather, desert);
        if (key == null) return MarriedDay.AT_HOME;
        var selected = resolveScheduleObjectWithGoto(level, npcId, schedule, key, saveSchedule);
        // A cancelled MAIL route clears ScheduleKey. Successful GOTO fallbacks retain the requested key.
        if (selected == null) return MarriedDay.AT_HOME;
        var nodes = NpcSchedulePlans.nodes(selected);
        return nodes.isEmpty() ? MarriedDay.AT_HOME : new MarriedDay(key, nodes);
    }

    private static String marriedScheduleKey(String npcId, JsonObject schedule, StardewTimeManager time,
                                    String weather, boolean desert) {
        if (schedule == null) return null;
        if (desert) {
            String day = "marriage_DesertFestival_" + FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID);
            if (schedule.has(day)) return day;
            if (schedule.has("marriage_DesertFestival")) return "marriage_DesertFestival";
        }
        String date = "marriage_" + time.getSeasonName().toLowerCase(Locale.ROOT) + "_" + time.getCurrentDay();
        if (schedule.has(date)) return date;
        int weekday = Math.floorMod(time.getCurrentDay() - 1, 7);
        boolean job = switch (npcId) {
            case "penny" -> weekday == 1 || weekday == 2 || weekday == 4;
            case "harvey", "maru" -> weekday == 1 || weekday == 3;
            default -> false;
        };
        if (job && schedule.has("marriageJob")) return "marriageJob";
        if (weather.toLowerCase(Locale.ROOT).contains("rain") || "Storm".equalsIgnoreCase(weather)) return null;
        String key = "marriage_" + List.of("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").get(weekday);
        return schedule.has(key) ? key : null;
    }

    private static ScheduleNode festivalScheduleNode(ServerLevel level, String npcId, int currentTime, JsonObject root) {
        ScheduleNode nightMarketVisitorNode = resolveNightMarketVisitorNode(npcId, currentTime);
        if (nightMarketVisitorNode != null) {
            return nightMarketVisitorNode;
        }
        ScheduleNode desertVendorNode = resolveDesertFestivalVendorNode(npcId, currentTime);
        if (desertVendorNode != null) {
            return desertVendorNode;
        }
        if (currentTime >= 2300 && DesertFestivalService.isFestivalDay()
                && !DesertFestivalVendorService.isSelectedVendor(npcId)) {
            // A town-to-desert bus trip includes two real walks in this world. Start the last
            // homeward leg in time to reach bed before the 02:00 world reset.
            String dayKey = "DesertFestival_" + FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID);
            if (root != null) {
                String key = root.has(dayKey) ? dayKey : "DesertFestival";
                if (root.has(key) && root.get(key).isJsonObject()) {
                    var nodes = NpcSchedulePlans.nodes(root.getAsJsonObject(key));
                    if (!nodes.isEmpty() && nodes.stream().anyMatch(n -> n.location().equals("desert"))) {
                        var home = com.stardew.craft.port.PortJava.getLast(nodes);
                        int latestDeparture = switch (home.location()) {
                            case "leotreehouse" -> 2300;
                            case "animalshop" -> "jas".equals(npcId) ? 2330 : 2310;
                            case "leahhouse", "tent", "sciencehouse", "sebastianroom", "elliotthouse" -> 2310;
                            default -> 2400;
                        };
                        if (!home.location().equals("desert") && currentTime >= Math.min(home.time(), latestDeparture))
                            return new ScheduleNode(key,home.time(),home.location(),home.tileX(),home.tileY(),
                                    home.facing(),home.behavior(),home.point(),home.index());
                    }
                }
            }
        }
        ScheduleNode desertVisitorNode = resolveDesertFestivalVisitorNode(level, npcId, currentTime);
        if (desertVisitorNode != null) {
            return desertVisitorNode;
        }
        return null;
    }

    private static ScheduleNode resolveDesertFestivalVendorNode(String npcId, int currentTime) {
        if (isDesertFestivalMarlonOverride(npcId)) {
            return new ScheduleNode("desertFestival", 0, "desert", 0, 0, desertFestivalMarlonFacing(), "", "desert_festival_marlon", 0);
        }
        int slot = DesertFestivalVendorService.vendorSlotFor(npcId);
        if (slot < 0) {
            return null;
        }
        int arrivalTime = DesertFestivalVendorService.arrivalTimeForSlot(slot);
        // The source's a1130/a1140 is when the shop opens. Reserve the walk from
        // the morning room through the town stop and from the desert bus to the rear entrance.
        int walkingMinutes = switch (npcId) {
            case "leo", "clint", "demetrius" -> 270;
            case "pam", "penny" -> 260;
            case "shane", "marnie", "jas", "leah", "elliott" -> 240;
            case "robin", "maru", "sebastian" -> 225;
            case "vincent", "sam", "kent", "jodi" -> 180;
            default -> 165;
        };
        int departureTime = minutesToScheduleClock(arrivalTime / 100 * 60 + arrivalTime % 100 - walkingMinutes);
        boolean pam = "pam".equals(npcId);
        if (pam && currentTime < departureTime) {
            return new ScheduleNode(DesertFestivalVendorService.PAM_VENDOR_SCHEDULE_KEY, 0,
                "trailer", 0, 0, 2, "", "pam_trailer_couch", 0);
        }
        if (pam && currentTime >= DesertFestivalVendorService.closeTime()) {
            return new ScheduleNode(DesertFestivalVendorService.PAM_VENDOR_SCHEDULE_KEY, DesertFestivalVendorService.closeTime(),
                "trailer", 0, 0, 2, "pam_sleep", "pam_trailer_sleep", 2);
        }
        // a1130/a1140 specifies arrival. The forge and carpenter's house both need a bus journey.
        boolean demetrius = "demetrius".equals(npcId);
        if ("leah".equals(npcId)) {
            // From the cottage via the town bus: 210 / 213 game minutes to the two counters.
            departureTime = slot == 0 ? 800 : 807;
            boolean bedtime = currentTime >= DesertFestivalVendorService.closeTime();
            if (currentTime < departureTime || bedtime) {
                return new ScheduleNode("desertFestival", bedtime ? DesertFestivalVendorService.closeTime() : 0,
                    "leahhouse", 0, 0, 3, bedtime ? "leah_sleep" : "",
                    bedtime ? "leah_house_sleep" : "leah_cottage_sculpt", bedtime ? 2 : 0);
            }
        }
        if ("gus".equals(npcId)) {
            // From the saloon bedroom through the town bus: 159 / 156 game minutes.
            departureTime = slot == 0 ? 840 : 850;
            if (currentTime < departureTime) {
                return new ScheduleNode("desertFestival", 0, "saloon", 0, 0, 2, "", "gus_saloon_room", 0);
            }
            if (currentTime >= DesertFestivalVendorService.closeTime()) {
                return new ScheduleNode("desertFestival", DesertFestivalVendorService.closeTime(), "saloon",
                        0, 0, 1, "gus_sleep", "gus_schedule_05", 2);
            }
        }
        if ("george".equals(npcId)) {
            // The source starts George at his television. Allow time to wheel to the bus and the counter.
            departureTime = slot == 0 ? 1010 : 1020;
            if (currentTime < departureTime) {
                return new ScheduleNode("desertFestival", 0, "joshhouse", 0, 0, 0,
                        "", "george_schedule_01", 0);
            }
            if (currentTime >= DesertFestivalVendorService.closeTime()) {
                return new ScheduleNode("desertFestival", DesertFestivalVendorService.closeTime(), "joshhouse", 0, 0, 2,
                        "george_sleep", "george_schedule_03", 2);
            }
        }
        if ("harvey".equals(npcId)) {
            // Clinic bedroom to the counters via the bus takes 120 and 117 game minutes.
            departureTime = slot == 0 ? 910 : 920;
            if (currentTime < departureTime || currentTime >= DesertFestivalVendorService.closeTime()) {
                boolean bedtime = currentTime >= DesertFestivalVendorService.closeTime();
                return new ScheduleNode("desertFestival", bedtime ? DesertFestivalVendorService.closeTime() : 0,
                        "hospital", 0, 0, bedtime ? 2 : 1, bedtime ? "harvey_sleep" : "", "harvey_room_sleep", bedtime ? 2 : 0);
            }
        }
        if ("jas".equals(npcId)) {
            // Ranch bedroom to each counter via Willow Lane and the bus: 225 / 220 game minutes.
            departureTime = slot == 0 ? 745 : 800;
            if (currentTime < departureTime || currentTime >= DesertFestivalVendorService.closeTime()) {
                boolean bedtime = currentTime >= DesertFestivalVendorService.closeTime();
                return new ScheduleNode("desertFestival", bedtime ? DesertFestivalVendorService.closeTime() : 0,
                        "animalshop", 0, 0, bedtime ? 3 : 2, bedtime ? "jas_sleep" : "",
                        bedtime ? "jas_animalshop_sleep" : "jas_ranch_bedside", bedtime ? 2 : 0);
            }
        }
        if ("kent".equals(npcId)) {
            // From the bedroom via Willow Lane and the bus: 173 and 170 game minutes.
            departureTime = slot == 0 ? 837 : 850;
            if (currentTime < departureTime || currentTime >= DesertFestivalVendorService.closeTime()) {
                boolean bedtime = currentTime >= DesertFestivalVendorService.closeTime();
                return new ScheduleNode("desertFestival", bedtime ? DesertFestivalVendorService.closeTime() : 0,
                        "samhouse", 0, 0, bedtime ? 3 : 0, bedtime ? "kent_sleep" : "",
                        bedtime ? "kent_bed" : "kent_vendor_bedside", bedtime ? 2 : 0);
            }
        }
        if ("jodi".equals(npcId)) {
            // Her kitchen to the two counters takes 171 / 165 game minutes via Willow Lane.
            departureTime = slot == 0 ? 839 : 855;
            if (currentTime < departureTime || currentTime >= DesertFestivalVendorService.closeTime()) {
                boolean bedtime = currentTime >= DesertFestivalVendorService.closeTime();
                return new ScheduleNode("desertFestival", bedtime ? DesertFestivalVendorService.closeTime() : 0,
                        "samhouse", 0, 0, bedtime ? 1 : 0, bedtime ? "jodi_sleep" : "",
                        bedtime ? "jodi_bed" : "jodi_home_kitchen", bedtime ? 2 : 0);
            }
        }
        if ("haley".equals(npcId)) {
            // Bedside to the counters via the bus takes 127 and 125 game minutes.
            departureTime = slot == 0 ? 923 : 935;
            if (currentTime < departureTime) {
                return new ScheduleNode("desertFestival", 0, "haleyhouse", 0, 0, 2,
                        "", "haley_bed_edge", 0);
            }
            if (currentTime >= DesertFestivalVendorService.closeTime()) {
                return new ScheduleNode("desertFestival", DesertFestivalVendorService.closeTime(),
                        "haleyhouse", 0, 0, 3, "haley_sleep", "haley_haleyhouse_sleep", 2);
            }
        }
        if ("emily".equals(npcId)) {
            // Measured from Haley House via the bus: 137 and 136 game minutes to the two stalls.
            // The source a1130/a1140 nodes specify arrival, not departure.
            departureTime = slot == 0 ? 900 : 912;
            if (currentTime < departureTime) {
                return new ScheduleNode("desertFestival", 0, "haleyhouse", 0, 0, 2,
                    "", "emily_haleyhouse_room", 0);
            }
            if (currentTime >= DesertFestivalVendorService.closeTime()) {
                return new ScheduleNode("desertFestival", DesertFestivalVendorService.closeTime(),
                    "haleyhouse", 0, 0, 1, "emily_sleep", "emily_haleyhouse_sleep", 2);
            }
        }
        if (demetrius && (currentTime < departureTime || currentTime >= DesertFestivalVendorService.closeTime())) {
            boolean closing = currentTime >= DesertFestivalVendorService.closeTime();
            return new ScheduleNode("desertFestival", closing ? DesertFestivalVendorService.closeTime() : 0,
                    "sciencehouse", 0, 0, 2, closing ? "demetrius_sleep" : "", "demetrius_sciencehouse_sleep", 2);
        }
        if (currentTime < departureTime || currentTime >= DesertFestivalVendorService.closeTime()) {
            return null;
        }
        return new ScheduleNode(
            pam ? DesertFestivalVendorService.PAM_VENDOR_SCHEDULE_KEY : "desertFestival",
            departureTime,
            "desert",
            0,
            0,
            2,
            "",
            DesertFestivalVendorService.stallPointForSlot(slot),
            pam ? 1 : 0
        );
    }

    private static ScheduleNode resolveNightMarketVisitorNode(String npcId, int currentTime) {
        NightMarketNpcVisitService.VisitEntry visit = NightMarketNpcVisitService.currentVisit(npcId, currentTime);
        if (visit == null) {
            return null;
        }
        return new ScheduleNode(
            visit.scheduleKey(),
            visit.arrivalTime(),
            "beach",
            0,
            0,
            visit.facing(),
            "dialogue:" + visit.dialogueKey(npcId),
            visit.pointId(),
            0
        );
    }

    private static ScheduleNode resolveDesertFestivalVisitorNode(ServerLevel level, String npcId, int currentTime) {
        DesertFestivalNpcVisitService.VisitEntry visit = DesertFestivalNpcVisitService.currentVisit(level, npcId, currentTime);
        if (visit == null) {
            return null;
        }
        return new ScheduleNode(
            visit.scheduleKey(),
            visit.arrivalTime(),
            "desert",
            0,
            0,
            visit.facing(),
            visit.behavior(),
            visit.pointId(),
            0
        );
    }

    private static boolean usesAllFarmers(JsonObject root) {
        return root != null && root.has("_context") && "any_player".equals(root.get("_context").getAsString());
    }

    private static NpcScheduleRules.Context ruleContext(ServerLevel level,String npcId,JsonObject root,StardewTimeManager time,String weather) {
        var friendship = NpcFriendshipDataManager.get(level);
        boolean anyPlayer=usesAllFarmers(root);
        UUID owner=resolveScheduleContextPlayer(level);
        return new NpcScheduleRules.Context(time.getSeasonName().toLowerCase(Locale.ROOT),time.getCurrentDay(),
                time.getCurrentYear(),weather.toLowerCase(Locale.ROOT),level.getSeed(),time.getAbsoluteDay(),
                id -> (anyPlayer?friendship.getMaxPointsForNpc(id):friendship.getPointsForNpc(owner,id))/NpcInteractionService.POINTS_PER_HEART,
                id -> com.stardew.craft.cutscene.server.EventSeenData.get().hasAnyPlayerSeen(id));
    }

    private static String selectScheduleKey(ServerLevel level,
                                            String npcId,
                                            JsonObject scheduleRoot,
                                            StardewTimeManager timeManager,
                                            String activeWeather) {
        NpcFriendshipDataManager friendship = NpcFriendshipDataManager.get(level);
        UUID schedulePlayerId = resolveScheduleContextPlayer(level);
        String ruleKey = NpcScheduleRules.select(scheduleRoot,ruleContext(level,npcId,scheduleRoot,timeManager,activeWeather));
        Set<String> candidates = new LinkedHashSet<>();
        int day = Math.max(1, timeManager.getCurrentDay());
        String season = timeManager.getSeasonName().toLowerCase(Locale.ROOT);
        int weekdayIndex = (day - 1) % WEEKDAY_NAMES.length;
        String weekday = WEEKDAY_NAMES[weekdayIndex];
        String weekdayShort = WEEKDAY_SHORT[weekdayIndex];
        String weather = activeWeather == null ? "" : activeWeather.toLowerCase(Locale.ROOT);
        int points = usesAllFarmers(scheduleRoot) ? friendship.getMaxPointsForNpc(canonicalNpcId(npcId))
                : friendship.getPointsForNpc(schedulePlayerId, canonicalNpcId(npcId));
        int hearts = Math.max(0, points / NpcInteractionService.POINTS_PER_HEART);

        // Vanilla checks Green Rain before passive festivals and Pam's repaired-bus schedule.
        if (timeManager.getCurrentYear() == 1 && weather.contains("greenrain")) {
            candidates.add("GreenRain");
            candidates.add("greenrain");
        }

        for (FestivalDefinition festival : FestivalService.getActivePassiveFestivalsToday()) {
            int dayOfFestival = festival.dayOfFestival(timeManager.getCurrentSeason(), day);
            if (dayOfFestival > 0) {
                candidates.add(festival.id() + "_" + dayOfFestival);
            }
            candidates.add(festival.id());
        }

        if (ruleKey != null) candidates.add(ruleKey);

        // 1) <season>_<day>
        candidates.add(season + "_" + day);

        // 2) <day>_<hearts>: vanilla tries every heart level from current down to 1.
        for (int tryHearts = hearts; tryHearts > 0; tryHearts--) {
            candidates.add(day + "_" + tryHearts);
        }

        // 3) <day>
        candidates.add(String.valueOf(day));

        // 4) Pam uses the dedicated bus schedule only after the Vault is complete.
        if (shouldUsePamBusSchedule(npcId)) {
            candidates.add("bus");
        }

        // 5/6/7) Weather overrides: vanilla tries rain2 only on a 50% roll, then rain; snow is project-only.
        if (weather.contains("rain") || weather.contains("storm")) {
            if (rollsRain2(level, npcId, timeManager)) {
                candidates.add("rain2");
            }
            candidates.add("rain");
        }
        if (weather.contains("snow")) {
            candidates.add("snow");
        }

        // 7) <season>_<dayOfWeek>_<hearts>: vanilla steps down by two hearts per attempt.
        for (int tryHearts = hearts; tryHearts > 0; tryHearts -= 2) {
            candidates.add(season + "_" + weekday + "_" + tryHearts);
            candidates.add(season + "_" + weekdayShort + "_" + tryHearts);
        }

        // 8) <season>_<dayOfWeek>
        candidates.add(season + "_" + weekday);
        candidates.add(season + "_" + weekdayShort);

        // 9) <dayOfWeek>_<hearts>: same two-heart step as above.
        for (int tryHearts = hearts; tryHearts > 0; tryHearts -= 2) {
            candidates.add(weekday + "_" + tryHearts);
            candidates.add(weekdayShort + "_" + tryHearts);
        }

        // 10) <dayOfWeek>
        candidates.add(weekday);
        candidates.add(weekdayShort);

        // 11) <season>
        candidates.add(season);

        // 12) spring_<dayOfWeek>
        candidates.add("spring_" + weekday);
        candidates.add("spring_" + weekdayShort);

        // 13) spring
        candidates.add("spring");

        // 14) default
        candidates.add("default");

        List<String> traceCandidates = new ArrayList<>();
        List<String> traceRejects = new ArrayList<>();

        for (String candidate : candidates) {
            traceCandidates.add(candidate);
            JsonObject obj = getScheduleObjectCaseInsensitive(scheduleRoot, candidate);
            if (obj == null) {
                traceRejects.add(candidate + " -> missing_key");
                continue;
            }

            if (!obj.has("_fallback") && !scheduleConditionPasses(level, obj, schedulePlayerId, npcId, usesAllFarmers(scheduleRoot))) {
                traceRejects.add(candidate + " -> condition_blocked");
                continue;
            }

            String actual = findActualScheduleKey(scheduleRoot, candidate);
            LAST_KEY_TRACE.put(
                canonicalNpcId(npcId),
                new ScheduleKeyTrace(
                    canonicalNpcId(npcId),
                    day,
                    season,
                    weekday,
                    weather,
                    hearts,
                    actual,
                    Collections.unmodifiableList(traceCandidates),
                    Collections.unmodifiableList(traceRejects)
                )
            );
            return actual;
        }

        LAST_KEY_TRACE.put(
            canonicalNpcId(npcId),
            new ScheduleKeyTrace(
                canonicalNpcId(npcId),
                day,
                season,
                weekday,
                weather,
                hearts,
                "<none>",
                Collections.unmodifiableList(traceCandidates),
                Collections.unmodifiableList(traceRejects)
            )
        );
        return null;
    }

    /** Vanilla rolls Game1.random.NextBool() once per schedule load; keep it stable for the whole day. */
    private static boolean rollsRain2(ServerLevel level, String npcId, StardewTimeManager timeManager) {
        long salt = canonicalNpcId(npcId).hashCode() * 0x632BE59BD9B4E019L;
        long dayMix = timeManager.getAbsoluteDay() * 0x9E3779B97F4A7C15L;
        return new java.util.Random(level.getSeed() ^ dayMix ^ salt ^ 0x5241494E32L).nextBoolean();
    }

    private static boolean shouldUsePamBusSchedule(String npcId) {
        return "pam".equals(canonicalNpcId(npcId))
            && CCStoryFlags.anyPlayerHasFlag(CCStoryFlags.CC_VAULT);
    }

    private static String canonicalNpcId(String npcId) {
        return NpcRoutePlanner.canonicalNpcId(npcId);
    }

    static List<com.stardew.craft.npc.data.NpcScheduleCompiler.Node> auditDayPlan(
            ServerLevel level, String npcId, String scheduleKey) {
        var root = NpcDataRegistry.schedules().get(npcId);
        if (root == null) return List.of();
        var resolved = resolveScheduleObjectWithGoto(level, npcId, root, scheduleKey);
        return resolved == null ? List.of() : NpcSchedulePlans.nodes(resolved);
    }

    private static JsonObject resolveScheduleObjectWithGoto(ServerLevel level, String npcId, JsonObject scheduleRoot, String scheduleKey) {
        return resolveScheduleObjectWithGoto(level, npcId, scheduleRoot, scheduleKey, true);
    }

    private static JsonObject resolveScheduleObjectWithGoto(ServerLevel level, String npcId, JsonObject scheduleRoot,
                                                             String scheduleKey, boolean saveContext) {
        String current = scheduleKey;
        UUID schedulePlayerId = resolveScheduleContextPlayer(level, saveContext);
        Set<String> visited = new HashSet<>();

        while (current != null && visited.add(current.toLowerCase(Locale.ROOT))) {
            JsonObject day = getScheduleObjectCaseInsensitive(scheduleRoot, current);
            if (day == null) return null;
            boolean eligible = scheduleConditionPasses(level, day, schedulePlayerId, npcId, usesAllFarmers(scheduleRoot));
            String field = eligible ? "_goto" : "_fallback";
            if (!day.has(field)) return eligible ? day : null;
            current = com.stardew.craft.npc.data.NpcScheduleCompiler.routeTarget(scheduleRoot,
                    day.get(field).getAsString(), StardewTimeManager.get().getSeasonName());
        }
        return null;
    }

    private static boolean scheduleConditionPasses(ServerLevel level, JsonObject scheduleObj, UUID schedulePlayerId) {
        return scheduleConditionPasses(level,scheduleObj,schedulePlayerId,"",false);
    }
    private static boolean scheduleConditionPasses(ServerLevel level, JsonObject scheduleObj, UUID schedulePlayerId,String npcId, boolean allFarmers) {
        if (!scheduleObj.has("_condition") || !scheduleObj.get("_condition").isJsonPrimitive()) {
            return true;
        }

        String raw = scheduleObj.get("_condition").getAsString();
        if (raw == null || raw.isBlank()) {
            return true;
        }

        String[] parts = raw.trim().split("\\s+");
        if (parts.length >= 4 && "NOT".equalsIgnoreCase(parts[0]) && "friendship".equalsIgnoreCase(parts[1])) {
            return evaluateFriendshipCondition(level, parts, true, schedulePlayerId, allFarmers);
        }
        if (parts.length >= 3 && "friendship".equalsIgnoreCase(parts[0])) {
            return evaluateFriendshipCondition(level, parts, false, schedulePlayerId, allFarmers);
        }
        if (parts.length == 2 && "EVENT_SEEN".equalsIgnoreCase(parts[0])) {
            return schedulePlayerId != null && com.stardew.craft.cutscene.server.EventSeenData.get(level)
                    .hasSeen(schedulePlayerId, parts[1]);
        }
        if (parts.length >= 2 && "MAIL".equalsIgnoreCase(parts[0])) {
            boolean allowed = evaluateMailCondition(parts[1], schedulePlayerId, false);
            logMailPolicyDecision(raw, allowed);
            return allowed;
        }
        if (parts.length >= 3 && "NOT".equalsIgnoreCase(parts[0]) && "MAIL".equalsIgnoreCase(parts[1])) {
            boolean allowed = evaluateMailCondition(parts[2], schedulePlayerId, true);
            logMailPolicyDecision(raw, allowed);
            return allowed;
        }

        if (level!=null && !npcId.isBlank()) {
            var decision=com.stardew.craft.api.v1.internal.npc.StardewNpcExecutionRegistry.condition(
                    new com.stardew.craft.api.v1.npc.StardewNpcExecution.ConditionContext(level,
                            com.stardew.craft.api.v1.npc.StardewNpcInteractions.normalizeNpcId(npcId),schedulePlayerId,raw));
            if (decision.isPresent()) return decision.get();
        }
        logUnknownCondition(raw);
        return false;
    }

    private static void logMailPolicyDecision(String rawCondition, boolean allowed) {
        String key = rawCondition == null ? "<null>" : rawCondition.trim().toLowerCase(Locale.ROOT);
        if (!MAIL_POLICY_LOGGED.add(key + "|" + allowed)) {
            return;
        }
    }

    private static void logUnknownCondition(String rawCondition) {
        String key = rawCondition == null ? "<null>" : rawCondition.trim().toLowerCase(Locale.ROOT);
        if (!UNKNOWN_CONDITION_LOGGED.add(key)) {
            return;
        }
        com.mojang.logging.LogUtils.getLogger().warn("Unsupported NPC schedule condition: {}",rawCondition);
    }

    private static boolean evaluateMailCondition(String mailId, UUID schedulePlayerId, boolean negated) {
        // Town upgrades still affect residents when the farmer who unlocked them is offline.
        if (CCStoryFlags.CC_VAULT.equals(mailId) || com.stardew.craft.shop.SaloonService.SPORTS_ROOM_FLAG.equals(mailId)
                || "shanePK".equals(mailId)) {
            return CCStoryFlags.anyPlayerHasFlag(mailId) != negated;
        }
        if (mailId == null || mailId.isBlank() || schedulePlayerId == null) {
            return negated;
        }
        boolean received = EastBeachBridge.REPAIRED.equals(mailId)
                ? EastBeachBridge.repairedBeforeToday(schedulePlayerId)
                : PlayerDataManager.getPlayerData(schedulePlayerId).hasMailFlag(mailId);
        return negated ? !received : received;
    }

    private static boolean evaluateFriendshipCondition(ServerLevel level, String[] parts, boolean negate, UUID schedulePlayerId, boolean allFarmers) {
        int startIndex = negate ? 2 : 1;
        if ((parts.length - startIndex) < 2) {
            return true;
        }

        NpcFriendshipDataManager friendship = NpcFriendshipDataManager.get(level);
        boolean allMatched = true;

        for (int i = startIndex; i + 1 < parts.length; i += 2) {
            String targetNpc = parts[i].toLowerCase(Locale.ROOT);
            int hearts;
            try {
                hearts = Integer.parseInt(parts[i + 1]);
            } catch (NumberFormatException ignored) {
                continue;
            }

            int thresholdPoints = hearts * NpcInteractionService.POINTS_PER_HEART;
            int currentPoints = allFarmers ? friendship.getMaxPointsForNpc(targetNpc) : friendship.getPointsForNpc(schedulePlayerId, targetNpc);
            if (currentPoints < thresholdPoints) {
                allMatched = false;
                break;
            }
        }

        return negate ? !allMatched : allMatched;
    }

    static UUID resolveScheduleContextPlayer(ServerLevel level) {
        return resolveScheduleContextPlayer(level, true);
    }

    private static UUID resolveScheduleContextPlayer(ServerLevel level, boolean saveContext) {
        if (level == null) {
            return null;
        }

        var data=NpcRuntimeDataManager.get(level.getServer().overworld());
        if (data.scheduleContextPlayer()!=null) return data.scheduleContextPlayer();
        var players=level.getServer().getPlayerList().getPlayers().stream()
                .filter(player->!player.isSpectator())
                .sorted(java.util.Comparator.comparing(player->player.getUUID().toString())).toList();
        UUID selected=players.stream().filter(player->level.getServer().isSingleplayerOwner(player.getGameProfile()))
                .map(ServerPlayer::getUUID).findFirst().orElse(players.isEmpty()?null:players.get(0).getUUID());
        if (saveContext && selected!=null) data.setScheduleContextPlayer(selected);
        return selected;
    }

    private static JsonObject getScheduleObjectCaseInsensitive(JsonObject root, String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return null;
        }
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (!entry.getKey().equalsIgnoreCase(candidate)) {
                continue;
            }
            if (!entry.getValue().isJsonObject()) {
                return null;
            }
            return entry.getValue().getAsJsonObject();
        }
        return null;
    }

    private static String findActualScheduleKey(JsonObject root, String candidate) {
        for (String key : root.keySet()) {
            if (key.equalsIgnoreCase(candidate)) {
                return key;
            }
        }
        return candidate;
    }

    private static int minutesToScheduleClock(int totalMinutes) {
        int hour = Math.max(0, totalMinutes / 60);
        int minute = Math.max(0, totalMinutes % 60);
        return hour * 100 + minute;
    }

    private record ScheduleNode(String scheduleKey,
                                int checkpoint,
                                String locationName,
                                int tileX,
                                int tileY,
                                int facing,
                                String routeBehaviorToken,
                                /**
                                 * Named route-point ID from npc_route_points.json.
                                 * Set when the schedule uses the {@code @point_id} shorthand;
                                 * empty string = use anchor / tile-offset logic.
                                 */
                                String namedPointId,
                                int index) {
        private ScheduleNode withIndex(int nextIndex) {
            return new ScheduleNode(scheduleKey, checkpoint, locationName, tileX, tileY, facing, routeBehaviorToken, namedPointId, nextIndex);
        }
    }

    /**
     * The current stop of a villager's stand-in on one farm's island copy, as a detached state in authored
     * coordinates; null when that villager has no business on that island now. Nothing here is saved.
     */
    public static NpcRuntimeState islandStandInState(ServerLevel valley, String npcId, int clock, com.stardew.craft.entity.npc.StardewNpcEntity standIn,
                                                     com.stardew.craft.farm.FarmInstance host, boolean leoMovedIn,
                                                     boolean freshDressed) {
        ScheduleNode node = null;
        var guest = ResortGuest.of(npcId);
        if (guest != null) {
            node = resortVisit(valley, npcId, guest, clock, standIn, host, freshDressed);
        } else if ("gus".equals(npcId)) {
            if (clock >= 900 && clock < 1800 && com.stardew.craft.gingerisland.ResortVisitors.visitingToday(valley, host, npcId))
                node = new ScheduleNode("island", 900, "islandsouth", 14, 21, 2,
                        "dialogue:stardewcraft.npc.gus.islandsouth_14_21", "ginger_resort_bar", 0);
        } else if ("leo".equals(npcId)) {
            var root = NpcDataRegistry.schedules().get(leoMovedIn ? "leo_mainland" : "leo");
            String weather = com.stardew.craft.gingerisland.IslandWeather.forecast(valley, host.getInstanceId()).rain() ? "rain" : "sun";
            String key = root == null ? null : selectScheduleKey(valley, npcId, root, StardewTimeManager.get(), weather);
            var day = key == null ? null : resolveScheduleObjectWithGoto(valley, npcId, root, key, false);
            if (day != null) for (var stop : NpcSchedulePlans.nodes(day)) {
                if (node != null && stop.time() > clock) break;
                node = new ScheduleNode(key, stop.time(), stop.location(), stop.tileX(), stop.tileY(), stop.facing(),
                        stop.behavior(), stop.point(), stop.index());
            }
        }
        if (node == null || !node.locationName().toLowerCase(Locale.ROOT).startsWith("island")) return null;
        var state = new NpcRuntimeState(npcId);
        state.setActiveScheduleKey(node.scheduleKey());
        state.setScheduleCheckpoint(node.checkpoint());
        state.setLocationName(node.locationName());
        state.setTileX(node.tileX());
        state.setTileY(node.tileY());
        state.setFacing(node.facing());
        state.setRouteBehaviorToken(node.routeBehaviorToken());
        state.setNamedPointId(node.namedPointId());
        state.setScheduleNodeIndex(node.index());
        return state;
    }

    public record TargetPoint(Vec3 position, boolean useGroundHeight, boolean indoorTarget) {
    }

    public record ScheduleKeyTrace(
        String npcId,
        int day,
        String season,
        String weekday,
        String weather,
        int hearts,
        String selectedKey,
        List<String> candidates,
        List<String> rejections
    ) {
    }
}
