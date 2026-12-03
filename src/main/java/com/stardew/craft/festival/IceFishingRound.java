package com.stardew.craft.festival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The contestants survive both cutscenes. Only the online contestants take part in scoring the result. */
final class IceFishingRound {
    static final int DURATION_TICKS = 120 * 20;
    static final int MIN_WINNING_SCORE = 5;

    enum Phase { FREE, INTRO_CUTSCENE, FISHING, AWARD_CUTSCENE }
    Phase phase = Phase.FREE;
    int remainingTicks;
    final Map<UUID, Integer> scores = new LinkedHashMap<>();
    final Set<UUID> cast = new LinkedHashSet<>();
    final Set<UUID> done = new LinkedHashSet<>();
    final Map<UUID, String> winners = new LinkedHashMap<>();

    void stage(Phase next, List<UUID> participants) {
        phase = next;
        cast.clear();
        cast.addAll(participants);
        done.clear();
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("Phase", phase.name());
        tag.putInt("Ticks", remainingTicks);
        var players = new ListTag();
        scores.forEach((id, score) -> {
            var row = new CompoundTag();
            row.putUUID("Player", id);
            row.putInt("Score", score);
            row.putBoolean("Cast", cast.contains(id));
            row.putBoolean("Done", done.contains(id));
            if (winners.containsKey(id)) row.putString("Winner", winners.get(id));
            players.add(row);
        });
        tag.put("Players", players);
        return tag;
    }

    static IceFishingRound load(CompoundTag tag) {
        var round = new IceFishingRound();
        if (!tag.contains("Ticks", Tag.TAG_INT) || !tag.contains("Players", Tag.TAG_LIST)) return null;
        try {
            round.phase = Phase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException unknownPhase) {
            return null;
        }
        round.remainingTicks = tag.getInt("Ticks");
        if (round.remainingTicks < 0 || round.remainingTicks > DURATION_TICKS) return null;
        for (var element : tag.getList("Players", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) element;
            if (!row.hasUUID("Player") || !row.contains("Score", Tag.TAG_INT) || row.getInt("Score") < 0) return null;
            UUID id = row.getUUID("Player");
            if (round.scores.put(id, row.getInt("Score")) != null) return null;
            if (row.getBoolean("Cast")) round.cast.add(id);
            if (row.getBoolean("Done")) {
                if (!round.cast.contains(id)) return null;
                round.done.add(id);
            }
            if (row.contains("Winner", Tag.TAG_STRING)) {
                if (round.phase != Phase.AWARD_CUTSCENE || !round.cast.contains(id) || round.scores.get(id) < MIN_WINNING_SCORE) return null;
                round.winners.put(id, row.getString("Winner"));
            }
        }
        return round.scores.isEmpty() || round.cast.isEmpty() ? null : round;
    }
}
