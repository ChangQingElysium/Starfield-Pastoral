package com.stardew.craft.animal.runtime;

import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.nature.PastureGrassBlock;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.*;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import java.util.*;

/** Shared movement constraints and unloaded-farm simulation. No old animal AI/data calls. */
public final class LivestockOutdoors {
    private LivestockOutdoors() {}
    public static FarmInstance farm(MinecraftServer server, BuildingRecord home) {
        var farms = FarmInstanceRegistry.get(server); var owner = farms.getOwnerBySlot(home.farmSlot());
        var farm = owner == null ? null : farms.getFarm(owner);
        return farm != null && farm.getInstanceId().equals(home.farmId()) ? farm : null;
    }
    public static boolean rain(ServerLevel level) {
        String weather = WeatherManager.getCurrentWeather(level);
        return weather.equals("Rain") || weather.equals("Storm") || weather.equals("GreenRain");
    }
    /** Prefer the live position between brain updates. A missing or relocated home starts indoors. */
    public static boolean outside(ServerLevel level, BuildingRecord home, LivestockRecord animal) {
        if (!animal.livesIn(home) || !PrefabDefinitions.available(home)) return false;
        var live = level == null ? null : level.getEntity(animal.id());
        var saved = animal.location();
        var pos = live != null ? live.blockPosition()
                : saved != null && home.anchor().equals(saved.homeAnchor()) ? saved.position() : null;
        return pos != null && !LivestockHomes.bounds(home).contains(pos);
    }

    public static Set<UUID> outsideResidents(ServerLevel level, BuildingRecord home) {
        var outside = new HashSet<UUID>();
        for (var animal : LivestockWorldData.get(level.getServer()).all()) {
            if (outside(level, home, animal)) outside.add(animal.id());
        }
        return Set.copyOf(outside);
    }

    /** Compare identities, since one returning animal and one leaving can keep the count unchanged. */
    public static boolean changeDoor(ServerLevel level, BuildingRecord home, boolean wasOpen,
                                     Set<UUID> shownOutside, boolean confirmed) {
        var data = LivestockWorldData.get(level.getServer());
        if (data.outdoorsAllowed(home.id()) != wasOpen) return false;
        if (wasOpen) {
            var outside = outsideResidents(level, home);
            if (!outside.isEmpty() && (!confirmed || !outside.equals(shownOutside))) return false;
        }
        setDoor(level, home, !wasOpen);
        return true;
    }

    public static void setDoor(ServerLevel level, BuildingRecord home, boolean open) {
        var data = LivestockWorldData.get(level.getServer());
        data.outdoorsAllowed(home.id(), open);
        entrance(level, home, open);
        if (open) return;
        // The door applies immediately, even between the brain's one-second decisions.
        for (var animal : data.all()) {
            if (animal.livesIn(home) && level.getEntity(animal.id()) instanceof net.minecraft.world.entity.PathfinderMob mob) {
                mob.getNavigation().stop();
            }
        }
    }

