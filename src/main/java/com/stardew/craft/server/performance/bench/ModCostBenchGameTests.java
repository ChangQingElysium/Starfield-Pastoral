package com.stardew.craft.server.performance.bench;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

import java.nio.file.Path;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Reproducible server-cost benchmarks. One server launch measures exactly one scenario on a fresh
 * world, selected through {@code stardewcraft_selected_tests}: run {@code tools/perf/run_bench.sh}.
 * Results go to {@code -Dstardewcraft.perfBenchOut} (default {@code <gameDir>/perf-bench}).
 */
@GameTestHolder("stardewcraft_perf_bench")
@PrefixGameTestTemplate(false)
public final class ModCostBenchGameTests {
    /** Same as vanilla's dedicated-server defaults; GameTestServer otherwise uses the minimum. */
    private static final int VIEW_DISTANCE = 10;
    private static final int SIMULATION_DISTANCE = 10;
    private static final int WARMUP_TICKS = 600;
    /** STARDEWCRAFT_BENCH_MEASURE_TICKS lengthens the window, e.g. to log more schedule walks. */
    private static final int MEASURE_TICKS = Integer.getInteger("stardewcraft.benchMeasureTicks",
            Integer.parseInt(System.getenv().getOrDefault("STARDEWCRAFT_BENCH_MEASURE_TICKS", "1200")));
    private static final int TIMEOUT = 40000;
    private static final double TOWN_X = 25.5, TOWN_Z = -40.5;

    private ModCostBenchGameTests() {}

    /**
     * The benchmarks log a real player in, move the shared valley clock and open festivals, which would leak into
     * every later test of a full run. The template namespace still enables them there, so they only run when
     * selected by name (tools/perf/run_bench.sh sets STARDEWCRAFT_GAMETEST_CASES on a fresh world).
     */
    private static boolean skipOutsideBench(GameTestHelper h) {
        String cases = System.getenv().getOrDefault("STARDEWCRAFT_GAMETEST_CASES", "");
        if (cases.contains(ModCostBenchGameTests.class.getName() + "#")) return false;
        h.succeed();
        return true;
    }

