package com.stardew.craft.server.performance.bench;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import net.minecraft.core.BlockPos;
import com.google.gson.JsonObject;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Benchmark-only measurement of what this mod costs a running server.
 *
 * <p>Tick time is measured exactly; attribution comes from JFR execution samples of the server
 * thread, charged to stardewcraft code when any frame on the stack belongs to the mod (including
 * mixin handlers merged into vanilla classes). World burden is sampled every {@link #COUNTER_PERIOD}
 * ticks: loaded/ticking chunks, chunk tickets by type, entities by type, ticking block entities and
 * packets sent to the observed players. Nothing here is registered unless a benchmark starts it.
 */
public final class ModCostProbe {
    private static final int COUNTER_PERIOD = 20;
    private static final String MOD_PACKAGE = "com.stardew.craft.";
    private static final String SELF_PACKAGE = "com.stardew.craft.server.performance.bench.";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final MinecraftServer server;
    private final String scenario;
    private final List<ServerPlayer> observed;
    private final Path outputDir;
    private final Consumer<ServerTickEvent.Pre> preListener = this::onTickStart;
    private final Consumer<ServerTickEvent.Post> postListener = this::onTickEnd;

    private Recording recording;
    private String serverThreadName;
    private long tickStart;
    private long tickCpuStart;
    private long[] tickNanos = new long[4096];
    /** Server-thread CPU time per tick: unlike wall time it barely moves when other processes load the machine. */
    private long[] tickCpuNanos = new long[4096];
    private static final java.lang.management.ThreadMXBean THREADS = java.lang.management.ManagementFactory.getThreadMXBean();
    private int ticks;
    private long counterSamples;
    private final Map<String, double[]> levelCounters = new LinkedHashMap<>();
    private final Map<String, long[]> entityTypes = new HashMap<>();
    private final Map<String, long[]> ticketTypes = new HashMap<>();
    private final Map<ServerPlayer, Integer> packetsAtStart = new HashMap<>();

    public ModCostProbe(MinecraftServer server, String scenario, List<ServerPlayer> observed, Path outputDir) {
        this.server = server;
        this.scenario = scenario;
        this.observed = List.copyOf(observed);
        this.outputDir = outputDir;
    }

    public void start() {
        serverThreadName = server.getRunningThread().getName();
        for (ServerPlayer player : observed) packetsAtStart.put(player, sentPackets(player));
        recording = new Recording();
        recording.setName("stardewcraft-bench-" + scenario);
        recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(1)).withStackTrace();
        recording.setToDisk(true);
        recording.start();
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Pre.class, preListener);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, postListener);
    }

    /** Stops sampling and writes {@code <scenario>.json}; returns the report. */
    public JsonObject stop() throws IOException {
        NeoForge.EVENT_BUS.unregister(preListener);
        NeoForge.EVENT_BUS.unregister(postListener);
        recording.stop();
        Files.createDirectories(outputDir);
        Path jfr = outputDir.resolve(scenario + ".jfr");
        recording.dump(jfr);
        recording.close();

        JsonObject report = new JsonObject();
        report.addProperty("scenario", scenario);
        report.addProperty("ticks", ticks);
        report.add("tick", tickSummary());
        report.add("attribution", attribute(jfr));
        report.add("burden", burden());
        Files.writeString(outputDir.resolve(scenario + ".json"), GSON.toJson(report));
        return report;
    }

    private void onTickStart(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
        tickCpuStart = THREADS.getCurrentThreadCpuTime();
    }

    private void onTickEnd(ServerTickEvent.Post event) {
        if (tickStart == 0L) return;
        if (ticks == tickNanos.length) {
            tickNanos = Arrays.copyOf(tickNanos, ticks * 2);
            tickCpuNanos = Arrays.copyOf(tickCpuNanos, ticks * 2);
        }
        tickCpuNanos[ticks] = THREADS.getCurrentThreadCpuTime() - tickCpuStart;
        tickNanos[ticks++] = System.nanoTime() - tickStart;
        tickStart = 0L;
        observeNpcPaths();
        if (ticks % COUNTER_PERIOD == 0) sampleCounters();
    }

    /** Path object identity per NPC; a new object means a new search (after the tick's timing). */
    private final Map<Entity, Object> lastNpcPath = new java.util.IdentityHashMap<>();
    private final Map<String, long[]> npcPathSearches = new HashMap<>();

    private void observeNpcPaths() {
        for (ServerLevel level : server.getAllLevels()) {
            if (!level.dimension().location().getNamespace().equals("stardewcraft")) continue;
            for (Entity entity : level.getAllEntities()) {
                if (!(entity instanceof com.stardew.craft.entity.npc.StardewNpcEntity npc)) continue;
                observeArrival(level, npc);
                observeRoute(level, npc);
                if (TRACE_STAGES) traceStage(npc);
                if (!com.stardew.craft.npc.runtime.NpcOffscreenLod.dormant(npc))
                    awakeTicks.computeIfAbsent(npc.getNpcId() + " " + awakeStage(npc), k -> new long[1])[0]++;
                var path = npc.getNavigation().getPath();
                Object previous = lastNpcPath.put(npc, path);
                if (path == null || path == previous) continue;
                var snapshot = com.stardew.craft.npc.runtime.NpcCentralMovementService.getDebugSnapshot(npc.getNpcId());
                String key = npc.getNpcId() + " | " + (snapshot == null ? "?" : snapshot.repathReason)
                        + " | reach=" + path.canReach() + " nodes=" + path.getNodeCount();
                npcPathSearches.computeIfAbsent(key, k -> new long[1])[0]++;
            }
        }
    }

    /**
     * Schedule timing of the current simulation, for comparing a lighter off-screen simulation against it: each time
     * an NPC's plan reaches "done" for a (location, point), and every NPC's position every 100 ticks. Ticks count from
     * the first measured tick; positions are rounded to 0.01 blocks.
     */
    private final Map<String, String> lastArrivalKey = new HashMap<>();
    /** STARDEWCRAFT_TRACE_NPC_STAGES=1: every change of an NPC's executor stage, repath reason, point or path. */
    private static final boolean TRACE_STAGES = "1".equals(System.getenv("STARDEWCRAFT_TRACE_NPC_STAGES"));
    private final Map<String, String> lastStageKey = new HashMap<>();
    private final Map<String, Object> lastTracedPath = new HashMap<>();
    private final JsonArray stageTrace = new JsonArray();

    private void traceStage(com.stardew.craft.entity.npc.StardewNpcEntity npc) {
        String id = npc.getNpcId();
        var snapshot = com.stardew.craft.npc.runtime.NpcCentralMovementService.getDebugSnapshot(id);
        if (snapshot == null) return;
        var path = npc.getNavigation().getPath();
        String key = snapshot.stage + "|" + snapshot.repathReason + "|" + snapshot.location + "/" + snapshot.pointId
                + "|" + snapshot.pathIndex + "/" + snapshot.pathSize;
        boolean newPath = path != null && path != lastTracedPath.get(id);
        if (key.equals(lastStageKey.get(id)) && !newPath && ticks % 20 != 0) return;
        if (key.equals(lastStageKey.get(id)) && !newPath && !"walk".equals(snapshot.stage) && !snapshot.stage.contains("walk")) return;
        lastStageKey.put(id, key);
        lastTracedPath.put(id, path);
        JsonObject o = new JsonObject();
        o.addProperty("npc", id);
        o.addProperty("tick", ticks);
        o.addProperty("state", key);
        o.addProperty("pos", round(npc.getX()) + "," + round(npc.getY()) + "," + round(npc.getZ()));
        if (snapshot.target != null) o.addProperty("stepTarget", round(snapshot.target.x) + "," + round(snapshot.target.y) + "," + round(snapshot.target.z));
        if (path != null) {
            o.addProperty("path", path.getNextNodeIndex() + "/" + path.getNodeCount() + (path.canReach() ? "" : " partial"));
            if (newPath) {
                StringBuilder nodes = new StringBuilder();
                for (int i = 0; i < path.getNodeCount(); i++) {
                    var n = path.getNode(i);
                    if (i > 0) nodes.append(' ');
                    nodes.append(n.x).append(',').append(n.y).append(',').append(n.z);
                }
                o.addProperty("nodes", nodes.toString());
            }
        }
        stageTrace.add(o);
    }
    /** Cells each NPC stood in, consecutive duplicates removed, and ticks its body overlapped a block. */
    private final Map<String, JsonArray> routeCells = new java.util.TreeMap<>();
    private final Map<String, long[]> lastRouteCell = new HashMap<>();
    private final Map<String, long[]> embeddedTicks = new java.util.TreeMap<>();

    private void observeRoute(ServerLevel level, com.stardew.craft.entity.npc.StardewNpcEntity npc) {
        String id = npc.getNpcId();
        BlockPos cell = npc.blockPosition();
        long[] last = lastRouteCell.get(id);
        long packed = cell.asLong();
        if (last == null || last[0] != packed) {
            lastRouteCell.put(id, new long[] {packed});
            routeCells.computeIfAbsent(id, k -> new JsonArray()).add(cell.getX() + "," + cell.getY() + "," + cell.getZ() + "@" + ticks);
        }
        if (!level.noBlockCollision(npc, npc.getBoundingBox().deflate(1.0E-3D))) {
            boolean dormant = com.stardew.craft.npc.runtime.NpcOffscreenLod.dormant(npc);
            embeddedTicks.computeIfAbsent(id + (dormant ? " dormant" : " awake"), k -> new long[1])[0]++;
        }
    }
    /** Ticks each NPC spent with full simulation (not off-screen dormant). */
    private final Map<String, long[]> awakeTicks = new java.util.TreeMap<>();
    private final JsonArray arrivals = new JsonArray();
    private final JsonArray positions = new JsonArray();

    private void observeArrival(ServerLevel level, com.stardew.craft.entity.npc.StardewNpcEntity npc) {
        String id = npc.getNpcId();
        var snapshot = com.stardew.craft.npc.runtime.NpcCentralMovementService.getDebugSnapshot(id);
        boolean done = snapshot != null && ("done".equals(snapshot.stage) || "done_nearest_reachable".equals(snapshot.stage));
        String key = done ? snapshot.location + "/" + snapshot.pointId : null;
        String previous = key == null ? lastArrivalKey.remove(id) : lastArrivalKey.put(id, key);
        observeWalk(npc, snapshot, done);
        if (key != null && !key.equals(previous)) {
            JsonObject a = new JsonObject();
            a.addProperty("npc", id);
            a.addProperty("tick", ticks);
            a.addProperty("at", key);
            a.addProperty("stage", snapshot.stage);
            a.addProperty("pos", round(npc.getX()) + "," + round(npc.getY()) + "," + round(npc.getZ()));
            arrivals.add(a);
        }
        if (ticks % 100 == 0) {
            JsonObject o = new JsonObject();
            o.addProperty("npc", id);
            o.addProperty("tick", ticks);
            o.addProperty("pos", round(npc.getX()) + "," + round(npc.getY()) + "," + round(npc.getZ()));
            positions.add(o);
        }
    }

    /**
     * One walk per NPC: from the tick its plan targets a new (location, point) until the plan is done. Records the
     * distance actually travelled (sum of per-tick horizontal steps) and the node length of every path it followed,
     * so a timeline estimate (length / speed) can be compared with the simulated duration.
     */
    private final Map<String, double[]> walks = new HashMap<>();
    private final Map<String, String> walkTargets = new HashMap<>();
    private final Map<String, Object> walkLastPath = new HashMap<>();
    private final JsonArray walkLog = new JsonArray();

    private void observeWalk(com.stardew.craft.entity.npc.StardewNpcEntity npc, Object snapshotObject, boolean done) {
        String id = npc.getNpcId();
        var snapshot = (com.stardew.craft.npc.runtime.NpcCentralMovementService.DebugSnapshot) snapshotObject;
        String target = snapshot == null ? null : snapshot.location + "/" + snapshot.pointId;
        double[] w = walks.get(id);
        if (!done && target != null && !target.equals(walkTargets.get(id))) {
            walkTargets.put(id, target);
            // start tick, last x, last z, travelled, path nodes total, path length total, searches, start x, start z
            w = new double[] {ticks, npc.getX(), npc.getZ(), 0, 0, 0, 0, npc.getX(), npc.getZ()};
            walks.put(id, w);
            walkLastPath.remove(id);
        }
        if (w == null) return;
        w[3] += Math.hypot(npc.getX() - w[1], npc.getZ() - w[2]);
        w[1] = npc.getX();
        w[2] = npc.getZ();
        var path = npc.getNavigation().getPath();
        if (path != null && path != walkLastPath.get(id)) {
            walkLastPath.put(id, path);
            w[6]++;
            w[4] += path.getNodeCount();
            double length = 0;
            for (int i = path.getNextNodeIndex() + 1; i < path.getNodeCount(); i++) {
                var a = path.getNode(i - 1);
                var b = path.getNode(i);
                length += Math.sqrt(a.distanceToSqr(b));
            }
            w[5] += length;
        }
        if (done && target != null && target.equals(walkTargets.get(id))) {
            JsonObject o = new JsonObject();
            o.addProperty("npc", id);
            o.addProperty("at", target);
            o.addProperty("startTick", (long) w[0]);
            o.addProperty("ticks", ticks - (long) w[0]);
            o.addProperty("travelled", Math.round(w[3] * 100) / 100.0);
            o.addProperty("straight", Math.round(Math.hypot(npc.getX() - w[7], npc.getZ() - w[8]) * 100) / 100.0);
            o.addProperty("pathLength", Math.round(w[5] * 100) / 100.0);
            o.addProperty("searches", (long) w[6]);
            o.addProperty("speed", npc.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
            walkLog.add(o);
            walks.remove(id);
        }
    }

    private static String awakeStage(com.stardew.craft.entity.npc.StardewNpcEntity npc) {
        var snapshot = com.stardew.craft.npc.runtime.NpcCentralMovementService.getDebugSnapshot(npc.getNpcId());
        return (snapshot == null ? "?" : snapshot.stage + "/" + snapshot.repathReason)
                + (npc.isNativeActivityMovementLocked() ? " activity_lock" : "")
                + (com.stardew.craft.npc.runtime.NpcExecutionCoordinator.autonomous(npc) ? "" : " owner=" + com.stardew.craft.npc.runtime.NpcExecutionCoordinator.owner(npc));
    }

    private static String round(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    private void sampleCounters() {
        counterSamples++;
        for (ServerPlayer player : observed) {
            if (player.connection != null
                    && player.connection.getConnection().channel() instanceof io.netty.channel.embedded.EmbeddedChannel embedded) {
                embedded.releaseOutbound();
            }
        }
        for (ServerLevel level : server.getAllLevels()) {
            String key = level.dimension().location().toString();
            double[] c = levelCounters.computeIfAbsent(key, k -> new double[10]);
            var chunks = level.getChunkSource();
            int entities = 0;
            boolean stardew = key.startsWith("stardewcraft:");
            for (Entity entity : level.getAllEntities()) {
                entities++;
                if (stardew) {
                    String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
                    entityTypes.computeIfAbsent(type, k -> new long[2])[0]++;
                }
            }
            int tickers = blockEntityTickers(level);
            if (stardew) countTickerTypes(level);
            int tickets = 0;
            var map = tickets(chunks.chunkMap.getDistanceManager());
            if (map != null) {
                for (var entry : map.values()) {
                    for (var ticket : entry) {
                        tickets++;
                        ticketTypes.computeIfAbsent(key + " " + ticket.getType(), k -> new long[1])[0]++;
                    }
                }
            }
            accumulate(c, 0, chunks.getLoadedChunksCount());
            accumulate(c, 2, chunks.chunkMap.getTickingGenerated());
            accumulate(c, 4, entities);
            accumulate(c, 6, tickers);
            accumulate(c, 8, tickets);
        }
    }

    private static void accumulate(double[] c, int index, double value) {
        c[index] += value;
        c[index + 1] = Math.max(c[index + 1], value);
    }

    private JsonObject tickSummary() {
        long[] sorted = Arrays.copyOf(tickNanos, ticks);
        Arrays.sort(sorted);
        JsonObject tick = new JsonObject();
        if (ticks == 0) return tick;
        double sum = 0;
        int over50 = 0, over100 = 0;
        for (long n : sorted) {
            sum += n;
            if (n > 50_000_000L) over50++;
            if (n > 100_000_000L) over100++;
        }
        tick.addProperty("meanMs", sum / ticks / 1e6);
        double cpu = 0;
        for (int i = 0; i < ticks; i++) cpu += tickCpuNanos[i];
        tick.addProperty("cpuMeanMs", cpu / ticks / 1e6);
        tick.addProperty("p50Ms", sorted[ticks / 2] / 1e6);
        tick.addProperty("p95Ms", sorted[(int) (ticks * 0.95)] / 1e6);
        tick.addProperty("p99Ms", sorted[(int) (ticks * 0.99)] / 1e6);
        tick.addProperty("maxMs", sorted[ticks - 1] / 1e6);
        tick.addProperty("over50ms", over50);
        tick.addProperty("over100ms", over100);
        return tick;
    }

    private JsonObject attribute(Path jfr) throws IOException {
        long serverSamples = 0, modSamples = 0, modSelfSamples = 0, truncatedWithoutMod = 0;
        Map<String, long[]> nearest = new HashMap<>();
        Map<String, long[]> entry = new HashMap<>();
        Map<String, long[]> packages = new HashMap<>();
        for (RecordedEvent event : RecordingFile.readAllEvents(jfr)) {
            if (!"jdk.ExecutionSample".equals(event.getEventType().getName())) continue;
            var thread = event.getThread("sampledThread");
            if (thread == null || !serverThreadName.equals(thread.getJavaName())) continue;
            var stack = event.getStackTrace();
            if (stack == null) continue;
            serverSamples++;
            List<RecordedFrame> frames = stack.getFrames();
            int first = -1, last = -1;
            for (int i = 0; i < frames.size(); i++) {
                if (isModFrame(frames.get(i))) {
                    if (first < 0) first = i;
                    last = i;
                }
            }
            if (first < 0) {
                if (stack.isTruncated()) truncatedWithoutMod++;
                continue;
            }
            modSamples++;
            if (first == 0) modSelfSamples++;
            String near = frameKey(frames.get(first));
            String root = frameKey(frames.get(last));
            nearest.computeIfAbsent(near, k -> new long[1])[0]++;
            entry.computeIfAbsent(root + (stack.isTruncated() ? " (truncated)" : ""), k -> new long[1])[0]++;
            packages.computeIfAbsent(packageKey(frames.get(last)), k -> new long[1])[0]++;
        }
        double meanTickMs = 0;
        for (int i = 0; i < ticks; i++) meanTickMs += tickNanos[i];
        meanTickMs = ticks == 0 ? 0 : meanTickMs / ticks / 1e6;
        double modShare = serverSamples == 0 ? 0 : (double) modSamples / serverSamples;

        JsonObject out = new JsonObject();
        out.addProperty("serverSamples", serverSamples);
        out.addProperty("modSamples", modSamples);
        out.addProperty("modSelfSamples", modSelfSamples);
        out.addProperty("truncatedWithoutModFrame", truncatedWithoutMod);
        out.addProperty("modShareOfServerThread", modShare);
        out.addProperty("modMsPerTickEstimate", meanTickMs * modShare);
        double cpuTickMs = 0;
        for (int i = 0; i < ticks; i++) cpuTickMs += tickCpuNanos[i];
        cpuTickMs = ticks == 0 ? 0 : cpuTickMs / ticks / 1e6;
        out.addProperty("modCpuMsPerTick", cpuTickMs * modShare);
        out.add("byPackage", top(packages, modSamples, 40));
        out.add("byEntryFrame", top(entry, modSamples, 60));
        out.add("byNearestFrame", top(nearest, modSamples, 60));
        return out;
    }

    private JsonObject burden() {
        JsonObject out = new JsonObject();
        long searches = 0;
        for (long[] c : npcPathSearches.values()) searches += c[0];
        out.addProperty("npcPathSearchesTotal", searches);
        if (com.stardew.craft.entity.npc.NpcNodeEvaluator.VERIFY_COLLISION_MEMO) {
            out.addProperty("npcCollisionMemoChecks", com.stardew.craft.entity.npc.NpcNodeEvaluator.COLLISION_MEMO_CHECKS.get());
            out.addProperty("npcCollisionMemoMismatches", com.stardew.craft.entity.npc.NpcNodeEvaluator.COLLISION_MEMO_MISMATCHES.get());
        }
        if (com.stardew.craft.server.performance.TickingChunkIndex.VERIFY) {
            out.addProperty("tickingChunkChecks", com.stardew.craft.server.performance.TickingChunkIndex.CHECKS.get());
            out.addProperty("tickingChunkMismatches", com.stardew.craft.server.performance.TickingChunkIndex.MISMATCHES.get());
            out.addProperty("saveCandidateChecks", com.stardew.craft.server.performance.TickingChunkIndex.SAVE_CHECKS.get());
            out.addProperty("saveCandidateMismatches", com.stardew.craft.server.performance.TickingChunkIndex.SAVE_MISMATCHES.get());
        }
        out.add("npcPathSearches", top(npcPathSearches, Math.max(1, searches), 40));
        double n = Math.max(1, counterSamples);
        JsonObject levels = new JsonObject();
        String[] names = {"loadedChunks", "tickingChunks", "entities", "blockEntityTickers", "chunkTickets"};
        levelCounters.forEach((key, c) -> {
            JsonObject level = new JsonObject();
            for (int i = 0; i < names.length; i++) {
                level.addProperty(names[i] + "Avg", c[i * 2] / n);
                level.addProperty(names[i] + "Max", c[i * 2 + 1]);
            }
            levels.add(key, level);
        });
        out.add("levels", levels);
        out.add("chunkCoverage", chunkCoverage());
        out.add("npcArrivals", arrivals);
        out.add("npcPositions", positions);
        out.add("npcWalks", walkLog);
        JsonObject awake = new JsonObject();
        awakeTicks.forEach((id, count) -> awake.addProperty(id, count[0]));
        out.add("npcAwakeTicks", awake);
        JsonObject routes = new JsonObject();
        routeCells.forEach(routes::add);
        out.add("npcRouteCells", routes);
        if (TRACE_STAGES) out.add("npcStageTrace", stageTrace);
        JsonObject embedded = new JsonObject();
        embeddedTicks.forEach((id, count) -> embedded.addProperty(id, count[0]));
        out.add("npcEmbeddedTicks", embedded);
        out.addProperty("offscreenBlockedNodes", com.stardew.craft.npc.runtime.NpcOffscreenLod.blockedNodes);
        {
            var rest = new JsonObject();
            rest.addProperty("enabled", com.stardew.craft.npc.runtime.NpcRestCollision.ENABLED);
            rest.addProperty("verify", com.stardew.craft.npc.runtime.NpcRestCollision.VERIFY);
            rest.addProperty("hits", com.stardew.craft.npc.runtime.NpcRestCollision.HITS.get());
            rest.addProperty("misses", com.stardew.craft.npc.runtime.NpcRestCollision.MISSES.get());
            rest.addProperty("mismatches", com.stardew.craft.npc.runtime.NpcRestCollision.MISMATCHES.get());
            rest.addProperty("supportSkips", com.stardew.craft.npc.runtime.NpcRestCollision.SUPPORT_SKIPS.get());
            rest.addProperty("supportMismatches", com.stardew.craft.npc.runtime.NpcRestCollision.SUPPORT_MISMATCHES.get());
            var reasons = new JsonObject();
            com.stardew.craft.npc.runtime.NpcRestCollision.MISS_REASONS.forEach((k, v) -> reasons.addProperty(k, v.get()));
            rest.add("missReasons", reasons);
            out.add("npcRestCollision", rest);
        }
        out.addProperty("offscreenWakesAtAnchor", com.stardew.craft.npc.runtime.NpcOffscreenLod.wakesAtAnchor);
        JsonArray players = new JsonArray();
        for (ServerPlayer player : observed)
            players.add(player.level().dimension().location() + " " + round(player.getX()) + "," + round(player.getY()) + "," + round(player.getZ()));
        out.add("players", players);
        out.add("stardewEntityTypesAvg", topAverage(entityTypes, n, 40));
        out.add("stardewBlockEntityTickerTypesAvg", topAverage(tickerTypes, n, 40));
        out.add("ticketTypesAvg", topAverage(ticketTypes, n, 40));
        JsonObject packets = new JsonObject();
        for (ServerPlayer player : observed) {
            Integer before = packetsAtStart.get(player);
            int after = sentPackets(player);
            if (before != null && before >= 0 && after >= 0 && ticks > 0) {
                packets.addProperty(player.getGameProfile().getName(), (after - before) / (double) ticks);
            }
        }
        out.add("packetsSentPerTick", packets);
        return out;
    }

    private static JsonArray top(Map<String, long[]> counts, long total, int limit) {
        List<Map.Entry<String, long[]>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]));
        JsonArray array = new JsonArray();
        for (int i = 0; i < Math.min(limit, list.size()); i++) {
            JsonObject row = new JsonObject();
            row.addProperty("key", list.get(i).getKey());
            row.addProperty("samples", list.get(i).getValue()[0]);
            row.addProperty("shareOfMod", total == 0 ? 0 : list.get(i).getValue()[0] / (double) total);
            array.add(row);
        }
        return array;
    }

    private static JsonArray topAverage(Map<String, long[]> counts, double samples, int limit) {
        List<Map.Entry<String, long[]>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]));
        JsonArray array = new JsonArray();
        for (int i = 0; i < Math.min(limit, list.size()); i++) {
            JsonObject row = new JsonObject();
            row.addProperty("key", list.get(i).getKey());
            row.addProperty("avg", list.get(i).getValue()[0] / samples);
            array.add(row);
        }
        return array;
    }

    private static boolean isModFrame(RecordedFrame frame) {
        var method = frame.getMethod();
        if (method == null) return false;
        String type = method.getType().getName();
        if (type.startsWith(SELF_PACKAGE)) return false;
        return type.startsWith(MOD_PACKAGE) || method.getName().contains("stardewcraft$");
    }

    private static String frameKey(RecordedFrame frame) {
        var method = frame.getMethod();
        String type = method.getType().getName();
        if (type.startsWith(MOD_PACKAGE)) type = type.substring(MOD_PACKAGE.length());
        return type + "." + method.getName();
    }

    private static String packageKey(RecordedFrame frame) {
        var method = frame.getMethod();
        String type = method.getType().getName();
        if (!type.startsWith(MOD_PACKAGE)) return "mixin@" + type.substring(type.lastIndexOf('.') + 1);
        String rest = type.substring(MOD_PACKAGE.length());
        int dot = rest.indexOf('.');
        String pkg = dot < 0 ? "(root)" : rest.substring(0, dot);
        if (pkg.equals("client") || pkg.equals("api")) {
            int next = rest.indexOf('.', dot + 1);
            if (next > 0) pkg = rest.substring(0, next);
        }
        return pkg;
    }

    private static Field ticketsField;
    private static Field tickersField;
    private static Field sentPacketsField;

    @SuppressWarnings("unchecked")
    private static Map<Long, ? extends Iterable<net.minecraft.server.level.Ticket<?>>> tickets(Object distanceManager) {
        try {
            if (ticketsField == null) {
                ticketsField = net.minecraft.server.level.DistanceManager.class.getDeclaredField("tickets");
                ticketsField.setAccessible(true);
            }
            return (Map<Long, ? extends Iterable<net.minecraft.server.level.Ticket<?>>>) ticketsField.get(distanceManager);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /**
     * Holders each ticket reaches (level up to ChunkLevel.MAX_LEVEL) and block-ticking chunks (level up to 32),
     * with and without the NPC navigation tickets, at the end of the measurement. "predicted" should equal the
     * holder count; the difference to "withoutNpc" is what NPC chunk forcing adds to per-chunk tick work.
     */
    private JsonObject chunkCoverage() {
        JsonObject out = new JsonObject();
        for (ServerLevel level : server.getAllLevels()) {
            var map = tickets(level.getChunkSource().chunkMap.getDistanceManager());
            if (map == null || map.isEmpty()) continue;
            var all = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            var allTicking = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            var other = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            var otherTicking = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            int npcTickets = 0;
            for (var entry : map.entrySet()) {
                int x = net.minecraft.world.level.ChunkPos.getX(entry.getKey());
                int z = net.minecraft.world.level.ChunkPos.getZ(entry.getKey());
                for (var ticket : entry.getValue()) {
                    boolean npc = npcNavigationTicket(ticket);
                    if (npc) npcTickets++;
                    int loaded = net.minecraft.server.level.ChunkLevel.MAX_LEVEL - ticket.getTicketLevel();
                    int ticking = 32 - ticket.getTicketLevel();
                    cover(all, x, z, loaded);
                    cover(allTicking, x, z, ticking);
                    if (!npc) {
                        cover(other, x, z, loaded);
                        cover(otherTicking, x, z, ticking);
                    }
                }
            }
            JsonObject o = new JsonObject();
            o.addProperty("holders", level.getChunkSource().getLoadedChunksCount());
            o.addProperty("predicted", all.size());
            o.addProperty("withoutNpc", other.size());
            o.addProperty("ticking", level.getChunkSource().chunkMap.getTickingGenerated());
            o.addProperty("tickingPredicted", allTicking.size());
            o.addProperty("tickingWithoutNpc", otherTicking.size());
            o.addProperty("npcTickets", npcTickets);
            out.add(level.dimension().location().toString(), o);
        }
        return out;
    }

    private static void cover(it.unimi.dsi.fastutil.longs.LongOpenHashSet set, int x, int z, int radius) {
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++) set.add(net.minecraft.world.level.ChunkPos.asLong(x + dx, z + dz));
    }

    private static Field ticketKeyField;

    private static boolean npcNavigationTicket(net.minecraft.server.level.Ticket<?> ticket) {
        try {
            if (ticketKeyField == null) {
                ticketKeyField = net.minecraft.server.level.Ticket.class.getDeclaredField("key");
                ticketKeyField.setAccessible(true);
            }
            Object key = ticketKeyField.get(ticket);
            if (key == null) return false;
            Field id = key.getClass().getDeclaredField("id");
            id.setAccessible(true);
            return String.valueOf(id.get(key)).equals("stardewcraft:npc_navigation");
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private final Map<String, long[]> tickerTypes = new HashMap<>();

    private void countTickerTypes(Level level) {
        try {
            if (tickersField == null) blockEntityTickers(level);
            for (Object ticker : (List<?>) tickersField.get(level)) {
                var ticking = (net.minecraft.world.level.block.entity.TickingBlockEntity) ticker;
                tickerTypes.computeIfAbsent(ticking.getType(), k -> new long[2])[0]++;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static int blockEntityTickers(Level level) {
        try {
            if (tickersField == null) {
                tickersField = Level.class.getDeclaredField("blockEntityTickers");
                tickersField.setAccessible(true);
            }
            return ((List<?>) tickersField.get(level)).size();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    private static int sentPackets(ServerPlayer player) {
        try {
            if (player.connection == null) return -1;
            if (sentPacketsField == null) {
                sentPacketsField = Connection.class.getDeclaredField("sentPackets");
                sentPacketsField.setAccessible(true);
            }
            return sentPacketsField.getInt(player.connection.getConnection());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }
}
