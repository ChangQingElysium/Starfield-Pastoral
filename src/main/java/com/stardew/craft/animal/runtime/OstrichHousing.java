package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import net.minecraft.server.level.ServerLevel;

/** Saves made while the builtin ostrich was assigned to a coop keep their animals and receipts. */
public final class OstrichHousing {
    private OstrichHousing() {}

    public static boolean oldCoop(BuildingRecord home, LivestockSpecies species) {
        return home != null && species == LivestockSpecies.OSTRICH
                && home.family().equals(PrefabDefinitions.COOP) && species.family().equals(PrefabDefinitions.BARN);
    }

    public static BuildingRecord availableBarn(ServerLevel level, BuildingRecord oldHome, boolean baby, boolean loadForClaim) {
        var buildings = BuildingWorldData.get(level.getServer());
        var animals = LivestockWorldData.get(level.getServer());
        for (var barn : buildings.all()) {
            if (!barn.farmId().equals(oldHome.farmId()) || !barn.dimension().equals(oldHome.dimension())
                    || !barn.family().equals(PrefabDefinitions.BARN) || LivestockHomes.suspended(buildings, barn)
                    || !LivestockHomes.accepts(barn, LivestockSpecies.OSTRICH)) continue;
            var bounds = LivestockHomes.bounds(barn);
            if (!level.hasChunksAt(bounds.min(), bounds.maxInclusive())) {
                if (!loadForClaim) continue;
                LivestockHomes.load(level, bounds);
            }
            if (LivestockHomes.accepts(level, barn, LivestockSpecies.OSTRICH)
                    && animals.occupancy(barn.id()) < LivestockHomes.capacity(level, barn)
                    && LivestockHomes.spawn(level, barn, LivestockSpecies.OSTRICH, baby) != null) return barn;
        }
        return null;
    }

    static void rehouse(ServerLevel level, BuildingRecord oldHome, LivestockRecord animal, int day) {
        var data = LivestockWorldData.get(level.getServer());
        var barn = availableBarn(level, oldHome, animal.baby(), false);
        if (barn == null) {
            if (animal.settledDay() < day) data.put(animal.withCare(day, animal.care()));
            return;
        }
        data.put(animal.rehome(barn.id()).withCare(day, animal.care()));
        var projection = level.getEntity(animal.id());
        if (projection != null) projection.discard();
    }
}
