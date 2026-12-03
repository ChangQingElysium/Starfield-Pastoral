package com.stardew.craft.festival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** The show has one shared boat clock, but every spectator can finish their own closing dialogue. */
final class MoonlightJelliesRound {
    enum Phase { FREE, READY, SAILING }

    final Set<UUID> cast = new LinkedHashSet<>();
    final Set<UUID> completed = new LinkedHashSet<>();
    Phase phase = Phase.FREE;
    boolean gathered;
    int sailingTicks;
    long kneelStart = -1;

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("Phase", phase.name());
        tag.putBoolean("Gathered", gathered);
        tag.putInt("SailingTicks", sailingTicks);
        tag.putLong("KneelStart", kneelStart);
        var viewers = new ListTag();
        for (var id : cast) {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            row.putBoolean("Done", completed.contains(id));
            viewers.add(row);
        }
        tag.put("Viewers", viewers);
        return tag;
    }

    static MoonlightJelliesRound load(CompoundTag tag) {
        var round = new MoonlightJelliesRound();
        try {
            round.phase = Phase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException ex) {
            return null;
        }
        if (!(tag.get("Viewers") instanceof ListTag viewers) || !tag.contains("SailingTicks", Tag.TAG_INT)
            || !tag.contains("KneelStart", Tag.TAG_LONG)) return null;
        round.gathered = tag.getBoolean("Gathered");
        round.sailingTicks = tag.getInt("SailingTicks");
        round.kneelStart = tag.getLong("KneelStart");
        if (round.sailingTicks < 0 || (round.phase == Phase.READY && round.sailingTicks != 0)) return null;
        for (var raw : viewers) {
            if (!(raw instanceof CompoundTag row) || !row.hasUUID("Id")) return null;
            var id = row.getUUID("Id");
            if (!round.cast.add(id)) return null;
            if (row.getBoolean("Done")) round.completed.add(id);
        }
        return round.cast.isEmpty() || round.phase == Phase.FREE ? null : round;
    }
}
