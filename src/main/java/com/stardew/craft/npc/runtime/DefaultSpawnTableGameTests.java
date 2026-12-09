package com.stardew.craft.npc.runtime;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.npc.data.NpcDataRegistry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Refactor guard (docs/refactor-roadmap-2026-12.md, step 1c). The helpers prefixed {@code old} are verbatim copies
 * of the JSON-walking code NpcSpawnManager used before {@link DefaultSpawnTable}; answers must stay identical,
 * including the same JSON object instances and the same failures on malformed documents.
 */
@GameTestHolder("stardewcraft_npc_runtime")
@PrefixGameTestTemplate(false)
public final class DefaultSpawnTableGameTests {
    private DefaultSpawnTableGameTests() {
    }

    private static JsonObject oldResolveSpawnPos(JsonObject spawns, String canonicalNpcId, String rawNpcId) {
        if (spawns == null) {
            return null;
        }
        if (spawns.has(canonicalNpcId) && spawns.get(canonicalNpcId).isJsonObject()) {
            return spawns.getAsJsonObject(canonicalNpcId);
        }
        if (rawNpcId != null && spawns.has(rawNpcId) && spawns.get(rawNpcId).isJsonObject()) {
            return spawns.getAsJsonObject(rawNpcId);
        }
        return null;
    }

    /** The spawn tick's guard around the "spawns" member. */
    private static JsonObject oldTickSpawns(JsonObject spawnRoot) {
        if (spawnRoot != null && spawnRoot.has("spawns") && spawnRoot.get("spawns").isJsonObject()) {
            return spawnRoot.getAsJsonObject("spawns");
        }
        return null;
    }

    /** Every other call site: {@code defaults == null ? null : resolveSpawnPos(defaults.getAsJsonObject("spawns"), id, id)}. */
    private static JsonObject oldStrict(JsonObject defaults, String id) {
        return defaults == null ? null : oldResolveSpawnPos(defaults.getAsJsonObject("spawns"), id, id);
    }

    private static DefaultSpawnTable.SpawnCoords oldParseSpawnCoords(JsonObject pos) {
        boolean hasX = pos.has("x"), hasY = pos.has("y"), hasZ = pos.has("z"), hasYaw = pos.has("yaw");
        return new DefaultSpawnTable.SpawnCoords(hasX, hasX ? pos.get("x").getAsDouble() : 0, hasY, hasY ? pos.get("y").getAsDouble() : 0,
                hasZ, hasZ ? pos.get("z").getAsDouble() : 0, hasYaw, hasYaw ? pos.get("yaw").getAsFloat() : 0);
    }

    private static boolean oldIsRetiredSpawnPosition(JsonObject spawn, Vec3 position) {
        if (spawn == null || !spawn.has("retired_positions")) return false;
        var positions = spawn.getAsJsonArray("retired_positions");
        for (int i = 0; i < positions.size(); i++) {
            var old = positions.get(i).getAsJsonObject();
            Vec3 origin = new Vec3(old.get("x").getAsDouble(), old.get("y").getAsDouble(), old.get("z").getAsDouble());
            if (position.distanceToSqr(origin) <= 4) return true;
        }
        return false;
    }

