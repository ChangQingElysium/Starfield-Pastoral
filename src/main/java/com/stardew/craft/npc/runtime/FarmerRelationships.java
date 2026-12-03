package com.stardew.craft.npc.runtime;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Both farmers read the same record. The proposer is retained for the wedding and family events. */
public final class FarmerRelationships {
    public record Relationship(UUID proposer, UUID recipient, int weddingDay, boolean married) {
        public UUID other(UUID player) {
            return proposer.equals(player) ? recipient : recipient.equals(player) ? proposer : null;
        }
    }

    private record Pair(UUID first, UUID second) {
        static Pair of(UUID a, UUID b) {
            return a.compareTo(b) <= 0 ? new Pair(a, b) : new Pair(b, a);
        }
    }

    private final Map<Pair, Relationship> pairs = new HashMap<>();
    private final java.util.Set<Pair> former = new java.util.HashSet<>();
    private final Runnable changed;

    boolean divorced(UUID a, UUID b) { return former.contains(Pair.of(a,b)); }

    java.util.Set<UUID> knownPartners(UUID player) {
        var result = new java.util.HashSet<UUID>();
        for (var pair : pairs.values()) if (pair.other(player) != null) result.add(pair.other(player));
        for (var pair : former) {
            if (pair.first.equals(player)) result.add(pair.second);
            else if (pair.second.equals(player)) result.add(pair.first);
        }
        return result;
    }

    java.util.Set<UUID> marriedFarmers() {
        var ids = new java.util.HashSet<UUID>();
        for (var pair : pairs.values()) {
            if (pair.married()) {
                ids.add(pair.proposer());
                ids.add(pair.recipient());
            }
        }
        return ids;
    }

    FarmerRelationships(Runnable changed) { this.changed = changed; }

    public Relationship between(UUID a, UUID b) { return pairs.get(Pair.of(a, b)); }

    public Relationship commitment(UUID player) {
        for (var pair : pairs.values())
            if (pair.weddingDay > 0 && pair.other(player) != null) return pair;
        return null;
    }

    boolean date(UUID a, UUID b) {
        if (a.equals(b) || between(a, b) != null || commitment(a) != null || commitment(b) != null) return false;
        put(new Relationship(a, b, 0, false));
        return true;
    }

    boolean engage(UUID a, UUID b, int day) {
        if (a.equals(b) || day <= 0 || commitment(a) != null || commitment(b) != null) return false;
        put(new Relationship(a, b, day, false));
        return true;
    }

    boolean finish(UUID proposer, int day) {
        var pair = commitment(proposer);
        if (pair == null || !pair.proposer.equals(proposer) || pair.married || day < pair.weddingDay) return false;
        put(new Relationship(pair.proposer, pair.recipient, day, true));
        return true;
    }

    void divorce(UUID a, UUID b) {
        var key = Pair.of(a,b);
        if (pairs.remove(key) != null) {
            former.add(key);
            changed.run();
        }
    }

    boolean breakUp(UUID a, UUID b) {
        var key = Pair.of(a, b);
        var pair = pairs.get(key);
        if (pair == null || pair.married) return false;
        pairs.remove(key);
        changed.run();
        return true;
    }

    private void put(Relationship relationship) {
        var key = Pair.of(relationship.proposer, relationship.recipient);
        former.remove(key);
        pairs.put(key, relationship);
        changed.run();
    }

    void load(CompoundTag tag) {
        for (var item : tag.getList("FarmerRelationships", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) item;
            if (!row.hasUUID("Proposer") || !row.hasUUID("Recipient")) continue;
            var a = row.getUUID("Proposer");
            var b = row.getUUID("Recipient");
            if (!a.equals(b) && row.getBoolean("Divorced")) {
                former.add(Pair.of(a,b));
                continue;
            }
            int day = row.getInt("WeddingDay");
            if (a.equals(b) || day < 0 || day == 0 && row.getBoolean("Married")) continue;
            if (day > 0 && (commitment(a) != null || commitment(b) != null)) continue;
            pairs.putIfAbsent(Pair.of(a, b), new Relationship(a, b, day, row.getBoolean("Married")));
        }
    }

    void save(CompoundTag tag) {
        var list = new ListTag();
        for (var pair : pairs.values()) {
            var row = new CompoundTag();
            row.putUUID("Proposer", pair.proposer);
            row.putUUID("Recipient", pair.recipient);
            row.putInt("WeddingDay", pair.weddingDay);
            row.putBoolean("Married", pair.married);
            list.add(row);
        }
        for (var key : former) {
            var row = new CompoundTag();
            row.putUUID("Proposer", key.first);
            row.putUUID("Recipient", key.second);
            row.putBoolean("Divorced", true);
            list.add(row);
        }
        tag.put("FarmerRelationships", list);
    }
}
