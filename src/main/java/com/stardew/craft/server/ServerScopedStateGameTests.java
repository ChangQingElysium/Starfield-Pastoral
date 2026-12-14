package com.stardew.craft.server;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server-scoped collections must be empty after a server stop, so the next save opened in the same JVM starts clean.
 * The shared registry is never cleared here: other GameTests run on the same server at the same time.
 */
@GameTestHolder("stardewcraft_npc_runtime")
@PrefixGameTestTemplate(false)
public final class ServerScopedStateGameTests {
    /** Every NPC runtime collection moved onto the server-scoped reset in phase 3a. */
    private static final List<String> NPC_RUNTIME_STATE = List.of(
            "BeachOffer.offers", "EastBeachBridge.nearbyViews", "EastBeachBridge.construction",
            "FarmCancellationService.PENDING", "FarmerProposalService.pending", "MarriageRegister.questions",
            "NpcAuthoredWalks.AUTHORED_PLANS", "NpcAuthoredWalks.AUTHORED_DEBUG_SNAPSHOTS",
            "NpcAuthoredWalks.AUTHORED_SIGNATURES", "NpcCentralMovementService.ACTIVE_PLANS",
            "NpcCentralMovementService.LAST_NODE_SIGNATURE", "NpcCentralMovementService.DEBUG_SNAPSHOTS",
            "NpcCentralMovementService.PLAN_SIGNATURES", "NpcChunkForceManager.LEVELS",
            "NpcExecutionCoordinator.SERVERS", "NpcInteractionService.ACTIVE_DIALOGUE_NPC_BY_PLAYER",
            "NpcInteractionService.ACTIVE_DIALOGUE_LOCK_COUNTS", "NpcInteractionService.DIALOGUE_BINDINGS",
            "NpcNavigationBudget.SERVERS", "NpcOffscreenLod.DORMANT", "NpcOffscreenLod.WATCHED",
            "NpcOffscreenLod.PLANNED", "NpcOffscreenLod.VIEWERS", "NpcQuestionAuthority.PENDING",
            "NpcRoutePlanner.UNKNOWN_LOCATION_LOGGED", "NpcRoutePlanner.MISSING_CONFIG_POINT_LOGGED",
            "NpcRoutePlanner.HARD_ENDPOINT_WARNED", "NpcRuntimeManager.SNAPSHOTS", "NpcScheduleAuditService.RUNS",
            "NpcScheduleRuntimeService.LAST_KEY_TRACE", "NpcScheduleRuntimeService.MAIL_POLICY_LOGGED",
            "NpcScheduleRuntimeService.UNKNOWN_CONDITION_LOGGED", "NpcScheduleRuntimeService.CURSORS",
            "NpcSpawnManager.FORCE_SPAWN_IDS", "NpcSpawnManager.SUPPRESSED_SPAWN_IDS",
            "NpcSpawnManager.TRACKED_NPC_UUIDS", "NpcSpawnManager.TRACKED_MISS_COUNTS",
            "NpcSpawnManager.LAST_SPAWN_GAME_TIME", "NpcSpawnManager.FESTIVAL_SPAWN_TARGETS",
            "NpcSpawnManager.ENTITY_SCAN_CACHES", "NpcTravelStatus.BLOCKED", "OldMariner.visits");