    private static String strictOutcome(JsonObject root, String id, boolean useOld) {
        try {
            JsonObject found = useOld ? oldStrict(root, id) : DefaultSpawnTable.json(DefaultSpawnTable.of(root).strict(id));
            return found == null ? "null" : "found:" + System.identityHashCode(found);
        } catch (ClassCastException e) {
            return "ClassCastException";
        }
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void defaultSpawnTableAnswersLikeTheJsonWalk(GameTestHelper helper) {
        JsonObject root = NpcDataRegistry.events().get(DefaultSpawnTable.EVENT_ID);
        helper.assertTrue(root != null, "Shipped default_spawns is missing");
        DefaultSpawnTable table = DefaultSpawnTable.current();
        helper.assertTrue(table == DefaultSpawnTable.current(), "Unchanged data rebuilt the table");
        JsonObject tickSpawns = oldTickSpawns(root);
        helper.assertTrue(tickSpawns != null && tickSpawns.size() >= 40, "Shipped spawns shrank; the comparison would prove little");

        Set<String> ids = new LinkedHashSet<>(tickSpawns.keySet());
        ids.addAll(NpcDataRegistry.capabilities().keySet());
        ids.addAll(List.of("", "nobody", "dwarf"));
        List<String> raws = new ArrayList<>();
        raws.add(null);
        int compared = 0;
        int retiredChecks = 0;
        for (String id : ids) {
            for (String raw : java.util.Arrays.asList(null, id, id.toUpperCase(Locale.ROOT), " " + id)) {
                helper.assertTrue(oldResolveSpawnPos(tickSpawns, id, raw) == DefaultSpawnTable.json(table.lenient(id, raw)),
                        "lenient lookup changed for " + id + " / " + raw);
            }
            helper.assertTrue(oldStrict(root, id) == DefaultSpawnTable.json(table.strict(id)), "strict lookup changed for " + id);
            DefaultSpawnTable.Entry entry = table.strict(id);
            if (entry == null) continue;
            compared++;
            helper.assertTrue(Objects.equals(oldParseSpawnCoords(entry.json()), entry.coords()), "coords changed for " + id);
            helper.assertTrue(entry.coords() == entry.coords(), "coords were parsed twice for " + id);
            if (entry.json().has("retired_positions")) {
                for (var element : entry.json().getAsJsonArray("retired_positions")) {
                    var o = element.getAsJsonObject();
                    Vec3 origin = new Vec3(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble());
                    for (double dx : new double[]{0, 1.99, 2.0, 2.01, -3}) {
                        Vec3 probe = origin.add(dx, 0, 0);
                        helper.assertTrue(oldIsRetiredSpawnPosition(entry.json(), probe) == entry.isRetiredPosition(probe),
                                "retired check changed for " + id + " at " + probe);
                        retiredChecks++;
                    }
                }
            }
        }
        helper.assertTrue(compared >= 40 && retiredChecks > 0, "Too few entries compared: " + compared + "/" + retiredChecks);
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void malformedDefaultSpawnsFailWhereTheyAlwaysFailed(GameTestHelper helper) {
        List<JsonObject> documents = new ArrayList<>();
        documents.add(null);
        for (String json : List.of("{}", "{\"spawns\":[]}", "{\"spawns\":1}", "{\"spawns\":{}}",
                "{\"spawns\":{\"a\":1,\"b\":{\"x\":1},\"c\":[],\"d\":{\"x\":1,\"y\":2,\"z\":3,\"yaw\":90}}}")) {
            documents.add(JsonParser.parseString(json).getAsJsonObject());
        }
        for (JsonObject root : documents) {
            DefaultSpawnTable table = DefaultSpawnTable.of(root);
            JsonObject tickSpawns = oldTickSpawns(root);
            for (String id : List.of("a", "b", "c", "d", "missing")) {
                helper.assertTrue(oldResolveSpawnPos(tickSpawns, id, id) == DefaultSpawnTable.json(table.lenient(id, id)),
                        "lenient changed for " + root + " / " + id);
                String before = strictOutcome(root, id, true);
                String after = strictOutcome(root, id, false);
                helper.assertTrue(before.equals(after) || (before.startsWith("found:") && after.startsWith("found:")),
                        "strict outcome changed for " + root + " / " + id + ": " + before + " -> " + after);
                var entry = before.startsWith("found:") ? table.strict(id) : null;
                if (entry != null) {
                    helper.assertTrue(Objects.equals(oldParseSpawnCoords(entry.json()), entry.coords()), "coords changed for " + id);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void defaultSpawnTableFollowsReplacedEventData(GameTestHelper helper) {
        var events = NpcDataRegistry.events();
        try {
            JsonObject changed = events.get(DefaultSpawnTable.EVENT_ID).deepCopy();
            changed.getAsJsonObject("spawns").add("refactor_probe", JsonParser.parseString("{\"x\":1,\"y\":2,\"z\":3}"));
            var replacement = new LinkedHashMap<>(events);
            replacement.put(DefaultSpawnTable.EVENT_ID, changed);
            NpcDataRegistry.replaceEvents(replacement);
            helper.assertTrue(DefaultSpawnTable.current().strict("refactor_probe") != null, "Replaced data was not indexed");
        } finally {
            NpcDataRegistry.replaceEvents(events);
        }
        helper.assertTrue(DefaultSpawnTable.current().strict("refactor_probe") == null, "Restored data kept the probe entry");
        helper.succeed();
    }
}
