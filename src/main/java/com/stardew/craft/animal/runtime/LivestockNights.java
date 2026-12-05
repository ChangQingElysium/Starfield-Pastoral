package com.stardew.craft.animal.runtime;

import com.stardew.craft.animal.rule.AnimalNightEventRules;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** One shared personal animal event per farm, after world scenes and household questions.
 * BirthDays is the existing per-farm receipt. Replaying a viewer's film never rolls again. */
public final class LivestockNights {
    private LivestockNights() {}

    public static String settle(ServerLevel valley, FarmInstance farm, int day, boolean available) {
        var server = valley.getServer();
        var data = LivestockWorldData.get(server);
        UUID id = farm.getInstanceId();
        int previous = data.birthDay(id);
        if (previous >= day) return null;
        data.birthDay(id, day);
        if (previous < 0 || !available || data.pendingFarm(id)) return null;
        var random = StardewDeterministicRandom.create(id.getLeastSignificantBits(), day, 0);
        if (random.nextDouble() < .5) {
            if (data.all().stream().noneMatch(a -> a.farm().equals(id) && data.newborn(a.id()))) {
                LivestockBirths.roll(server, farm, day, random);
            }
            return null;
        }
        // Never invent a destructive event during first import, delayed catch-up or recovery.
        if (previous != day - 1) return null;
        var setup = StardewDeterministicRandom.create(valley.getSeed(), day, 0);
        return setup.nextDouble() < .5 ? null : attack(valley, id, day, setup);
    }

    private static String attack(ServerLevel valley, UUID farm, int day, StardewDeterministicRandom random) {
        var server = valley.getServer();
        var data = LivestockWorldData.get(server);
        var buildings = BuildingWorldData.get(server);
        var homes = buildings.all().stream().filter(b -> b.farmId().equals(farm))
                .sorted(Comparator.comparing(BuildingRecord::id)).toList();
        var outside = data.all().stream().filter(a -> a.farm().equals(farm) && a.settledDay() == day
                && a.location() != null && a.location().leftOut() && a.location().outside()
                && !data.newborn(a.id()) && a.species().known()).sorted(Comparator.comparingLong(LivestockRecord::randomId)).toList();
        for (var home : homes) {
            if (!LivestockHomes.accepts(home) || LivestockHomes.suspended(buildings, home)) continue;
            var stranded = outside.stream().filter(a -> a.livesIn(home)
                    && LivestockOutdoors.outside(null, home, a)).toList();
            if (!AnimalNightEventRules.buildingCanBeAttacked(data.outdoorsAllowed(home.id()), stranded.size())
                    || !AnimalNightEventRules.selectsBuilding(random.nextDouble(), homes.size())) continue;
            var victim = com.stardew.craft.port.PortJava.getFirst(stranded);
            data.remove(victim.id());
            for (var level : server.getAllLevels()) {
                if (level.getEntity(victim.id()) instanceof LivestockEntity entity) entity.discard();
            }
            for (var survivor : outside) {
                if (survivor.id().equals(victim.id())) continue;
                var extra = survivor.extra();
                extra.putInt("MoodMessage", 5);
                data.put(survivor.extra(extra));
            }
            return victim.name().isBlank() ? victim.species().definitionId() : victim.name();
        }
        return null;
    }
}
