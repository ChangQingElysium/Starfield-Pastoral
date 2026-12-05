package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class HaleyCakewalkGameTests {
    private static final String BOOKS = "haley_schoolbooks", INVITE = "haley_cakewalk_invitation", WALK = "haley_charity_cakewalk";

    @GameTest(batch = "schoolbooks_to_charity_cakewalk", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1200)
    public static void schoolbooksToCharityCakewalk(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int oldTime = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var packets = new ArrayList<CustomPacketPayload>();
        var spouse = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Baker", packets::add);
        var guest = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Neighbor", p -> {});
        var farms = FarmInstanceRegistry.get(spouse.server);
        var farm = farms.createFarm(guest.getUUID(), "Neighbor", "Primrose", FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var topics = NpcDialogueEventData.get(spouse.server);
        var id = spouse.getUUID();
        var cake = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft:chocolate_cake"));
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, id);
            var friendship = friends.getOrCreate(id, "haley");
            friendship.addPoints(3499,3749);
            h.assertTrue(friends.engage(id,"haley",clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()), "Married fixture");
            spouse.setPos(3.5,64,6.5);
            guest.setPos(spouse.position());
            clock.setCurrentTime(480);
            WeatherManager.setWeather(level, "WindFall");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse, BOOKS), "3499 friendship");
            friendship.addPoints(1,3749);
            clock.setCurrentTime(470);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse, BOOKS), "Before 08:00");
            clock.setCurrentTime(900);
            WeatherManager.setWeather(level,"Storm");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse, BOOKS), "Storm");
            WeatherManager.setWeather(level,"WindFall");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(guest, BOOKS), "Personal marriage");
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse, BOOKS), "Town arrival 15:00 on dry windy day");
            finish(spouse, packets, BOOKS, false);
            h.assertTrue(seen.hasSeen(id,"6184643") && topics.isActive(id,"haleyCakewalk1"), "Schoolbooks seen and topic started");
            // Isolate the private doorway from other completed household stories.
            EventRegistry.all().stream().filter(e -> !INVITE.equals(e.id()) && e.trigger().type().contains(":"))
                    .forEach(e -> seen.markSeen(id,e.id()));
            var home = SpouseResidence.of(level,"haley");
            var door = home.cabin().door();
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"haley"),"Haley present");
            var haley = NpcSpawnManager.getTrackedNpc(level,"haley");
            haley.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(4,1,2)));
            enter(spouse,door,packets);
            h.assertFalse(started(packets, INVITE),"Same-day home visit");
            topics.onNewDay();
            clock.setCurrentTime(380);
            haley.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            enter(spouse,door,packets);
            h.assertFalse(started(packets, INVITE),"Haley outside");
            haley.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(4,1,2)));
            enter(spouse,door,packets);
            h.assertTrue(started(packets,INVITE),"06:20 at resident cabin, Haley home");
            finish(spouse,packets,INVITE,true);
            h.assertTrue(QuestManager.of(spouse).hasQuest("127") && !QuestManager.of(guest).hasQuest("127")
                    && seen.hasSeen(id,"8675611") && topics.isActive(id,"haleyCakewalk2"),"Skipped invitation keeps personal quest");
            spouse.setPos(3.5,64,6.5);
            spouse.getInventory().add(new ItemStack(cake,1));
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"Not on invitation day");
            topics.onNewDay();
            clock.setCurrentTime(910);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"After 15:00");
            clock.setCurrentTime(360);
            spouse.getInventory().clearContent();
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"No cake");
            spouse.getInventory().add(new ItemStack(cake));
            WeatherManager.setWeather(level,"Rain");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"Rain preserves cake");
            WeatherManager.setWeather(level,"Snow");
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"Dry 06:00 town entry");
            h.assertTrue(spouse.getInventory().countItem(cake)==0 && !QuestManager.of(spouse).hasQuest("127"),"One cake and quest settled together");
            h.assertTrue(ServerCutsceneTracker.abortSession(spouse,session(packets,WALK),WALK),"Interrupted presentation");
            spouse.setPos(3.5,64,6.5);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"Retry with empty inventory");
            finish(spouse,packets,WALK,false);
            h.assertTrue(seen.hasSeen(id,"6184644") && !seen.hasSeen(guest.getUUID(),"6184644")
                    && !PlayerDataManager.getPlayerData(spouse).hasMailFlag("haleyCakewalkDelivered"), "Personal outcome and settled receipt");
            h.assertTrue("event.haley.cakewalk.haley32".equals(topics.peekQueuedDialogue(id,"haley")), "Ordinary closing line");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,WALK),"No repeat");
            StardewCraft.LOGGER.info("[HALEY-CAKEWALK] Passed town schoolbooks, cabin invitation/skip, both overnight gates, absent spouse, host isolation, rain/snow/wind, time and friendship boundaries, one cake and private quest settlement, interrupted and resumed final event with empty inventory.");
        } finally {
            ServerCutsceneTracker.clear(spouse);
            friends.clearPlayer(id);
            farms.deleteFarm(guest.getUUID());
            clock.setCurrentTime(oldTime);
            WeatherManager.setWeather(level,weather);
        }
        h.succeed();
    }

    private static void enter(ServerPlayer player, BlockPos door, List<CustomPacketPayload> packets) {
        packets.clear();
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
        player.tickCount=0;
        FarmArrivalScene.crossedFarmhouseEntry(player,door);
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(player));
    }

    private static boolean started(List<CustomPacketPayload> packets,String id) {
        return packets.stream().anyMatch(p -> p instanceof TriggerEventPayload t && id.equals(t.eventId()));
    }

    private static long session(List<CustomPacketPayload> packets,String id) {
        return packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(t -> id.equals(t.eventId())).reduce((a,b) -> b).orElseThrow().sessionId();
    }

    private static void finish(ServerPlayer player,List<CustomPacketPayload> packets,String id,boolean skip) {
        long session = session(packets,id);
        var ctx = MarriageRecoveryGameTests.context(player);
        var commands = EventRegistry.getById(id).rawCommands();
        for (int i=0;i<commands.size();i++) {
            var c=commands.get(i);
            String action=c.get("cmd").getAsString();
            String value=switch(action) {
                case "add_conversation_topic" -> "0:" + c.get("id").getAsString();
                case "add_quest" -> c.get("quest_id").getAsString();
                case "queue_npc_dialogue" -> skip ? null : c.get("npc").getAsString()+":"+c.get("text").getAsString();
                default -> null;
            };
            if (value != null) CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(id,session,i,action,value),ctx);
        }
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(id,session,skip),ctx);
    }
}
