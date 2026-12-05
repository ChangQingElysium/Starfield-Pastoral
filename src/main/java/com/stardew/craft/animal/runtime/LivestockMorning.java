package com.stardew.craft.animal.runtime;

import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/** Schedule animal care and shared silo consumption in the same order after a restart. */
final class LivestockMorning {
    private LivestockMorning() {}

    private record Morning(int day, int order, ServerLevel level, BuildingRecord home, BuildingBounds bounds,
                           List<UUID> residents, boolean autoPetter) {
        Morning next() { return new Morning(day + 1, order, level, home, bounds, residents, autoPetter); }
    }

    static void run(MinecraftServer server) {
        LivestockService.recover(server);
        var data = LivestockWorldData.get(server);
        var buildings = BuildingWorldData.get(server);
        int today = StardewTimeManager.get().getAbsoluteDay();
        for (var animal : data.all()) {
            var previous = buildings.find(animal.home());
            if (OstrichHousing.oldCoop(previous, animal.species()) && previous.farmId().equals(animal.farm())
                    && !LivestockHomes.suspended(buildings, previous)) {
                var world = LivestockService.level(server, previous);
                if (world != null) OstrichHousing.rehouse(world, previous, animal, today);
            }
        }
        // Keep settlement order stable. Read each record again after applying the home's pause receipt.
        var homes = new LinkedHashMap<UUID, List<UUID>>();
        for (var animal : data.all()) homes.computeIfAbsent(animal.home(), ignored -> new ArrayList<>()).add(animal.id());
        buildings.all().stream().filter(b -> PrefabDefinitions.supported(b.family()) && LivestockHomes.automaticFeed(b))
                .forEach(b -> homes.putIfAbsent(b.id(), List.of()));
        var due = new PriorityQueue<Morning>(Comparator.comparingInt(Morning::day).thenComparingInt(Morning::order));
        int order = 0;
        for (var id : homes.keySet()) {
            var home = buildings.find(id);
            // Missing homes retain records and occupancy; they aren't silently sold or deleted.
            if (data.pendingHome(id) || home != null && data.pendingFarm(home.farmId())) continue;
            if (LivestockHomes.suspended(buildings, home)) {
                data.pauseHome(id, today);
                continue;
            }
            var level = LivestockService.level(server, home);
            if (level == null) continue;
            data.resumeHome(id, home.farmId(), today * 144 + StardewTimeManager.get().getCurrentTime() / 10);
            var residents = new ArrayList<UUID>();
            int first = Integer.MAX_VALUE;
            for (var animalId : homes.get(id)) {
                var animal = data.find(animalId);
                if (animal == null || !animal.livesIn(home) || !animal.species().known()) continue;
                // Old saves may already be settled today. Apply the no-feed day-start rule
                // even when no overnight batch is due, independently of chunk visibility.
                var care = animal.care();
                if (care.fullness() != 255 && !data.newborn(animalId) && animal.species().hasDefaultBehavior()
                        && animal.species().grassAmount() < 1) {
                    animal = animal.withCare(animal.settledDay(), new LivestockCare(care.age(), care.ownedDays(),
                            care.friendship(), care.happiness(), 255, care.daysSinceLay(), care.quality(), care.petted(), care.autoPetted()));
                    data.put(animal);
                }
                residents.add(animalId);
                first = Math.min(first, animal.settledDay() + 1);
            }
            if (LivestockHomes.automaticFeed(home)) {
                // A new empty house has no historical meals. A known house must keep its
                // place in the shared silo order, even before a newly purchased hen arrived.
                int refill = data.feedDay(id) < 0 ? today : data.feedDay(id) + 1;
                first = Math.min(first, refill);
            }
            if (first > today) continue;
            var bounds = LivestockHomes.bounds(home);
            LivestockHomes.load(level, bounds);
            // The building tick skips unloaded claims. Recheck after loading, before
            // automatic feeding and birth eligibility use yesterday's facility state.
            if (home.mode() == BuildingRecord.Mode.SELF_BUILT && home.phase() == BuildingRecord.Phase.READY) {
                BuildingResidence.refresh(level, home);
                home = buildings.find(id);
            }
            boolean autoPetter = false;
            for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive())) {
                if (StardewAnimalFacilities.count(level, pos, StardewAnimalFacilities.Role.AUTO_PETTER) > 0) {
                    autoPetter = true;
                    break;
                }
            }
            due.add(new Morning(first, order++, level, home, bounds, residents, autoPetter));
        }
        // A later morning must never spend hay before every earlier morning has had
        // its turn. Keep only the next due day per home, even for a long interruption.
        var settlement = new LivestockSettlement(server, data);
        while (!due.isEmpty()) {
            var morning = due.remove();
            if (data.pendingFarm(morning.home().farmId())) continue;
            settle(server, data, settlement, morning);
            if (morning.day() < today) due.add(morning.next());
        }
        data.forgetSettledBedtimes();
    }

    private static void settle(MinecraftServer server, LivestockWorldData data,
                               LivestockSettlement settlement, Morning morning) {
        var home = morning.home();
        var id = home.id();
        var level = morning.level();
        var bounds = morning.bounds();
        var residents = morning.residents();
        int day = morning.day();
        boolean autoPetter = morning.autoPetter();
        var meals = new LivestockMeals(level, bounds);
        var next = new ArrayList<LivestockRecord>();
        var eggs = new ArrayList<LivestockWorldData.Product>();
        boolean festival = FestivalService.isFestivalDay((day - 1) % 28 + 1, (day - 1) / 28 % 4);
        boolean open = data.outdoorsAllowed(id);
        double luck = LivestockProducts.dailyLuck(server, home, day);
        for (var animalId : residents) {
            var animal = data.find(animalId);
            if (animal == null || !animal.livesIn(home) || animal.settledDay() >= day) continue;
            if (data.newborn(animalId)) {
                next.add(animal.withCare(day, animal.care()));
                continue;
            }
            var projection = level.getEntity(animalId) instanceof PathfinderMob mob ? mob : null;
            if (projection != null) {
                // The middle of a bank hop is neither a safe spawn nor a completed crossing.
                var pos = projection instanceof LivestockEntity bird && bird.afloat() && animal.location() != null
                        ? animal.location().position() : projection.blockPosition();
                animal = LivestockOutdoors.environment(level, home, animal, pos);
            }
            // Recheck the physical position. Old saves may count the porch as indoors.
            boolean outside = LivestockOutdoors.outside(level, home, animal);
            if (outside && open) {
                var inside = LivestockHomes.spawn(level, home, animal.species(), animal.baby());
                if (inside != null) {
                    animal = recall(animal, projection, inside, home, day, data.earlyBedtime(day));
                    outside = false;
                }
            }
            boolean feed = !outside && animal.species().hasDefaultBehavior() && animal.species().grassAmount() > 0
                    && animal.care().fullness() < 200 && meals.eat();
            var random = StardewDeterministicRandom.create(animal.randomId() / 2, day, 0);
            var settled = LivestockDayState.settle(level, home, animal, day, feed, festival, outside,
                    !outside && !open, random, eggs, luck);
            if (animal.location() != null)
                settled = settled.at(new LivestockLocation(animal.location().position(), home.anchor(), outside,
                        day * 144 + 36, outside));
            if (autoPetter && !outside && settled.species().hasDefaultBehavior())
                settled = settled.withCare(day, settled.care().pet(settled.species(), false, true));
            next.add(settled);
        }
        int stored = data.hay(home.farmId());
        if (LivestockHomes.automaticFeed(home) && home.residence() == BuildingRecord.Residence.VALID
                && data.feedDay(id) < day && stored > 0)
            stored = meals.refill(stored, LivestockHomes.capacity(level, home));
        if (next.isEmpty() && data.feedDay(id) >= day) return;
        var collectors = new LinkedHashMap<>(LivestockCollectors.collect(level, home, next, eggs));
        if (!eggs.isEmpty()) {
            var floor = new LivestockFloor(level, home, next, data.eggs());
            eggs.replaceAll(floor::place);
        }
        meals.mergeInto(level, collectors);
        var stats = LivestockStats.plan(next);
        settlement.submit(new LivestockWorldData.Batch(id, next, eggs, meals.consumed(),
                meals.filled(), home.farmId(), stored, day, collectors, stats), false);
    }

    private static LivestockRecord recall(LivestockRecord animal, PathfinderMob projection, BlockPos inside,
                                          BuildingRecord home, int day, boolean early) {
        boolean resting = projection == null || projection.getNavigation().isDone();
        if (!early && resting)
            animal = animal.withCare(animal.settledDay(), animal.care().mood(animal.care().happiness() / 2));
        if (projection != null) {
            projection.getNavigation().stop();
            projection.setDeltaMovement(Vec3.ZERO);
            projection.teleportTo(inside.getX() + .5, inside.getY(), inside.getZ() + .5);
        }
        return animal.at(new LivestockLocation(inside, home.anchor(), false, day * 144 + 36, false));
    }
}
