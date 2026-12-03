package com.stardew.craft.npc.runtime;

import com.google.gson.JsonObject;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.pet.PetService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

final class SpousePorch {
    private SpousePorch() {}

    static boolean clear(ServerLevel level, SpouseResidence home) {
        var spot = home.porchStandingSpot();
        return level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)
                && !FamilyMorning.kitchenBlocked(level, spot) && level.getFluidState(spot).isEmpty();
    }

    static boolean visit(ServerLevel level, String npc, SpouseResidence home, StardewTimeManager time, String weather, String outing) {
        var friends = NpcFriendshipDataManager.get(level);
        var owner = friends.spouseOwner(npc);
        var state = friends.get(owner, npc);
        int day = time.getAbsoluteDay();
        if (state == null || NpcRuntimeDataManager.get(level).getOrCreate(npc).isHiddenOnDay(day)) return false;
        if (state.porchDecisionDay == day) {
            if (state.chore.pending()) SpouseChores.queue(level, owner, npc, day);
            return state.porchLine >= 0;
        }
        var spot = home.porchStandingSpot();
        if (!level.hasChunkAt(spot)) return false;
        var dialogue = NpcDataRegistry.dialogues().get(npc);
        if (dialogue == null || !(dialogue.get("married_home") instanceof JsonObject sheet)) return false;
        SpouseAffection.captureBed(level, state, day, home);
        var random = StardewDeterministicRandom.createFromDoubles(day, level.getSeed()/2, owner.getLeastSignificantBits(), 0, 0);
        boolean roommate = state.isRoommate();
        boolean rain = "Rain".equalsIgnoreCase(weather) || "Storm".equalsIgnoreCase(weather);
        String season = time.getSeasonName().toLowerCase(Locale.ROOT);
        var morning = sheet.getAsJsonObject((rain ? "Rainy_Day_" : "Indoor_Day_") + random.nextInt(5));
        boolean patio = SpousePatio.saturday(npc,home,time,weather);
        state.porchDecisionDay = day;
        state.porchLine = -1;
        state.chore = SpouseChores.Result.NONE;
        state.filledPetBowls = false;
        state.alternatePorchLine = -1;
        state.alternateFeed = false;
        if (rain == roommate && !"GreenRain".equalsIgnoreCase(weather) && !patio && outing == null && state.sleptInBed()
                && !sheet.has(season+"_"+time.getCurrentDay()) && morning != null
                && (!morning.has("gifts") || !morning.getAsJsonObject("gifts").has("0"))) {
            if (!FamilyMorning.unhappy(state, day, random)) {
                // The preceding family duty has already been resolved for this household.
                if (FamilyMorning.expectingSoon(level, npc, home, owner, day)) random.nextDouble();
                random.nextDouble(); // Child dialogue is rolled even when there are no children.
                if (random.nextDouble() < .4 && clear(level, home)) {
                    if (!roommate) {
                        state.filledPetBowls = PetService.fillSpouseBowls(level, home.farm().getInstanceId(), day);
                        if (random.nextDouble() < .6 && time.getCurrentSeason() != 3 && !home.farm().spouseWateredCrops(day)) {
                            state.chore = SpouseChores.Result.PENDING;
                            var alternate = random.copy();
                            state.alternateFeed = alternate.nextDouble() < .6;
                            state.alternatePorchLine = alternate.nextInt(5);
                        } else if (random.nextDouble() < .6 && !home.farm().spouseFedAnimals(day)) {
                            state.chore = SpouseChores.Result.FEED_PENDING;
                        } else if (!home.farm().fences().repaired(day)) {
                            state.chore = SpouseChores.Result.REPAIR_PENDING;
                        }
                        if (state.chore.pending()) SpouseChores.queue(level, owner, npc, day);
                    }
                    state.porchLine = random.nextInt(5);
                }
            }
        }
        friends.setDirty();
        return state.porchLine >= 0;
    }
}