    /** Only the authored entrance serves as the prefab animal door. Leave side pens and self builds alone. */
    static void entrance(ServerLevel level, BuildingRecord home, boolean open) {
        if (home.mode() != BuildingRecord.Mode.PREFAB || !PrefabDefinitions.available(home)) return;
        var tier = PrefabDefinitions.get(home.family()).tier(home.tier());
        for (var local : tier.animalDoors()) {
            var pos = PrefabDefinitions.world(local, tier.anchor(), home.anchor(), PrefabDefinitions.rotation(home.facing()));
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door
                    && door.type().canOpenByHand() && !state.getValue(DoorBlock.POWERED)
                    && door.isOpen(state) != open) door.setOpen(null, level, state, pos, open);
        }
    }

    public static boolean mayLeave(ServerLevel level, UUID home) {
        var clock = StardewTimeManager.get();
        return clock.getCurrentTime() < 990 && clock.getCurrentSeason() != 3 && !rain(level)
                && LivestockWorldData.get(level.getServer()).outdoorsAllowed(home);
    }
    public static boolean shouldReturn(ServerLevel level, UUID home) {
        var clock = StardewTimeManager.get();
        return clock.getCurrentTime() >= 1020 || clock.getCurrentSeason() == 3 || rain(level)
                || !LivestockWorldData.get(level.getServer()).outdoorsAllowed(home);
    }
    // An open leaf still occupies 3/16 of the cell. The centered path has 10/16 clear.
    // Use the same single-file width in the live body and offscreen search. Height is unchanged.
    static EntityDimensions doorwayBody(EntityDimensions body) {
        return body.width() > .6f ? body.scale(.6f / body.width(), 1) : body;
    }

    private static boolean openDoor(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN);
    }

    static boolean nearOpenDoor(Level level, BlockPos pos) {
        if (openDoor(level, pos)) return true;
        for (var direction : Direction.Plane.HORIZONTAL) {
            if (openDoor(level, pos.relative(direction))) return true;
        }
        return false;
    }

    // Upright decorative shutters leave the cell center clear but block the edge.
    // Treat them like a fence so neither search repeatedly routes through a solid panel.
    static boolean uprightPanel(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof net.minecraft.world.level.block.LadderBlock
                || state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN);
    }

    public static boolean standable(ServerLevel level, FarmInstance farm, BlockPos pos) {
        return standable(level, farm, pos, LivestockSpecies.WHITE_CHICKEN.dimensions(false));
    }
    static boolean standable(ServerLevel level, FarmInstance farm, BlockPos pos, net.minecraft.world.entity.EntityDimensions body) {
        return farm.containsColumn(pos) && level.hasChunkAt(pos) && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && !uprightPanel(level, pos) && !LivestockHomes.onEquipment(level, pos)
                && !level.getBlockCollisions(null, (openDoor(level, pos) ? doorwayBody(body) : body).makeBoundingBox(pos.getX() + .5, pos.getY() + .01, pos.getZ() + .5)).iterator().hasNext();
    }
    /** Bounded 3D walk search: grass behind a solid wall is not available to an offscreen animal. */
    public static BlockPos reachableGrass(ServerLevel level, FarmInstance farm, BuildingRecord home, BlockPos start) {
        return reachableGrass(level, farm, home, start, LivestockSpecies.WHITE_CHICKEN.dimensions(false));
    }
    public static BlockPos reachableGrass(ServerLevel level, FarmInstance farm, BuildingRecord home, BlockPos start, net.minecraft.world.entity.EntityDimensions body) {
        return reachableOutside(level, farm, home, start, body, true);
    }
    public static BlockPos reachableOutside(ServerLevel level, FarmInstance farm, BuildingRecord home, BlockPos start, net.minecraft.world.entity.EntityDimensions body, boolean grassOnly) {
        var bounds = LivestockHomes.bounds(home);
        return reachable(level, farm, home, start, body, pos -> !bounds.contains(pos)
                && (grassOnly ? level.getBlockState(pos).getBlock() instanceof PastureGrassBlock : level.getBlockState(pos).isAir()));
    }
    public static BlockPos reachableHome(ServerLevel level, FarmInstance farm, BuildingRecord home, BlockPos start, net.minecraft.world.entity.EntityDimensions body) {
        var route = routeHome(level, farm, home, List.of(start), body);
        return route == null ? null : route.end();
    }

    record Route(BlockPos start, BlockPos end, BlockPos waypoint) {}

    static void walkHome(net.minecraft.world.entity.PathfinderMob entity, FarmInstance farm, BuildingRecord home,
                         EntityDimensions body) {
        var route = routeHome((ServerLevel) entity.level(), farm, home, List.of(entity.blockPosition()), body);
        if (route == null || navigate(entity, farm, home, route.end(), true)) return;
        // A detour around a pond or fence can exceed vanilla's path budget even when
        // the door is nearby. Walk the first stretch, then recheck the door and route.
        if (route.waypoint() != null && !route.waypoint().equals(route.end()))
            navigate(entity, farm, home, route.waypoint(), true);
    }

    // All candidate banks share one land search budget, even for a fenced or unreachable house.
    static Route routeHome(ServerLevel level, FarmInstance farm, BuildingRecord home, Collection<BlockPos> starts,
                           EntityDimensions body) {
        var floor = LivestockHomes.floorBounds(home);
        var route = search(level, farm, home, starts, body,
                pos -> floor.contains(pos) && standable(level, farm, pos, body));
        if (route == null || home.mode() != BuildingRecord.Mode.PREFAB) return route;
        // Leave the entrance clear for the next animal whenever there is room behind it.
        var further = route.end().relative(home.facing().getOpposite());
        return floor.contains(further) && standable(level, farm, further, body)
                && !LivestockHomes.occupied(level, further, body) ? new Route(route.start(), further, route.waypoint()) : route;
    }
    private static BlockPos reachable(ServerLevel level, FarmInstance farm, BuildingRecord home, BlockPos start,
            EntityDimensions body, java.util.function.Predicate<BlockPos> target) {
        var route = search(level, farm, home, List.of(start), body, target);
        return route == null ? null : route.end();
    }
    private static Route search(ServerLevel level, FarmInstance farm, BuildingRecord home, Collection<BlockPos> starts,
            EntityDimensions body, java.util.function.Predicate<BlockPos> target) {
        record Visit(BlockPos start, BlockPos pos, int steps, BlockPos waypoint) {}
        var queue = new ArrayDeque<Visit>();
        var visited = new HashSet<>(starts);
        for (var start : starts) queue.add(new Visit(start, start, 0, null));
        var buildings = BuildingWorldData.get(level.getServer());
        var room = LivestockHomes.bounds(home);
        while (!queue.isEmpty() && visited.size() <= 2048) {
            var visit = queue.removeFirst();
            var pos = visit.pos();
            var start = visit.start();
            if (target.test(pos)) return new Route(start, pos, visit.waypoint());
            for (var direction : Direction.Plane.HORIZONTAL) for (int dy : new int[]{0, 1, -1}) {
                var next = pos.relative(direction).offset(0, dy, 0);
                if (Math.abs(next.getX() - start.getX()) > 24 || Math.abs(next.getZ() - start.getZ()) > 24 || Math.abs(next.getY() - start.getY()) > 8 || visited.contains(next)) continue;
                if (LivestockHomes.aboveFloor(home, room, next)) continue;
                var claim = buildings.occupying(level.dimension().location(), next);
                if (claim != null && !claim.equals(home.id()) || !standable(level, farm, next, body)) continue;
                // Rising first needs headroom above the current cell; falling first needs room above the landing.
                var clearance = dy > 0 ? pos.above() : dy < 0 ? next.above() : null;
                if (clearance != null && level.getBlockCollisions(null, body.makeBoundingBox(clearance.getX() + .5, clearance.getY() + .01, clearance.getZ() + .5)).iterator().hasNext()) continue;
                visited.add(next);
                queue.addLast(new Visit(start, next, visit.steps() + 1, visit.steps() == 7 ? next : visit.waypoint()));
                break;
            }
        }
        return null;
    }
    public static LivestockRecord graze(ServerLevel level, LivestockRecord animal, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PastureGrassBlock) || animal.care().fullness() >= 255 || animal.species().grassAmount() < 1) return animal;
        boolean blue = state.is(ModBlocks.BLUE_PASTURE_GRASS.get());
        int amount = blue ? animal.species().grassAmount() / 2 : animal.species().grassAmount(); int remaining = state.getValue(PastureGrassBlock.CLUMPS) - amount;
        if (remaining <= 0) level.removeBlock(pos, false);
        else level.setBlock(pos, state.setValue(PastureGrassBlock.CLUMPS, remaining), 3);
        return feedOutdoors(level, animal, blue);
    }

    static LivestockRecord feedOutdoors(ServerLevel level, LivestockRecord animal, boolean blue) {
        int mood = animal.extra().getInt("MoodMessage");
        return animal.withCare(animal.settledDay(), animal.care().graze(blue, !rain(level) && mood != 5 && mood != 6 && (animal.location() == null || !animal.location().leftOut())));
    }
    public static LivestockRecord environment(ServerLevel level, BuildingRecord home, LivestockRecord animal, BlockPos pos) {
        var clock = StardewTimeManager.get(); int time = clock.getCurrentTime();
        int stamp = clock.getAbsoluteDay() * 144 + time / 10;
        var previous = animal.location();
        boolean outside = !LivestockHomes.bounds(home).contains(pos);
        int dayBase = clock.getAbsoluteDay() * 144;
        int first = firstEveningSlot(animal, stamp, dayBase);
        boolean winter = clock.getCurrentSeason() == 3;
        boolean heater = first <= stamp && winter && !outside && hasHeater(level, home);
        var care = eveningMood(animal, first, stamp, dayBase, outside, winter, heater, outside && first <= stamp && rain(level));
        return animal.withCare(animal.settledDay(), care).at(new LivestockLocation(pos.immutable(), home.anchor(), outside, stamp, previous != null && previous.leftOut()));
    }

    private static int firstEveningSlot(LivestockRecord animal, int stamp, int dayBase) {
        int first = animal.location() == null ? stamp : animal.location().environmentStamp() + 1;
        int exit = animal.festivalExitStamp();
        // Dates can be reset by an administrator. Only the current evening owns the skipped interval.
        if (exit == dayBase + 132 || exit == dayBase + 144) first = Math.max(first, exit + 1);
        return Math.max(first, dayBase + 108);
    }

    private static boolean hasHeater(ServerLevel level, BuildingRecord home) {
        var bounds = LivestockHomes.bounds(home);
        for (var cell : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive())) {
            if (StardewAnimalFacilities.count(level, cell, StardewAnimalFacilities.Role.HEATER) > 0) return true;
        }
        return false;
    }

    private static LivestockCare eveningMood(LivestockRecord animal, int first, int last, int dayBase,
            boolean outside, boolean winter, boolean heater, boolean raining) {
        var care = animal.care();
        int drain = animal.species().drain();
        for (int slot = first; slot <= last; slot++) {
            if (outside) {
                boolean loseMood = slot > dayBase + 114 || raining || winter;
                care = care.mood(care.happiness() + (loseMood ? -drain : drain));
            } else if (winter && care.happiness() > 150) {
                care = care.mood(care.happiness() + (heater ? drain : -drain));
            }
        }
        return care;
    }

    /** Event.exitEvent calls Farm.timeUpdate once while the pre-fade clock is still active. */
    public static void onFestivalExit(MinecraftServer server, int destinationMinute) {
        LivestockService.recover(server);
        var clock = StardewTimeManager.get();
        int dayBase = clock.getAbsoluteDay() * 144;
        int source = dayBase + clock.getCurrentTime() / 10;
        int destination = dayBase + destinationMinute / 10;
        var buildings = BuildingWorldData.get(server);
        var data = LivestockWorldData.get(server);
        boolean winter = clock.getCurrentSeason() == 3;
        Map<UUID, Boolean> heaters = new HashMap<>();
        for (var animal : data.all()) {
            if (animal.festivalExitStamp() == destination || data.newborn(animal.id()) || !animal.species().hasDefaultBehavior()) continue;
            var home = buildings.find(animal.home());
            if (LivestockHomes.suspended(buildings, home) || !home.farmId().equals(animal.farm())
                    || home.phase() != BuildingRecord.Phase.READY && home.phase() != BuildingRecord.Phase.UPGRADING) continue;
            var level = LivestockService.level(server, home);
            if (level == null) continue;

            var location = animal.location();
            var entity = level.getEntity(animal.id());
            var position = entity != null ? entity.blockPosition()
                    : location != null && location.homeAnchor().equals(home.anchor()) ? location.position() : null;
            boolean outside = position != null && !LivestockHomes.bounds(home).contains(position);
            if (source >= dayBase + 108) {
                boolean heater = winter && !outside && heaters.computeIfAbsent(home.id(), id -> hasHeater(level, home));
                boolean raining = outside && rain(level);
                // Reconcile ordinary updates owed before entry, then apply the separate festival callback.
                if (location != null) {
                    var prior = eveningMood(animal, firstEveningSlot(animal, source, dayBase), source,
                            dayBase, outside, winter, heater, raining);
                    animal = animal.withCare(animal.settledDay(), prior);
                }
                var result = eveningMood(animal, source, source, dayBase, outside, winter, heater, raining);
                animal = animal.withCare(animal.settledDay(), result);
            }
            data.put(animal.withFestivalExitStamp(destination));
        }
    }
    private static boolean onWater(ServerLevel level, BlockPos pos, LivestockRecord animal) {
        return animal.species() == LivestockSpecies.DUCK && level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER);
    }

    public static void simulateUnloaded(MinecraftServer server) {
        var data = LivestockWorldData.get(server); var buildings = BuildingWorldData.get(server);
        for (var animal : data.all()) {
            if (data.newborn(animal.id()) || !animal.species().hasDefaultBehavior()) continue;
            var home = buildings.find(animal.home()); if (!animal.livesIn(home) || LivestockHomes.suspended(buildings, home)) continue;
            var farm = farm(server, home); var level = LivestockService.level(server, home); if (farm == null || level == null) continue;
            var entity = level.getEntity(animal.id());
            if (entity != null && level.isPositionEntityTicking(entity.blockPosition())) continue;
            var bounds = LivestockHomes.bounds(home); LivestockHomes.load(level, bounds);
            BlockPos pos = animal.location() != null && animal.location().homeAnchor().equals(home.anchor()) ? animal.location().position() : LivestockHomes.spawn(level, home, animal.species(), animal.baby());
            if (pos == null) continue;
            if (LivestockHomes.aboveFloor(home, bounds, pos)) {
                pos = LivestockHomes.spawn(level, home, animal.species(), animal.baby());
                if (pos == null) continue;
                if (entity != null) entity.discard();
                animal = animal.at(animal.location().onFloor(pos));
                data.put(animal);
            }
            var next = animal;
            int stamp = StardewTimeManager.get().getAbsoluteDay() * 144 + StardewTimeManager.get().getCurrentTime() / 10;
            if (com.stardew.craft.animal.rule.AnimalParityRules.shouldSleep(StardewTimeManager.get().getCurrentTime())) {
                next = environment(level, home, animal, pos);
                if (!next.equals(animal)) data.put(next);
                continue;
            }
            // Return decisions also run when weather/door state changes within the same ten-minute slot.
            if (!bounds.contains(pos) && shouldReturn(level, home.id())) {
                if (data.outdoorsAllowed(home.id())) {
                    LivestockHomes.load(level, new BuildingBounds(pos.offset(-24, -1, -24), pos.offset(25, 5, 25)));
                    entrance(level, home, true);
                    var inside = onWater(level, pos, animal)
                            ? DuckSwimming.returnFromWater(level, farm, home, pos, animal)
                            : reachableHome(level, farm, home, pos, animal.species().dimensions(animal.baby()));
                    if (inside != null) pos = inside;
                }
                next = environment(level, home, next, pos);
                if (!next.equals(animal)) data.put(next);
                if (entity != null && !entity.blockPosition().equals(pos)) entity.discard();
                continue;
            }
            if (LivestockTruffles.eligible(level, animal, home, pos) && LivestockTruffles.roll(level, 100)) {
                LivestockTruffles.dig(level, animal, home, pos); next = data.find(animal.id());
            }
            if (animal.location() != null && animal.location().environmentStamp() == stamp) continue;
            if (mayLeave(level, home.id()) && bounds.contains(pos)) entrance(level, home, true);
            if (mayLeave(level, home.id()) && animal.species().grassAmount() > 0 && animal.care().fullness() < 195) {
                // Load a bounded block neighborhood, not an entire farm or new ticking tickets.
                LivestockHomes.load(level, new BuildingBounds(pos.offset(-24, 0, -24), pos.offset(25, 1, 25)));
                var grass = onWater(level, pos, animal) ? null : reachableGrass(level, farm, home, pos, animal.species().dimensions(animal.baby()));
                if (grass != null) { next = graze(level, next, grass); pos = grass; }
            }
            if (mayLeave(level, home.id()) && bounds.contains(pos)) {
                var outside = reachableOutside(level, farm, home, pos, animal.species().dimensions(animal.baby()), false);
                if (outside != null) pos = outside;
            }
            next = environment(level, home, next, pos);
            if (!next.equals(animal)) data.put(next);
            if (entity != null && !entity.blockPosition().equals(pos)) entity.discard();
        }
    }
    public static boolean navigate(net.minecraft.world.entity.PathfinderMob entity, FarmInstance farm, BuildingRecord home, BlockPos target, boolean mayExit) {
        var level = (ServerLevel) entity.level();
        var bounds = LivestockHomes.bounds(home);
        if (LivestockHomes.aboveFloor(home, bounds, target)
                || !standable(level, farm, target, entity.getDimensions(entity.getPose()))) return false;
        var path = entity.getNavigation().createPath(target, 0); if (path == null || !path.canReach()) return false;
        var buildings = BuildingWorldData.get(level.getServer());
        for (int i = 0; i < path.getNodeCount(); i++) {
            var pos = path.getNode(i).asBlockPos(); var claim = buildings.occupying(level.dimension().location(), pos);
            if (i > 0 && (LivestockHomes.aboveFloor(home, bounds, pos) || LivestockHomes.onEquipment(level, pos))) return false;
            if (!farm.containsColumn(pos) || !mayExit && !bounds.contains(pos) || claim != null && !claim.equals(home.id())) return false;
        }
        return entity.getNavigation().moveTo(path, 1);
    }
}