    /** Festival state moved onto the server-scoped reset in phases 3b and 3c, as package-qualified owners. */
    private static final List<String> FESTIVAL_STATE = List.of(
            "festival.LuauFestivalService.session", "festival.MoonlightJelliesFestivalService.session",
            "festival.FestivalOfIceService.session", "festival.FlowerDanceService.session",
            "festival.FestivalService.debugFestivals", "festival.FairFestivalService.actorRuntime",
            "festival.SpiritEveFestivalService.actorRuntime", "festival.EggFestivalNpcService.actorRuntime",
            "festival.FlowerDanceNpcService.actorRuntime", "festival.WinterStarNpcService.actorRuntime",
            "festival.FestivalOfIceNpcService.actorRuntime",
            "festival.ActiveFestivalConfirmState.pendingByPlayer", "festival.ActiveFestivalConfirmState.votes",
            "festival.EggFestivalService.DEBUG_PRIZE_CLAIMS", "festival.EggFestivalService.LAST_OUTSIDE",
            "festival.EggFestivalService.LAST_INSIDE", "festival.EggFestivalService.DEBUG_RETURN_POSES",
            "festival.EggFestivalService.pendingEggSpots", "festival.FairFestivalService.LAST_OUTSIDE_ENTRY",
            "festival.FairFestivalService.LAST_INSIDE_ENTRY", "festival.FairFestivalService.judgingQuestions",
            "festival.FestivalMapOverlayManager.MISSING_RECOVERY_WARNINGS",
            "festival.FestivalOfIceService.LEWIS_DIALOGUE_SEEN", "festival.FestivalOfIceService.DEBUG_PRIZE_CLAIMS",
            "festival.FestivalOfIceService.LAST_OUTSIDE_ENTRY", "festival.FestivalOfIceService.LAST_INSIDE_ENTRY",
            "festival.FlowerDanceService.LAST_OUTSIDE_ENTRY", "festival.FlowerDanceService.LAST_INSIDE_ENTRY",
            "festival.FlowerDanceService.pendingAsks", "festival.FlowerDanceService.PENDING_PLAYER_INVITES",
            "festival.LuauFestivalService.LAST_OUTSIDE_ENTRY", "festival.LuauFestivalService.LAST_INSIDE_ENTRY",
            "festival.LuauFestivalService.offers", "festival.LuauFestivalService.debugTasted",
            "festival.MoonlightJelliesFestivalService.LAST_OUTSIDE_ENTRY",
            "festival.MoonlightJelliesFestivalService.LAST_INSIDE_ENTRY",
            "festival.MoonlightJelliesFestivalService.JELLY_ENTITIES",
            "festival.SpiritEveFestivalService.LAST_OUTSIDE_ENTRY",
            "festival.SpiritEveFestivalService.LAST_INSIDE_ENTRY", "festival.WinterStarExchange.DEBUG",
            "festival.WinterStarFestivalService.LAST_OUTSIDE_ENTRY",
            "festival.WinterStarFestivalService.LAST_INSIDE_ENTRY",
            "festival.WinterStarFestivalService.RETURN_GIFT_CUTSCENES",
            "festival.WinterStarFestivalService.RESUME_ON_LOGIN", "festival.fair.FairFishingGameService.ACTIVE_GAMES",
            "festival.fair.FairSlingshotGameService.games", "festival.desert.DesertFestivalCactusGift.REVEALS",
            "festival.desert.DesertFestivalMakeoverService.PLAYERS_INSIDE",
            "festival.desert.DesertFestivalService.CURRENCY_HUD_PLAYERS",
            "festival.desert.DesertFestivalCookService.SERVINGS");

    /** Per-server state of the remaining server packages moved onto the reset in phase 3d. */
    private static final List<String> OTHER_STATE = List.of(
            "farm.FarmInstanceInitializer.PREPARING_FARMS", "farm.LegacyFarmSoilMigration.PENDING",
            "sewer.KrobusUnsealEffectService.PENDING", "casino.CasinoService.SESSIONS",
            "network.payload.HudHintPayload.LAST_SENT", "shop.BlacksmithService.OPEN_UPGRADES",
            "shop.GeodeLootService.pendingTreasure", "shop.GilService.TALKED_THIS_VISIT",
            "shop.GilService.AFTER_DIALOGUE", "shop.GilService.CLAIMING", "shop.GuildBackRoom.TOUCHING",
            "shop.PierreStocklist.ANNOUNCEMENTS", "shop.ShopPurchaseRequestTracker.REQUESTS",
            "world.PlayerAreaEvictionService.STATES", "world.PlayerLocationTransitionService.OBSERVED",
            "leaderboard.LeaderboardService.CACHE", "mining.MineChallengeShrine.prompts",
            "mining.MountainStreamView.sent", "mining.SkullCavernSessionManager.playersInSkullCavern",
            "blockentity.MiniShippingBinBlockEntity.LOADED", "communitycenter.quarry.QuarryBridgeView.shown",
            "fishpond.service.FishPondHusbandry.DEBUG_ADVANCE_CURSORS", "money.SharedMoneyService.PENDING_SHARES",
            "hotspring.HotSpringRuntimeService.STATES", "gingerisland.BirdieTrades.offers",
            "gingerisland.ParrotPlatformFootprintMigration.PENDING", "gingerisland.PerfectionTracker.READING",
            "book.BookPowerEffects.LAST_HORSE_BY_PLAYER", "book.BookService.READING_FREEZE",
            "book.BookService.READING_TOKENS", "cutscene.command.TemporaryBlockCommand.SAVED_BLOCKS",
            "desert.DesertGalaxySwordEventHandler.ACTIVE_RITUALS", "desert.DesertMapBootstrap.forcedChunks",
            "desert.DesertMapBootstrap.chunksToRelease", "interior.CrossDimensionTeleporter.SKIP_AUTO_TELEPORT",
            "interior.InteriorSubspaceManager.PORTAL_REGISTRY", "interior.InteriorSubspaceManager.PENDING_PORTALS",
            "interior.InteriorSubspaceManager.currentForcedChunks",
            "interior.InteriorSubspaceManager.allBatchForcedChunks",
            "interior.InteriorSubspaceManager.chunksToRelease", "interior.SunroomService.LAST_HIT_TICK",
            "interior.WizardTowerStructureHandler.processedTerrainKeys",
            "interior.WizardTowerStructureHandler.portalPlacedKeys", "interior.door.TownDoorRuntime.LEVELS",
            "event.LuckyPurpleShortsWorldEvents.BASEMENT_COLLECTED_THIS_VISIT",
            "event.PlayerLocationStateGuardEvents.LAST_LOCATIONS", "event.ResourceClumpEvents.MINING",
            "event.SleepInteractionHandler.pendingBedPositions", "event.SleepVoteTracker.votes",
            "event.SleepVoteTracker.passOutVotes", "event.SleepVoteTracker.passOutStartedAtTick",
            "event.SleepVoteTracker.lastActivityTime", "event.WildTreeChopEvents.LAST_EXHAUST_WARN_TICK",
            "event.WildWeedSeasonEvents.PENDING", "dimension.StardewValleyMapBootstrap.ACTIVE_JOBS",
            "building.BuildingCatalogService.SESSIONS", "block.crop.CropVisualStageSync.PENDING",
            "block.utility.FarmComputerFootprintMigration.PENDING");

