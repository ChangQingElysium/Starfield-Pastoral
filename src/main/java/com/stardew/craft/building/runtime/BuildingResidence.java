package com.stardew.craft.building.runtime;

import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities;
import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.Role;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Facility counts within the fixed management range. No roof, enclosure or minimum-air requirement. */
public final class BuildingResidence {
    private BuildingResidence() {}
    public record Assessment(boolean loaded, int troughs, int automaticTroughs,
                             int hoppers, int incubators, int eligibleTier, List<ResidenceEquipment.Fault> faults) {}

    public static Assessment scan(ServerLevel level, BuildingBounds bounds, net.minecraft.resources.ResourceLocation family) {
        if (!level.hasChunksAt(bounds.min(), bounds.maxInclusive())) return new Assessment(false, 0, 0, 0, 0, 0, List.of());
        var faults = new ArrayList<ResidenceEquipment.Fault>();
        int troughs = 0, automatic = 0, hoppers = 0, incubators = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = bounds.min().getX(); x < bounds.maxExclusive().getX(); x++) {
            for (int z = bounds.min().getZ(); z < bounds.maxExclusive().getZ(); z++) {
                for (int y = bounds.min().getY(); y < bounds.maxExclusive().getY(); y++) {
                    cursor.set(x, y, z);
                    var resolved = StardewAnimalFacilities.resolve(level, cursor);
                    var facility = resolved.access();
                    troughs += Math.max(0, facility.units(Role.TROUGH));
                    automatic += Math.max(0, facility.units(Role.AUTOMATIC_TROUGH));
                    int hopper = Math.max(0, facility.units(Role.HOPPER));
                    int incubator = Math.max(0, facility.units(Role.INCUBATOR));
                    if (resolved.builtin() && (hopper > 0 || incubator > 0)) {
                        var issue = ResidenceEquipment.inspect(level, bounds, cursor);
                        if (issue != null) {
                            faults.add(issue);
                            continue;
                        }
                    }
                    hoppers += hopper;
                    incubators += incubator;
                }
            }
        }
        int eligible = 0;
        for (var tier : PrefabDefinitions.get(family).tiers()) {
            var needs = PrefabDefinitions.facilities(family,tier.level());
            // Automatic troughs also provide usable feeding places for earlier tiers.
            if (troughs + automatic >= needs.troughs() && automatic >= needs.automaticTroughs()
                    && hoppers >= needs.hoppers() && incubators >= needs.incubators()) eligible = tier.level();
        }
        return new Assessment(true, troughs, automatic, hoppers, incubators, eligible, List.copyOf(faults));
    }

    public static Assessment refresh(ServerLevel level, BuildingRecord record) {
        Assessment assessment = scan(level, record.claim(), record.family());
        if (assessment.loaded()) {
            var residence = assessment.eligibleTier() >= record.tier() ? BuildingRecord.Residence.VALID : BuildingRecord.Residence.INVALID;
            if (record.residence() != residence && record.phase() == BuildingRecord.Phase.READY) {
                BuildingWorldData.get(level.getServer()).assessResidence(record.id(), record.revision(), assessment.eligibleTier());
            }
        }
        return assessment;
    }
}
