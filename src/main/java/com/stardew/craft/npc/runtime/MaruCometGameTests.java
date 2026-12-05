package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.cutscene.server.ServerPreconditionEvaluator;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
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
public final class MaruCometGameTests {
    @GameTest(batch = "maru_comet_from_cabin_to_mountain", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=800)
    public static void maruCometFromCabinToMountain(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int season = clock.getCurrentSeason(), day = clock.getCurrentDay(), time = clock.getCurrentTime();
        var weather = WeatherManager.getCurrentWeather(level);
        var packets = new ArrayList<CustomPacketPayload>();
        var resident = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Stargazer", packets::add);
        var host = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Neighbor", packet -> {});
        var farms = FarmInstanceRegistry.get(resident.server);
        var farm = farms.createFarm(host.getUUID(), "Neighbor", "Orion", FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var invitation = EventRegistry.getById("3917666");
        var date = EventRegistry.getById("5183338");
        try {
            clock.setCurrentSeason(0);
            clock.setCurrentDay(2);
            clock.setCurrentTime(370);
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, resident.getUUID());
            var friendship = friends.getOrCreate(resident.getUUID(), "maru");
            friendship.addPoints(3500,3749);
            h.assertTrue(friends.engage(resident.getUUID(),"maru",clock.getAbsoluteDay()) &&
                    friends.finishWedding(resident.getUUID(),clock.getAbsoluteDay()), "Cabin resident married Maru");
            var home = SpouseResidence.of(level,"maru");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"maru"), "Maru is present");
            var maru = NpcSpawnManager.getTrackedNpc(level,"maru");
            var door = home.cabin().door();
            maru.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            resident.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
            resident.tickCount = 0;
            FarmArrivalScene.crossedFarmhouseEntry(resident,door);
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(resident));
            h.assertFalse(packets.stream().anyMatch(p -> p instanceof TriggerEventPayload t && t.eventId().equals(invitation.id())), "No indoor invitation with Maru outside");
            maru.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(8,1,7)));
            clock.setCurrentSeason(3);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,invitation.preconditions()), "No winter invitation");
            clock.setCurrentSeason(0);
            clock.setCurrentDay(7);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,invitation.preconditions()), "No Sunday invitation");
            clock.setCurrentDay(2);
            clock.setCurrentTime(360);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,invitation.preconditions()), "06:00 too early");
            clock.setCurrentTime(1020);
            h.assertTrue(ServerPreconditionEvaluator.evaluate(resident,level,invitation.preconditions()), "17:00 included");
            clock.setCurrentTime(1030);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,invitation.preconditions()), "17:10 too late");
            clock.setCurrentTime(370);
            FarmArrivalScene.crossedFarmhouseEntry(resident,door);
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(resident));
            finish(resident,packets,invitation.id(),false);
            h.assertTrue(seen.hasSeen(resident.getUUID(),"3917666") && !seen.hasSeen(host.getUUID(),"3917666"), "Personal invitation");
            resident.setPos(20.5,81,-122.5);
            host.setPos(resident.position());
            clock.setCurrentTime(1310);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,date.id()), "21:50 too early");
            clock.setCurrentTime(1320);
            WeatherManager.setWeather(level,"Rain");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,date.id()), "Rain blocks telescope");
            WeatherManager.setWeather(level,"WindSpring");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(host,date.id()), "Host cannot attend resident date");
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(resident,date.id()), "Same evening wind at 22:00 qualifies");
            var mountain = resident.blockPosition();
            int absoluteDay = clock.getAbsoluteDay();
            finish(resident,packets,date.id(),true);
            h.assertTrue(seen.hasSeen(resident.getUUID(),"5183338") && mountain.equals(resident.blockPosition()), "Skip keeps farmer on mountain");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,date.id()), "Cannot replay a seen date");
            seen.clearSeen(resident.getUUID(),date.id());
            clock.setCurrentTime(1510);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,date.id()), "01:10 too late");
            clock.setCurrentTime(1500);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(resident,date.id()), "01:00 included");
            finish(resident,packets,date.id(),false);
            h.assertTrue(home.contains(resident.blockPosition()) && clock.getAbsoluteDay() == absoluteDay &&
                    !seen.hasSeen(host.getUUID(),"5183338"), "Normal completion returns only the resident home without advancing shared day");
            StardewCraft.LOGGER.info("[MARU-COMET] Passed resident cabin invitation, weekday, season, indoor presence, hour limits, same-evening windy mountain entry, rain exclusion, host isolation, skip, replay protection and normal return home.");
        } finally {
            clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather);
            friends.clearPlayer(resident.getUUID());
            farms.deleteFarm(host.getUUID());
        }
        h.succeed();
    }

    private static void finish(ServerPlayer resident, List<CustomPacketPayload> packets, String id, boolean skip) {
        var start = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(p -> p.eventId().equals(id)).findFirst().orElseThrow(() -> new AssertionError("Missing " + id));
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(id,start.sessionId(),skip), MarriageRecoveryGameTests.context(resident));
        packets.clear();
    }
}
