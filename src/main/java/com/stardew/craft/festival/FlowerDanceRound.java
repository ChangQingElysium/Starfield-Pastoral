package com.stardew.craft.festival;

import com.stardew.craft.festival.client.FlowerDanceCutsceneClientState.Partner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Invitations are transient. Accepted partners and the cast at curtain rise belong to this year's visit. */
final class FlowerDanceRound {
    final Map<UUID, Partner> partners = new LinkedHashMap<>();
    final Map<UUID, Set<String>> greetings = new LinkedHashMap<>();
    // In entrance order, with the gender used by the original choreography.
    final Map<UUID, Boolean> maleCast = new LinkedHashMap<>();
    final Set<UUID> completed = new LinkedHashSet<>();
    boolean leoPresent;
    UUID host;
    boolean staged;

    CompoundTag save() {
        CompoundTag data = new CompoundTag();
        data.putBoolean("LeoPresent", leoPresent);
        data.putBoolean("Staged", staged);
        if (host != null) data.putUUID("Host", host);
        ListTag rows = new ListTag();
        Set<UUID> players = new LinkedHashSet<>(maleCast.keySet());
        players.addAll(partners.keySet());
        players.addAll(greetings.keySet());
        for (var id : players) {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            var partner = partners.get(id);
            if (partner != null) {
                if (partner.kind() == Partner.Kind.NPC) row.putString("Npc", partner.npcId());
                else row.putUUID("Farmer", partner.playerId());
            }
            if (maleCast.containsKey(id)) row.putBoolean("Male", maleCast.get(id));
            if (completed.contains(id)) row.putBoolean("Done", true);
            var seen = new ListTag();
            for (var npc : greetings.getOrDefault(id, Set.of())) seen.add(StringTag.valueOf(npc));
            row.put("Seen", seen);
            rows.add(row);
        }
        data.put("Players", rows);
        return data;
    }

    static FlowerDanceRound load(CompoundTag data) {
        var round = new FlowerDanceRound();
        if (data.contains("LeoPresent", Tag.TAG_BYTE)) {
            round.leoPresent = data.getBoolean("LeoPresent");
        } else {
            switch (data.getString("Leo")) {
                case "WEST_ROW", "SOUTH_ROW" -> round.leoPresent = true;
                case "ABSENT" -> round.leoPresent = false;
                default -> { return null; }
            }
        }
        if (!data.contains("Players", Tag.TAG_LIST)) return null;
        round.staged = data.getBoolean("Staged");
        if (data.hasUUID("Host")) round.host = data.getUUID("Host");
        Set<String> taken = new LinkedHashSet<>();
        Set<UUID> ids = new LinkedHashSet<>();
        for (var raw : data.getList("Players", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            if (!row.hasUUID("Id")) return null;
            var id = row.getUUID("Id");
            if (!ids.add(id)) return null;
            if (row.contains("Npc")) {
                String npc = row.getString("Npc");
                if (!FlowerDanceService.canAskNpcToDance(npc) || !taken.add(npc) || row.contains("Farmer")) return null;
                round.partners.put(id, Partner.npc(npc));
            } else if (row.contains("Farmer")) {
                if (!row.hasUUID("Farmer")) return null;
                var other = row.getUUID("Farmer");
                if (other.equals(id)) return null;
                round.partners.put(id, Partner.player(other));
            }
            if (row.contains("Male", Tag.TAG_BYTE)) round.maleCast.put(id, row.getBoolean("Male"));
            if (row.getBoolean("Done")) {
                if (!round.maleCast.containsKey(id)) return null;
                round.completed.add(id);
            }
            for (var npc : row.getList("Seen", Tag.TAG_STRING)) {
                round.greetings.computeIfAbsent(id, ignored -> new LinkedHashSet<>()).add(npc.getAsString());
            }
        }
        if (round.host != null && !round.maleCast.containsKey(round.host)) return null;
        if (round.staged && round.maleCast.isEmpty()) return null;
        for (var pair : round.partners.entrySet()) {
            var partner = pair.getValue();
            if (partner.kind() == Partner.Kind.PLAYER && !Partner.player(pair.getKey()).equals(round.partners.get(partner.playerId()))) return null;
        }
        return round;
    }
}