    private ServerScopedStateGameTests() {
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void registryClearsEveryTrackedCollection(GameTestHelper h) {
        var registry = new ServerScopedState.Registry();
        Map<String, Integer> map = registry.track("probe.map", new HashMap<>());
        Set<String> set = registry.track("probe.set", new HashSet<>());
        List<String> list = registry.track("probe.list", new ArrayList<>());
        boolean[] reset = {false};
        registry.onStop("probe.reset", () -> reset[0] = true);
        map.put("a", 1);
        set.add("b");
        list.add("c");
        h.assertTrue(registry.track("probe.map", map) == map, "Re-registering the same collection must be harmless");
        boolean rejected = false;
        try {
            registry.track("probe.map", new HashMap<String, Integer>());
        } catch (IllegalStateException expected) {
            rejected = true;
        }
        h.assertTrue(rejected, "A second collection under one owner was accepted");
        registry.clearAll();
        h.assertTrue(map.isEmpty() && set.isEmpty() && list.isEmpty() && reset[0],
                "Server stop left registered state behind");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void npcRuntimeStateIsServerScoped(GameTestHelper h) throws Exception {
        for (String owner : NPC_RUNTIME_STATE)
            Class.forName("com.stardew.craft.npc.runtime." + owner.substring(0, owner.indexOf('.')));
        var registered = ServerScopedState.owners();
        var missing = NPC_RUNTIME_STATE.stream().filter(owner -> !registered.contains(owner)).toList();
        h.assertTrue(missing.isEmpty(), "NPC runtime state not reset on server stop: " + missing);
        var stop = ServerScopedState.class.getMethod("onServerStopped", ServerStoppedEvent.class)
                .getAnnotation(SubscribeEvent.class);
        h.assertTrue(stop != null && stop.priority() == EventPriority.LOWEST,
                "Server-scoped reset must run after the owners' own stop handlers");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void festivalStateIsServerScoped(GameTestHelper h) throws Exception {
        assertRegistered(h, FESTIVAL_STATE, "Festival");
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void otherServerStateIsServerScoped(GameTestHelper h) throws Exception {
        assertRegistered(h, OTHER_STATE, "Server");
    }

    /** Loads each package-qualified owner's class, then checks its state registered under "Class.FIELD". */
    private static void assertRegistered(GameTestHelper h, List<String> qualifiedOwners, String area) throws Exception {
        var expected = new ArrayList<String>();
        for (String qualified : qualifiedOwners) {
            int field = qualified.lastIndexOf('.');
            Class.forName("com.stardew.craft." + qualified.substring(0, field));
            int owner = qualified.lastIndexOf('.', field - 1);
            expected.add(qualified.substring(owner + 1));
        }
        var registered = ServerScopedState.owners();
        var missing = expected.stream().filter(owner -> !registered.contains(owner)).toList();
        h.assertTrue(missing.isEmpty(), area + " state not reset on server stop: " + missing);
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void festivalVoteResetEmptiesAliasedSets(GameTestHelper h) {
        var confirm = new com.stardew.craft.festival.ActiveFestivalConfirmState((player, action, confirmed) -> { });
        var action = com.stardew.craft.network.payload.OpenFestivalConfirmPayload.Action.values()[0];
        var votes = confirm.votes(action);
        var participants = confirm.voteParticipants(action);
        votes.add(java.util.UUID.randomUUID());
        participants.add(java.util.UUID.randomUUID());
        confirm.clearVotes();
        h.assertTrue(votes.isEmpty() && participants.isEmpty(), "Stop reset left festival votes behind");
        h.assertTrue(confirm.votes(action) == votes, "Vote sets must stay the objects services hold");
        h.succeed();
    }
}
