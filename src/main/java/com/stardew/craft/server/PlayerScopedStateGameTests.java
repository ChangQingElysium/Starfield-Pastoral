package com.stardew.craft.server;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per-connection player state is dropped on logout through one shared, last-running handler. */
@GameTestHolder("stardewcraft_npc_runtime")
@PrefixGameTestTemplate(false)
public final class PlayerScopedStateGameTests {
    /** Per-connection state whose own logout handlers were folded into the shared cleanup in phase 3e. */
    private static final List<String> PLAYER_STATE = List.of(
            "communitycenter.CommunityCenterSystem.lastFarm", "communitycenter.CommunityCenterSystem.playersInsideCC",
            "communitycenter.quarry.QuarryBridgeView.shown", "desert.DesertGalaxySwordEventHandler.ACTIVE_RITUALS",
            "event.BuildingConstructionProgressSyncEvents.SENT", "event.DailyInfoSyncEvents.SENT",
            "event.FixedInteriorQuestWarpEvents.LAST_FIXED_INTERIOR",
            "event.PlayerLocationStateGuardEvents.LAST_LOCATIONS", "event.ResourceClumpEvents.MINING",
            "gingerisland.WillyDockService.offers", "gingerisland.WillyDockService.rides",
            "horse.HorseFluteItem.CALLS", "hotspring.HotSpringRuntimeService.STATES",
            "interior.SunroomService.LAST_HIT_TICK", "mining.MineChallengeShrine.prompts",
            "mining.MountainStreamView.sent", "mining.SkullCavernSessionManager.playersInSkullCavern",
            "npc.runtime.MarriageRegister.questions", "npc.runtime.OldMariner.visits",
            "server.performance.ServerPerformanceEvents.LOGIN_STARTS", "sewer.KrobusUnsealEffectService.PENDING",
            "shop.GilService.TALKED_THIS_VISIT", "shop.GilService.AFTER_DIALOGUE", "shop.GuildBackRoom.TOUCHING",
            "time.StardewTimePauseService.CLIENT_STATES", "time.StardewTimePauseService.FEEDBACK_STATE_REQUESTS",
            "time.StardewTimePauseService.OVERNIGHT_SETTLEMENT_PLAYERS", "npc.runtime.EastBeachBridge.nearbyViews",
            "npc.runtime.EastBeachBridge.construction", "pet.PetInitialAdoption.pending");

    private PlayerScopedStateGameTests() {
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void logoutForgetsOnlyThatPlayer(GameTestHelper h) {
        var registry = new PlayerScopedState.Registry();
        Map<UUID, String> map = registry.track("probe.map", new HashMap<>());
        Set<UUID> set = registry.track("probe.set", new HashSet<>());
        UUID leaving = UUID.randomUUID();
        UUID staying = UUID.randomUUID();
        map.put(leaving, "a");
        map.put(staying, "b");
        set.add(leaving);
        set.add(staying);
        registry.forget(leaving);
        h.assertTrue(!map.containsKey(leaving) && !set.contains(leaving), "Logout left the player's entries behind");
        h.assertTrue(map.containsKey(staying) && set.contains(staying), "Logout removed another player's entries");
        h.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void perConnectionStateUsesSharedLogout(GameTestHelper h) throws Exception {
        var expected = new ArrayList<String>();
        for (String qualified : PLAYER_STATE) {
            int field = qualified.lastIndexOf('.');
            Class.forName("com.stardew.craft." + qualified.substring(0, field));
            expected.add(qualified.substring(qualified.lastIndexOf('.', field - 1) + 1));
        }
        var players = PlayerScopedState.owners();
        var servers = ServerScopedState.owners();
        var missing = expected.stream().filter(owner -> !players.contains(owner) || !servers.contains(owner)).toList();
        h.assertTrue(missing.isEmpty(), "Per-connection state not cleared on logout and stop: " + missing);
        var logout = PlayerScopedState.class.getMethod("onPlayerLoggedOut", PlayerEvent.PlayerLoggedOutEvent.class)
                .getAnnotation(SubscribeEvent.class);
        h.assertTrue(logout != null && logout.priority() == EventPriority.LOWEST,
                "Shared logout cleanup must run after the owners' own logout handlers");
        h.succeed();
    }
}
