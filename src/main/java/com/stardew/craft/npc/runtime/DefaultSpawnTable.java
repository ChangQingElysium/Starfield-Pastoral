package com.stardew.craft.npc.runtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.npc.data.NpcDataRegistry;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Read-only index of the {@code default_spawns} event data, rebuilt whenever the registry hands out a different
 * document (the registry freezes its JSON and replaces it wholesale). Entry fields are parsed on first use and
 * remembered, so malformed fields fail at the same call sites, in the same way, as the JSON-walking code did.
 */
final class DefaultSpawnTable {
    static final String EVENT_ID = "default_spawns";
    private static final DefaultSpawnTable EMPTY = new DefaultSpawnTable(null);
    private static volatile DefaultSpawnTable current = EMPTY;

    private final JsonObject root;
    /** {@code "spawns"} exists but is not an object: the tick path ignores it, every other caller used to throw. */
    private final boolean spawnsNotObject;
    /** Only members whose value is a JSON object, as {@code has(id) && get(id).isJsonObject()} required. */
    private final Map<String, Entry> entries = new HashMap<>();

    private DefaultSpawnTable(JsonObject root) {
        this.root = root;
        JsonElement spawns = root == null ? null : root.get("spawns");
        this.spawnsNotObject = spawns != null && !spawns.isJsonObject();
        if (spawns != null && spawns.isJsonObject()) {
            for (Map.Entry<String, JsonElement> member : spawns.getAsJsonObject().entrySet()) {
                if (member.getValue().isJsonObject()) {
                    entries.put(member.getKey(), new Entry(member.getValue().getAsJsonObject()));
                }
            }
        }
    }

    static DefaultSpawnTable current() {
        JsonObject root = NpcDataRegistry.events().get(EVENT_ID);
        DefaultSpawnTable table = current;
        if (table.root != root) {
            table = root == null ? EMPTY : new DefaultSpawnTable(root);
            current = table;
        }
        return table;
    }

    /** For tests: an index over an arbitrary document. */
    static DefaultSpawnTable of(JsonObject root) {
        return new DefaultSpawnTable(root);
    }

    /** Spawn tick lookup: the canonical id first, then the raw profile id; a malformed {@code "spawns"} has no entries. */
    Entry lenient(String canonicalId, String rawId) {
        Entry entry = entries.get(canonicalId);
        if (entry == null && rawId != null) {
            entry = entries.get(rawId);
        }
        return entry;
    }

    /** Every other lookup: a non-object {@code "spawns"} fails exactly as {@code getAsJsonObject("spawns")} did. */
    Entry strict(String npcId) {
        if (spawnsNotObject) {
            throw new ClassCastException("default_spawns.spawns is not a JSON object");
        }
        return entries.get(npcId);
    }

    static JsonObject json(Entry entry) {
        return entry == null ? null : entry.json;
    }

    /** Parsed x/y/z/yaw of one entry; absent fields keep the caller's defaults. */
    record SpawnCoords(boolean hasX, double x, boolean hasY, double y, boolean hasZ, double z, boolean hasYaw, float yaw) {
    }

    static final class Entry {
        private final JsonObject json;
        private volatile SpawnCoords coords;
        private volatile Vec3[] retiredPositions;

        private Entry(JsonObject json) {
            this.json = json;
        }

        JsonObject json() {
            return json;
        }

        SpawnCoords coords() {
            SpawnCoords parsed = coords;
            if (parsed == null) {
                boolean hasX = json.has("x"), hasY = json.has("y"), hasZ = json.has("z"), hasYaw = json.has("yaw");
                parsed = new SpawnCoords(hasX, hasX ? json.get("x").getAsDouble() : 0,
                        hasY, hasY ? json.get("y").getAsDouble() : 0,
                        hasZ, hasZ ? json.get("z").getAsDouble() : 0,
                        hasYaw, hasYaw ? json.get("yaw").getAsFloat() : 0);
                coords = parsed;
            }
            return parsed;
        }

        /** True within two blocks of a position this resident used to be saved at before its home moved. */
        boolean isRetiredPosition(Vec3 position) {
            if (!json.has("retired_positions")) return false;
            Vec3[] parsed = retiredPositions;
            if (parsed == null) {
                JsonArray positions = json.getAsJsonArray("retired_positions");
                parsed = new Vec3[positions.size()];
                for (int i = 0; i < parsed.length; i++) {
                    var old = positions.get(i).getAsJsonObject();
                    parsed[i] = new Vec3(old.get("x").getAsDouble(), old.get("y").getAsDouble(), old.get("z").getAsDouble());
                }
                retiredPositions = parsed;
            }
            for (Vec3 origin : parsed) {
                if (position.distanceToSqr(origin) <= 4) return true;
            }
            return false;
        }
    }
}
