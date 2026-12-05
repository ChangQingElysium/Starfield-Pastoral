package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.FridgeBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerPreconditionEvaluator;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.network.payload.OpenMailPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class ElliottTourGameTests {
    @GameTest(batch = "elliott_leaves_writes_and_returns", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=800)
    public static void elliottLeavesWritesAndReturns(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), time = clock.getCurrentTime();
        var packets = new ArrayList<CustomPacketPayload>();
        var spouse = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Reader", packets::add);
        var host = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Bookworm", packet -> {});
        var farms = FarmInstanceRegistry.get(spouse.server);
        var farm = farms.createFarm(host.getUUID(), "Bookworm", "Pages", FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        try {
            clock.setCurrentYear(2); clock.setCurrentSeason(0); clock.setCurrentDay(14); clock.setCurrentTime(600);
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, spouse.getUUID());
            var state = friends.getOrCreate(spouse.getUUID(), "elliott");
            state.addPoints(3500, 3749);
            h.assertTrue(friends.engage(spouse.getUUID(), "elliott", clock.getAbsoluteDay()) && friends.finishWedding(spouse.getUUID(), clock.getAbsoluteDay()), "Married cabin resident");
            var home = SpouseResidence.of(level, "elliott");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level, "elliott"), "Elliott spawned at his schedule");
            var elliott = NpcSpawnManager.getTrackedNpc(level, "elliott");
            var departure = EventRegistry.getById("3912125");
            elliott.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(6, 1, 3)));
            h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse, level, departure.preconditions()), "Indoor Elliott cannot meet the farmer outside");
            elliott.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porchStandingSpot()));
            clock.setCurrentDay(17);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse, level, departure.preconditions()), "Festival on eighth included day");
            clock.setCurrentDay(16);
            h.assertTrue(ServerPreconditionEvaluator.evaluate(spouse, level, departure.preconditions()), "Festival on ninth day does not block trip");
            clock.setCurrentTime(910);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse, level, departure.preconditions()), "After 15:00");
            clock.setCurrentTime(900);
            spouse.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            FarmArrivalScene.crossedFarmhouseExit(spouse, home.porch().relative(home.porchFacing().getOpposite()));
            finishScene(h, spouse, packets, "3912125", "hairbrush");
            var runtime = NpcRuntimeDataManager.get(level).getOrCreate("elliott");
            int start = clock.getAbsoluteDay();
            var saved = NpcRuntimeState.fromNbt(runtime.toNbt());
            h.assertTrue(!saved.isHiddenOnDay(start) && saved.isHiddenOnDay(start+1) && saved.isHiddenOnDay(start+6) && !saved.isHiddenOnDay(start+7), "Away window survives reload");
            var data = PlayerDataManager.getPlayerData(spouse);
            var fridge = (FridgeBlockEntity) level.getBlockEntity(home.position(6, 1, 1));
            var cakes = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new net.minecraft.resources.ResourceLocation("stardewcraft:crab_cakes"));
            for (int day = 1; day <= 8; day++) {
                clock.advanceDay();
                MailService.flushOnLogin(spouse);
                MailService.flushOnLogin(host);
                h.assertFalse(PlayerDataManager.getPlayerData(host).getMailbox().stream().anyMatch(s -> s.startsWith("elliottLetter")), "Farm host gets no spouse letters");
                if (day <= 6) h.assertFalse(NpcSpawnManager.isVisibleInWorld(level, "elliott") || NpcSpawnManager.forceNpcToCurrentSchedule(level,"elliott"), "Tour hides Elliott even on schedule refresh");
                if (day == 1) h.assertTrue(elliott.isRemoved(), "The departing resident was removed from the live farm");
                if (day == 1) continue; // Leave the first envelope unread until tomorrow.
                if (day == 2) h.assertFalse(data.getMailbox().contains("elliottLetter2"), "An unopened letter stalls the next letter");
                int n = day - 1;
                if (n <= 6) {
                    String id = "elliottLetter" + n;
                    h.assertTrue(data.getMailbox().contains(id), "Waiting for " + id);
                    packets.clear();
                    while (!data.hasMailFlag(id) && data.hasMailInMailbox()) MailService.openNextMail(spouse);
                    h.assertTrue(packets.stream().anyMatch(p -> p instanceof OpenMailPayload mail && mail.mailId().equals(id))
                            && seen.hasSeen(spouse.getUUID(), Integer.toString(3912125+n)), "Envelope and original mail event " + n);
                    MailService.openSeenMail(spouse, id);
                    h.assertTrue(fridge.countItem(cakes) == (n >= 2 ? 1 : 0), "Crab cakes only on first reading of the second letter");
                    MailService.flushOnLogin(spouse);
                    h.assertFalse(data.getMailbox().contains("elliottLetter" + (n+1)), "Relogging does not advance same day");
                }
                if (day == 7) {
                    h.assertTrue(NpcSpawnManager.isVisibleInWorld(level, "elliott"), "Returns even with delayed correspondence");
                    spouse.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.cabin().door()));
                    FarmArrivalScene.crossedFarmhouseEntry(spouse, home.cabin().door());
                    finishScene(h, spouse, packets, "3912132", "home");
                }
            }
            StardewCraft.LOGGER.info("[ELLIOTT-TOUR] Cabin departure at 15:00, eight-day festival limit, six invisible days and six spouse-only mailbox letters; delayed reading and rereads verified, one crab cake in resident fridge, reunion on seventh day.");
        } finally {
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            friends.clearPlayer(spouse.getUUID()); farms.deleteFarm(host.getUUID());
        }
        h.succeed();
    }

    @GameTest(batch = "elliott_meets_farmer_on_his_monday_walk", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1500)
    public static void elliottMeetsFarmerOnHisMondayWalk(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), time = clock.getCurrentTime();
        var messages = new ArrayList<CustomPacketPayload>();
        var spouse = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Reader", messages::add);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(UUID.randomUUID(), "Bookworm", "Pages", FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        Runnable cleanup = () -> {
            friends.clearPlayer(spouse.getUUID());
            farms.deleteFarm(farm.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
        };
        try {
            clock.setCurrentYear(2); clock.setCurrentSeason(1); clock.setCurrentDay(1); clock.setCurrentTime(500);
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, spouse.getUUID());
            friends.getOrCreate(spouse.getUUID(), "elliott").addPoints(3500,3749);
            h.assertTrue(friends.engage(spouse.getUUID(), "elliott", clock.getAbsoluteDay())
                    && friends.finishWedding(spouse.getUUID(), clock.getAbsoluteDay()), "Married cabin resident");
            var home = SpouseResidence.of(level, "elliott");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level, "elliott"), "Place the actor on his 08:20 household schedule");
            var actor = NpcSpawnManager.getTrackedNpc(level, "elliott");
            h.assertTrue(home.contains(actor.blockPosition()), "Starts in his actual residence");
            spouse.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            FarmArrivalScene.sample(spouse);
            clock.setCurrentTime(510);
            NpcSpawnManager.prepareCurrentScheduleTargets(level);
            var state = NpcRuntimeDataManager.get(level).states().get("elliott");
            h.assertTrue("marriage_Mon".equals(state.activeScheduleKey()), "08:30 Monday beach outing: "+state.activeScheduleKey());
            var start = level.getGameTime();
            int[] lastTick = {actor.tickCount};
            h.onEachTick(() -> {
                try {
                    if (level.players().isEmpty()) {
                        if (actor.tickCount == lastTick[0]) level.tickNonPassenger(actor);
                        lastTick[0] = actor.tickCount;
                        NpcCentralMovementService.tick(level);
                    }
                    if (!home.contains(actor.blockPosition()) && farm.contains(actor.blockPosition())) {
                        spouse.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
                        FarmArrivalScene.crossedFarmhouseExit(spouse, home.porch().relative(home.porchFacing().getOpposite()));
                        finishScene(h, spouse, messages, "3912125", "hairbrush");
                        StardewCraft.LOGGER.info("[ELLIOTT-WALK] Elliott left the assigned cabin on marriage_Mon after {} server ticks at {}; the farmer followed and triggered the reading tour.",level.getGameTime()-start,actor.blockPosition());
                        cleanup.run();
                        h.succeed();
                    } else {
                        var debug = NpcCentralMovementService.getDebugSnapshot("elliott");
                        h.assertTrue(level.getGameTime()-start < 1250, "Monday walk stalled at "+actor.position()+" / "+
                                (debug == null ? "no route" : debug.stage+"/"+debug.pointId+"/"+debug.repathReason));
                    }
                } catch (RuntimeException | Error failure) {
                    cleanup.run();
                    throw failure;
                }
            });
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
    }

    private static void finishScene(GameTestHelper h, ServerPlayer spouse, List<CustomPacketPayload> packets, String id, String line) {
        var event = EventRegistry.getById(id);
        packets.clear();
        spouse.tickCount = 0;
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(spouse));
        var msg = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(start -> start.eventId().equals(event.id())).findFirst().orElseThrow(() -> new AssertionError("Entrance did not trigger " + id));
        var ctx = MarriageRecoveryGameTests.context(spouse);
        for (int i = 0; i < event.rawCommands().size(); i++) {
            var action = event.rawCommands().get(i).get("cmd").getAsString();
            if (action.equals("scene_spouse_porch") || action.equals("queue_npc_dialogue"))
                CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(event.id(), msg.sessionId(), i, action,
                        action.equals("queue_npc_dialogue") ? "elliott:event.elliott.tour."+line : ""), ctx);
        }
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(event.id(), msg.sessionId()), ctx);
        h.assertTrue(EventSeenData.get(spouse.serverLevel()).hasSeen(spouse.getUUID(), id) &&
                NpcDialogueEventData.get(spouse.server).peekQueuedDialogue(spouse.getUUID(), "elliott").equals("event.elliott.tour."+line), "The actual scene completed with personal dialogue");
    }
}
