package com.stardew.craft.animal.runtime;

import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities;
import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.Role;
import com.stardew.craft.building.runtime.BuildingBounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** One house, one night. Residents eat existing portions before automatic troughs refill. */
final class LivestockMeals {
    private static final class Trough {
        final BlockPos pos;
        final int automaticPlaces;
        final int initial;
        int remaining;

        Trough(BlockPos pos, int automaticPlaces, int hay) {
            this.pos = pos.immutable();
            this.automaticPlaces = automaticPlaces;
            initial = remaining = Math.max(0, hay);
        }
    }

    private final List<Trough> troughs = new ArrayList<>();
    private final List<BlockPos> consumed = new ArrayList<>();
    private final List<BlockPos> filled = new ArrayList<>();
    private int next;

    LivestockMeals(ServerLevel level, BuildingBounds bounds) {
        for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive())) {
            var access = StardewAnimalFacilities.resolve(level, pos).access();
            int automatic = Math.max(0, access.units(Role.AUTOMATIC_TROUGH));
            if (automatic > 0 || access.units(Role.TROUGH) > 0)
                troughs.add(new Trough(pos, automatic, access.hay()));
        }
    }

    boolean eat() {
        while (next < troughs.size()) {
            var trough = troughs.get(next);
            if (trough.remaining > 0) {
                trough.remaining--;
                consumed.add(trough.pos);
                return true;
            }
            next++;
        }
        return false;
    }

    int refill(int stored, int capacity) {
        for (var trough : troughs) {
            if (stored == 0 || capacity <= 0) break;
            int places = Math.min(capacity, trough.automaticPlaces);
            capacity -= places;
            int amount = Math.min(stored, Math.max(0, places - trough.remaining));
            stored -= amount;
            trough.remaining += amount;
            for (int i = 0; i < amount; i++) filled.add(trough.pos);
        }
        return stored;
    }

    List<BlockPos> consumed() { return List.copyOf(consumed); }
    List<BlockPos> filled() { return List.copyOf(filled); }

    void mergeInto(ServerLevel level, Map<BlockPos, CompoundTag> plans) {
        for (var trough : troughs) {
            // A consumed and immediately replaced portion leaves the machine unchanged.
            // The silo deduction still belongs to the same durable ledger batch.
            if (trough.remaining == trough.initial) continue;
            var facility = StardewAnimalFacilities.resolve(level, trough.pos);
            // An addon may implement both collection and feeding in one block.
            var previous = plans.get(trough.pos);
            var state = previous == null ? facility.access().snapshot() : previous.getCompound("State");
            plans.put(trough.pos, facility.plan(facility.access().withHay(state, trough.remaining)));
        }
    }
}
