package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public class ShaneSaloonGameTests {
    @GameTest(batch="shane_bar_route", templateNamespace="stardewcraft_farmhouse_exterior", template="empty")
    public static void eveningBarRoute(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        for (int x = 1; x <= 2; x++) for (int z = 0; z <= 1; z++) level.getChunk(x, z);
        var entry = NpcRoutePlanner.pointFromConfig(level, "saloon_indoor_entry", null);
        var exit = NpcRoutePlanner.pointFromConfig(level, "saloon_indoor_exit", null);
        var drink = NpcRoutePlanner.pointFromConfig(level, "shane_saloon_drink", null);
        var seat = NpcRoutePlanner.pointFromConfig(level, "shane_saloon_seat", null);
        var pam = NpcRoutePlanner.pointFromConfig(level, "pam_saloon_seat", null);
        h.assertTrue(!level.isEmptyBlock(new BlockPos(32, 36, 12)), "Missing packaged saloon counter");
        h.assertTrue(drink.x > 33 && pam.x < 22 && seat.distanceTo(pam) > 1, "Bar customers overlap");
        var actor = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
        actor.setNpcId("shane");
        actor.setPos(entry);
        actor.setOnGround(true);
        var nav = (com.stardew.craft.entity.npc.NpcPathNavigation) actor.getNavigation();
        for (var target : List.of(drink, exit, entry, seat, drink, exit)) {
            nav.stop();
            h.assertTrue(nav.moveToAuthoredTarget(target, 1, 0) && nav.getPath().canReach(),
                    "No route from " + actor.position() + " to " + target);
            actor.setPos(target);
            h.assertTrue(level.noCollision(actor), "Blocked endpoint " + target);
        }
        h.succeed();
    }

    @GameTest(batch = "shane_saloon_on_three_town_visits", templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void shaneSaloonOnThreeTownVisits(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int previousDay = clock.getCurrentDay(), previousTime = clock.getCurrentTime(), season = clock.getCurrentSeason();
        var friends = NpcFriendshipDataManager.get(level);
        var topics = NpcDialogueEventData.get(level.getServer());
        var seen = EventSeenData.get(level);
        var visitor = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Visitor",ignored -> {});
        String first = "shane_saloon_suspicion", second = "shane_saloon_confrontation", third = "shane_saloon_arcade";
        try {
            visitor.setPos(29.5,64,18.5);
            friends.getOrCreate(visitor.getUUID(),"shane").addPoints(3500,3749);
            for (boolean worried : List.of(false,true)) {
                var sessions = new ArrayList<TriggerEventPayload>();
                var spouse = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Farmer",packet -> {
                    if (packet instanceof TriggerEventPayload start) sessions.add(start);
                });
                try {
                    clock.setCurrentSeason(1); clock.setCurrentDay(5); clock.setCurrentTime(480);
                    spouse.setPos(visitor.position());
                    var id = spouse.getUUID();
                    var state = friends.getOrCreate(id,"shane");
                    state.addPoints(3499,3749);
                    h.assertTrue(friends.engage(id,"shane",clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()),"Marriage fixture");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,first),"Friday excluded");
                    clock.setCurrentDay(6);
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,first),"Below fourteen hearts");
                    state.addPoints(1,3749);
                    clock.setCurrentDay(5);
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,first),"Friday excluded at fourteen hearts");
                    clock.setCurrentDay(6); clock.setCurrentTime(470);
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,first),"Before 08:00");
                    clock.setCurrentTime(1030);
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,first),"After 17:00");
                    clock.setCurrentTime(worried ? 1020 : 480);
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(visitor,first),"Another player with fourteen hearts is not the spouse");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,second),"Missing first scene");
                    complete(h,spouse,first,sessions,worried);
                    h.assertTrue(seen.hasSeen(id,"3917584") && topics.isActive(id,"shaneSaloon1"),"First stage records original ID and same-day topic");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,second),"Re-entering today cannot start second stage");
                    topics.onNewDay(); clock.setCurrentDay(7); clock.setCurrentTime(1200);
                    complete(h,spouse,second,sessions,worried);
                    h.assertTrue(seen.hasSeen(id,"3917585") && topics.isActive(id,"shaneSaloon2"),"Second evening and follow-up");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,third),"Third stage waits another night");
                    topics.onNewDay(); clock.setCurrentDay(8);
                    h.assertFalse(PlayerDataManager.getPlayerData(spouse).hasMailFlag("shanePK"),"No premature unlock");
                    complete(h,spouse,third,sessions,worried);
                    h.assertTrue(seen.hasSeen(id,"3917586") && !seen.hasSeen(visitor.getUUID(),"3917586")
                            && PlayerDataManager.getPlayerData(spouse).hasMailFlag("shanePK"),"Personal story and shared world unlock");
                    h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,third),"Once only");
                    clock.setCurrentDay(12);
                    var friday = NpcScheduleRuntimeService.marriedDay(level,"shane",NpcDataRegistry.schedules().get("shane"),clock,"Sun",false);
                    h.assertTrue(friday.nodes().stream().anyMatch(node -> node.time()==1700 && node.point().equals("saloon_arcade_front")),
                            "The world flag written by the scene selects Friday's arcade route");
                    StardewCraft.LOGGER.info("[SHANE-SALOON] Three town entries, two overnight gates, {} reply, personal follow-up and Friday arcade passed",worried?"worried":"apology");
                } finally {
                    friends.clearPlayer(spouse.getUUID());
                    PlayerDataManager.getPlayerData(spouse).removeMailFlag("shanePK");
                }
            }
            h.succeed();
        } finally {
            friends.clearPlayer(visitor.getUUID());
            clock.setCurrentDay(previousDay); clock.setCurrentSeason(season); clock.setCurrentTime(previousTime);
        }
    }

    private static void complete(GameTestHelper h, ServerPlayer player, String id, List<TriggerEventPayload> sessions, boolean worried) {
        h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(player,id),"Accept town entry "+id);
        var start = com.stardew.craft.port.PortJava.getLast(sessions);
        h.assertTrue(id.equals(start.eventId()),"Correct opening packet");
        var event = EventRegistry.getById(id);
        var context = MarriageRecoveryGameTests.context(player);
        String expected = null;
        for (int i=0; i<event.rawCommands().size(); i++) {
            var cmd = event.rawCommands().get(i);
            String action = cmd.get("cmd").getAsString();
            String value;
            if ("question".equals(action) && worried) {
                var selected = cmd.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonArray("commands");
                cmd = selected.get(selected.size()-1).getAsJsonObject();
                action = cmd.get("cmd").getAsString();
            }
            switch (action) {
                case "add_conversation_topic" -> value = cmd.get("days")+":"+cmd.get("id").getAsString();
                case "set_flag" -> value = cmd.get("flag").getAsString();
                case "queue_npc_dialogue" -> {
                    expected = cmd.get("text").getAsString();
                    value = "shane:"+expected;
                }
                default -> { continue; }
            }
            CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(id,start.sessionId(),i,action,value),context);
        }
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(id,start.sessionId()),context);
        h.assertTrue(expected != null && expected.equals(NpcDialogueEventData.get(player.server).peekQueuedDialogue(player.getUUID(),"shane")),"Correct follow-up for "+id);
    }
}