    /** One player outside every Stardew dimension: the mod should cost nothing here. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void idle(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        measure(h, "idle", player);
    }

    /** Control: idle plus 40 vanilla pigs beside the player, to price vanilla's own per-mob update. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void vanillapigs(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        spawnControlMobs(h, net.minecraft.world.entity.EntityType.PIG);
        measure(h, "vanillapigs", player);
    }

    /** Control: idle plus 40 vanilla villagers beside the player. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void vanillavillagers(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        spawnControlMobs(h, net.minecraft.world.entity.EntityType.VILLAGER);
        measure(h, "vanillavillagers", player);
    }

    private static void spawnControlMobs(GameTestHelper h, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type) {
        for (int i = 0; i < CONTROL_MOBS; i++) {
            var mob = h.spawnWithNoFreeWill(type, new net.minecraft.world.phys.Vec3(1.5 + (i % 8), 2, 1.5 + (i / 8)));
            mob.setNoAi(false);
            mob.setPersistenceRequired();
        }
    }

    private static final int CONTROL_MOBS = 40;

    /** An ordinary spring weekday morning with one player standing in the town square. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void town(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        ServerLevel valley = valley(h);
        StardewTimeManager time = StardewTimeManager.get();
        time.setCurrentSeason(0);
        time.setCurrentDay(3);
        time.setCurrentTime(900);
        moveTo(player, valley, TOWN_X, TOWN_Z);
        measure(h, "town", player);
    }

    /** The same weekday morning with the player on their own farm, where most villagers are out of sight. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void farm(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        ServerLevel valley = valley(h);
        StardewTimeManager time = StardewTimeManager.get();
        time.setCurrentSeason(0);
        time.setCurrentDay(3);
        time.setCurrentTime(900);
        var registry = com.stardew.craft.farm.FarmInstanceRegistry.get();
        var farm = registry.hasFarm(player.getUUID()) ? registry.getFarm(player.getUUID())
                : registry.createFarm(player.getUUID(), "Bench", "Bench", com.stardew.craft.farm.FarmType.STANDARD);
        var spawn = farm.getSpawnPoint();
        valley.getChunk(spawn.getX() >> 4, spawn.getZ() >> 4);
        player.teleportTo(valley, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0F, 0F);
        measure(h, "farm", player);
    }

    /** The farm scenario plus a 16 x 16 field of kegs beside the player, half of them brewing. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void machines(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        ServerLevel valley = valley(h);
        StardewTimeManager time = StardewTimeManager.get();
        time.setCurrentSeason(0);
        time.setCurrentDay(3);
        time.setCurrentTime(900);
        var registry = com.stardew.craft.farm.FarmInstanceRegistry.get();
        var farm = registry.hasFarm(player.getUUID()) ? registry.getFarm(player.getUUID())
                : registry.createFarm(player.getUUID(), "Bench", "Bench", com.stardew.craft.farm.FarmType.STANDARD);
        var spawn = farm.getSpawnPoint();
        for (int dx = -2; dx <= 4; dx++) for (int dz = -2; dz <= 4; dz++) valley.getChunk((spawn.getX() >> 4) + dx, (spawn.getZ() >> 4) + dz);
        player.teleportTo(valley, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0F, 0F);
        int placed = 0;
        var keg = com.stardew.craft.block.ModBlocks.KEG.get().defaultBlockState();
        for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) {
            var pos = new net.minecraft.core.BlockPos(spawn.getX() + 4 + i * 2, spawn.getY() + 6, spawn.getZ() + 4 + j * 2);
            valley.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            valley.setBlock(pos, keg, 3);
            if ((i + j) % 2 == 0 && valley.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.KegBlockEntity be)
                be.insertAutomation(new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.HOPS.get()), false);
            placed++;
        }
        com.stardew.craft.StardewCraft.LOGGER.info("STARDEW_BENCH machines placed {}", placed);
        measure(h, "machines", player);
    }

    /** The Egg Festival after its venue has been laid out, with the player inside it. */
    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = TIMEOUT)
    public static void festival(GameTestHelper h) {
        if (skipOutsideBench(h)) return;
        ServerPlayer player = prepare(h);
        ServerLevel valley = valley(h);
        StardewTimeManager time = StardewTimeManager.get();
        time.setCurrentSeason(0);
        time.setCurrentDay(13);
        time.setCurrentTime(900);
        moveTo(player, valley, TOWN_X, TOWN_Z);
        FestivalService.onNewDay(valley);
        FestivalService.onTimeChanged(valley.getServer());
        String id = FestivalService.getActiveFestivalToday().orElseThrow().id();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(FestivalService.isActiveFestivalEntryOpen(valley, id),
                        "Egg Festival venue is not ready"))
                .thenExecute(() -> h.assertTrue(FestivalService.openActiveFestival(player, id).isPresent(),
                        "Player could not join the Egg Festival"))
                .thenExecute(() -> measureNow(h, "festival", player))
                .thenIdle(WARMUP_TICKS + MEASURE_TICKS + 20)
                .thenSucceed();
    }

    /**
     * Vanilla's mock player, but its connection behaves like a negotiated NeoForge client that
     * accepts every stardewcraft payload, so login and gameplay sync run as for a real player.
     */
    private static ServerPlayer prepare(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.getPlayerList().setViewDistance(VIEW_DISTANCE);
        server.getPlayerList().setSimulationDistance(SIMULATION_DISTANCE);
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "bench-player"), false);
        var player = new ServerPlayer(server, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        channel.attr(ChannelAttributes.CONNECTION_TYPE).set(ConnectionType.NEOFORGE);
        channel.attr(ChannelAttributes.ADHOC_CHANNELS).set(new AbstractSet<>() {
            @Override
            public boolean contains(Object id) {
                return id instanceof ResourceLocation location && location.getNamespace().startsWith("stardewcraft");
            }

            @Override
            public boolean add(ResourceLocation id) {
                return false;
            }

            @Override
            public Iterator<ResourceLocation> iterator() {
                return Collections.emptyIterator();
            }

            @Override
            public int size() {
                return 0;
            }
        });
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private static ServerLevel valley(GameTestHelper h) {
        ServerLevel valley = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley == null) throw new IllegalStateException("Stardew Valley dimension is missing");
        return valley;
    }

    private static void moveTo(ServerPlayer player, ServerLevel level, double x, double z) {
        level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        player.teleportTo(level, x, y, z, 0F, 0F);
    }

    private static void measure(GameTestHelper h, String scenario, ServerPlayer player) {
        h.startSequence()
                .thenExecute(() -> measureNow(h, scenario, player))
                .thenIdle(WARMUP_TICKS + MEASURE_TICKS + 20)
                .thenSucceed();
    }

    /** Warm up, then record exactly {@link #MEASURE_TICKS} ticks. */
    private static void measureNow(GameTestHelper h, String scenario, ServerPlayer player) {
        var server = h.getLevel().getServer();
        String configured = System.getProperty("stardewcraft.perfBenchOut", "");
        Path out = configured.isBlank() ? server.getServerDirectory().resolve("perf-bench") : Path.of(configured);
        ModCostProbe probe = new ModCostProbe(server, scenario, List.of(player), out);
        h.runAfterDelay(WARMUP_TICKS, probe::start);
        h.runAfterDelay(WARMUP_TICKS + MEASURE_TICKS, () -> {
            try {
                var report = probe.stop();
                com.stardew.craft.npc.data.NpcDataIntegrity.assertIntact();
                System.out.println("[STARDEW_BENCH] " + scenario + " " + report.get("tick") + " "
                        + report.getAsJsonObject("attribution").get("modMsPerTickEstimate"));
            } catch (Exception e) {
                throw new RuntimeException("Benchmark report failed", e);
            }
        });
    }
}
