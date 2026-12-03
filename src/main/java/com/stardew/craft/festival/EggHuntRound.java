package com.stardew.craft.festival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One year's contest. The spot owners are also the source of every player's score. */
final class EggHuntRound {
    enum Phase { FREE, MAIN_EVENT_INTRO, EGG_HUNT_ACTIVE, AWARD_CUTSCENE, FESTIVAL_ENDING, EGG_HUNT_PENDING_POINTS }

    Phase phase = Phase.FREE;
    UUID id = UUID.randomUUID();
    int remainingTicks;
    final Set<UUID> entrants = new LinkedHashSet<>();
    final Set<UUID> introDone = new LinkedHashSet<>();
    final Set<UUID> awardCast = new LinkedHashSet<>();
    final Set<UUID> awardDone = new LinkedHashSet<>();
    final Map<UUID, String> winners = new LinkedHashMap<>();
    final Map<Integer, UUID> spotOwners = new LinkedHashMap<>();
    boolean legacySpots;
    boolean introStaged;
    boolean awardStaged;

    boolean collect(int spot, int spotCount, UUID player) {
        return phase == Phase.EGG_HUNT_ACTIVE && spot >= 0 && spot < spotCount && entrants.contains(player)
            && spotOwners.putIfAbsent(spot, player) == null;
    }

    int score(UUID player) {
        return (int) spotOwners.values().stream().filter(player::equals).count();
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("SpotLayout", legacySpots ? 0 : 1);
        tag.putUUID("Id", id);
        tag.putString("Phase", phase.name());
        tag.putInt("Ticks", remainingTicks);
        tag.putBoolean("IntroStaged", introStaged);
        tag.putBoolean("AwardStaged", awardStaged);
        var players = new ListTag();
        for (UUID uuid : entrants) {
            var row = new CompoundTag();
            row.putUUID("Player", uuid);
            row.putBoolean("IntroDone", introDone.contains(uuid));
            row.putBoolean("AwardCast", awardCast.contains(uuid));
            row.putBoolean("AwardDone", awardDone.contains(uuid));
            if (winners.containsKey(uuid)) row.putString("WinnerName", winners.get(uuid));
            players.add(row);
        }
        tag.put("Players", players);
        var spots = new ListTag();
        spotOwners.forEach((spot, uuid) -> {
            var row = new CompoundTag();
            row.putInt("Spot", spot);
            row.putUUID("Player", uuid);
            spots.add(row);
        });
        tag.put("Spots", spots);
        return tag;
    }

    static EggHuntRound load(CompoundTag tag) {
        var round = new EggHuntRound();
        if (!tag.hasUUID("Id") || !tag.contains("Players", Tag.TAG_LIST) || !tag.contains("Spots", Tag.TAG_LIST)) return null;
        round.id = tag.getUUID("Id");
        round.legacySpots = tag.getInt("SpotLayout") == 0;
        try {
            round.phase = Phase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException unknownPhase) {
            return null;
        }
        round.remainingTicks = Math.max(0, tag.getInt("Ticks"));
        round.introStaged = tag.getBoolean("IntroStaged");
        round.awardStaged = tag.getBoolean("AwardStaged");
        for (var raw : tag.getList("Players", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            if (!row.hasUUID("Player")) return null;
            UUID player = row.getUUID("Player");
            round.entrants.add(player);
            if (row.getBoolean("IntroDone")) round.introDone.add(player);
            if (row.getBoolean("AwardCast")) round.awardCast.add(player);
            if (row.getBoolean("AwardDone")) round.awardDone.add(player);
            if (row.contains("WinnerName", Tag.TAG_STRING)) round.winners.put(player, row.getString("WinnerName"));
        }
        for (var raw : tag.getList("Spots", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            if (!row.contains("Spot", Tag.TAG_INT) || row.getInt("Spot") < 0 || !row.hasUUID("Player")
                || !round.entrants.contains(row.getUUID("Player"))) return null;
            if (round.spotOwners.putIfAbsent(row.getInt("Spot"), row.getUUID("Player")) != null) return null;
        }
        return round;
    }
}
