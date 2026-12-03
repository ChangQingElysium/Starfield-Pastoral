package com.stardew.craft.npc.runtime;

import com.stardew.craft.animal.runtime.LivestockService;
import com.stardew.craft.farm.FarmDailyProcessHelper;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.npc.data.HouseholdDialogueLine;
import com.stardew.craft.pet.PetWorldData;
import com.stardew.craft.time.StardewTimeManager;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

public final class SpouseChores {
    enum Result {
        NONE, PENDING, WATERED, ALREADY_WET, FEED_PENDING, FED, REPAIR_PENDING, REPAIRED;

        boolean pending() { return this == PENDING || this == FEED_PENDING || this == REPAIR_PENDING; }

        static Result read(String value) {
            for (var result : values()) if (result.name().equals(value)) return result;
            return NONE;
        }
    }

    private record Visit(UUID owner, String npc, int day) {}
    private static final Map<ServerLevel, LinkedHashSet<Visit>> visits = new WeakHashMap<>();
    private SpouseChores() {}

    static void queue(ServerLevel level, UUID owner, String npc, int day) {
        visits.computeIfAbsent(level, ignored -> new LinkedHashSet<>()).add(new Visit(owner, npc, day));
    }

    // Dawn flushes after crops, sprinklers and livestock. A later schedule resolution also flushes
    // on the server tick, including a persisted porch decision restored after a restart.
    public static void afterFarmSettlement(ServerLevel level) {
        var pending = visits.remove(level);
        if (pending == null) return;
        var friends = NpcFriendshipDataManager.get(level);
        for (var visit : pending) {
            var state = friends.get(visit.owner(), visit.npc());
            if (state == null || !state.isMarried() || !state.chore.pending()
                    || state.porchDecisionDay != visit.day() || visit.day() != StardewTimeManager.get().getAbsoluteDay()) continue;
            var farm = friends.marriageFarm(level, visit.owner(), visit.npc());
            if (!FarmDailyProcessHelper.shouldProcessFarm(level, farm)) continue;
            if (state.chore == Result.PENDING && farm.spouseWateredCrops(visit.day())) {
                // Another spouse took the watering branch first. Resume the original else-if roll.
                if (state.alternatePorchLine >= 0) state.porchLine = state.alternatePorchLine;
                state.chore = state.alternateFeed ? Result.FEED_PENDING : Result.REPAIR_PENDING;
            }
            if (state.chore == Result.FEED_PENDING && farm.spouseFedAnimals(visit.day())) state.chore = Result.REPAIR_PENDING;
            if (state.chore == Result.PENDING) {
                state.chore = SpouseWatering.water(level, farm);
                if (state.chore == Result.WATERED) {
                    farm.recordSpouseWatering(visit.day());
                    FarmInstanceRegistry.get(level.getServer()).setDirty();
                }
            } else if (state.chore == Result.FEED_PENDING) {
                boolean fed = LivestockService.feedForSpouse(level.getServer(), farm.getInstanceId(), visit.day());
                state.chore = fed ? Result.FED : Result.NONE;
                if (fed) {
                    farm.recordSpouseFeeding(visit.day());
                    FarmInstanceRegistry.get(level.getServer()).setDirty();
                }
            } else if (state.chore == Result.REPAIR_PENDING) {
                state.chore = farm.fences().repairNearby(level,farm,visit.day()) ? Result.REPAIRED : Result.NONE;
            }
            friends.setDirty();
        }
    }

    static int pages(NpcFriendshipDataManager.FriendshipState state) {
        return switch (state.chore) {
            case WATERED, FED, REPAIRED -> state.filledPetBowls ? 2 : 1;
            case ALREADY_WET -> 1;
            default -> 0;
        };
    }

    static String line(ServerLevel level, FarmInstance farm, String npc,
                       NpcFriendshipDataManager.FriendshipState state, int page) {
        if (page == 0) {
            String key = switch (state.chore) {
                case WATERED -> "watered";
                case FED -> "fed_animals";
                case REPAIRED -> "repaired_fences";
                case ALREADY_WET -> "already_wet";
                default -> throw new IllegalStateException("No morning chore dialogue for " + state.chore);
            };
            return new HouseholdDialogueLine(HouseholdDialogueLine.CHORE + key, List.of(), FamilyNight.npcMale(npc)).reference();
        }
        var pets = PetWorldData.get(level.getServer()).forFarm(farm.getInstanceId());
        String name = pets.stream().filter(pet -> !pet.indoors).findFirst().or(() -> pets.stream().findFirst()).map(pet -> pet.name).orElse("");
        return new HouseholdDialogueLine(HouseholdDialogueLine.CHORE + (pets.size() > 1 ? "pets" : "pet"), List.of(name)).reference();
    }

}
