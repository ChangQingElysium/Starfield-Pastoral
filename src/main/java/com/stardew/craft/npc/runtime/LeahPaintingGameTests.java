package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.cutscene.server.ServerPreconditionEvaluator;
import com.stardew.craft.farm.*;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class LeahPaintingGameTests {
    private static final String INVITE = "leah_painting_invitation";

    @GameTest(batch = "leah_invites_at_each_residents_door", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1500)
    public static void leahInvitesAtEachResidentsDoor(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay(), season = clock.getCurrentSeason(), time = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var messages = new ArrayList<CustomPacketPayload>();
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Artist",messages::add);
        var assistant = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Painter",messages::add);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(owner.getUUID(),"Artist","Brush",FarmType.STANDARD);
        var target = farm.getOrigin().offset(199,26,88);
        var chunks = ChunkPos.rangeClosed(new ChunkPos(target.offset(-35,0,-30)),new ChunkPos(target.offset(46,0,27)))
                .collect(java.util.stream.Collectors.toSet());
        var interior = SpouseResidence.main(farm).position(16,1,8);
        ChunkPos.rangeClosed(new ChunkPos(interior.offset(-35,0,-30)),new ChunkPos(interior.offset(46,0,27))).forEach(chunks::add);
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Loading farm"))
                .thenExecute(() -> {
            var friends = NpcFriendshipDataManager.get(level);
            try {
                h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generated farmhouse");
                farm.markInitialized();
                clock.setCurrentSeason(1);clock.setCurrentDay(1);
                h.assertTrue(FarmhouseInterior.prepare(level,farm),"Interior prepared for kitchen upgrade");
                com.stardew.craft.player.PlayerStardewDataAPI.setMoney(owner,10000);
                for (int i=0; i<8; i++) owner.getInventory().setItem(i,new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.WOOD_NORMAL.get(),64));
                var upgrades=FarmhouseUpgrades.get(owner.server);
                h.assertTrue(upgrades.purchase(owner,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Order kitchen");
                clock.setCurrentDay(4);FarmhouseUpgrades.finishDueOrders(level);
                h.assertTrue(upgrades.tier(farm.getInstanceId())>=1,"Main farmhouse ready for marriage");
                FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,assistant.getUUID());
                for (var spouse : List.of(owner,assistant)) {
                    var other = spouse == owner ? assistant : owner;
                    var entry = EventRegistry.getById(INVITE);
                    var bond = friends.getOrCreate(spouse.getUUID(),"leah");
                    bond.addPoints(3499,3749);
                    h.assertTrue(friends.engage(spouse.getUUID(),"leah",clock.getAbsoluteDay())
                            && friends.finishWedding(spouse.getUUID(),clock.getAbsoluteDay()),"Marriage fixture");
                    var home = SpouseResidence.of(level,"leah");
                    h.assertTrue(home!=null && (home.cabin()==null)==(spouse==owner),"Correct household");
                    clock.setCurrentSeason(1);clock.setCurrentDay(2);clock.setCurrentTime(500);
                    WeatherManager.setWeather(level,"Sun");
                    h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,entry.preconditions()),"3499 friendship");
                    bond.addPoints(1,3749);
                    var triggers=entry.preconditions();
                    clock.setCurrentDay(7);
                    h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,triggers),"Sunday exclusion");
                    clock.setCurrentDay(2);clock.setCurrentSeason(3);
                    h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,triggers),"Winter exclusion");
                    clock.setCurrentSeason(1);WeatherManager.setWeather(level,"Storm");
                    h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,triggers),"Storm exclusion");
                    WeatherManager.setWeather(level,"WindFall");clock.setCurrentTime(510);
                    h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,triggers),"08:30 too late");
                    clock.setCurrentTime(500);
                    h.assertTrue(ServerPreconditionEvaluator.evaluate(spouse,level,triggers),"08:20 on a windy dry day");
                    h.assertFalse(ServerPreconditionEvaluator.evaluate(other,level,triggers),"Other farm member");
                    var door=home.porch().relative(home.porchFacing().getOpposite());
                    var seen=EventSeenData.get(level);
                    // Only this visit is due today in this fixture.
                    EventRegistry.all().stream().filter(e -> !INVITE.equals(e.id()) && e.trigger().type().contains(":"))
                            .forEach(e -> seen.markSeen(spouse.getUUID(),e.id()));
                    messages.clear();
                    spouse.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
                    FarmArrivalScene.crossedFarmhouseExit(spouse,door);
                    spouse.tickCount=0;
                    CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(spouse));
                    var invitation=messages.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                            .filter(p -> INVITE.equals(p.eventId())).findFirst();
                    h.assertTrue(invitation.isPresent(), "Crossing the farmhouse exit starts Leah's painting invitation");
                    var start=invitation.orElseThrow();
                    h.assertTrue(messages.stream().anyMatch(p -> p instanceof CutsceneAnchorPayload anchor
                            && anchor.name().equals("spouse_exterior_door") && BlockPos.containing(anchor.x(),anchor.y(),anchor.z()).equals(door)),"Own physical door");
                    var context=MarriageRecoveryGameTests.context(spouse);
                    for(int i=0;i<entry.rawCommands().size();i++) {
                        var cmd=entry.rawCommands().get(i).get("cmd").getAsString();
                        String value=switch(cmd) {
                            case "scene_spouse_porch" -> "";
                            case "add_conversation_topic" -> "0:leahPaint";
                            case "queue_npc_dialogue" -> "leah:event.leah.painting.creative";
                            default -> null;
                        };
                        if(value!=null) CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(INVITE,start.sessionId(),i,cmd,value),context);
                    }
                    MarkEventSeenPayload.handle(new MarkEventSeenPayload(INVITE,start.sessionId()),context);
                    var topics=NpcDialogueEventData.get(spouse.server);
                    h.assertTrue(seen.hasSeen(spouse.getUUID(),"3911124") && topics.isActive(spouse.getUUID(),"leahPaint")
                            && !topics.isActive(other.getUUID(),"leahPaint"),"Private invitation and same-day lock");
                    h.assertTrue(topics.peekQueuedDialogue(spouse.getUUID(),"leah").equals("event.leah.painting.creative"),"Ordinary after-dialogue");
                    topics.onNewDay();
                    h.assertFalse(topics.isActive(spouse.getUUID(),"leahPaint"),"Opens after overnight");
                    friends.clearPlayer(spouse.getUUID());
                }
                com.stardew.craft.StardewCraft.LOGGER.info("[LEAH-PAINT] Main farmhouse and cabin invitations passed actual exits, both door anchors, weekday, winter, rain, 08:20, household isolation and overnight");
            } finally {
                ServerCutsceneTracker.clear(owner);ServerCutsceneTracker.clear(assistant);
                friends.clearPlayer(owner.getUUID());friends.clearPlayer(assistant.getUUID());
                farms.deleteFarm(owner.getUUID());
                clock.setCurrentSeason(season);clock.setCurrentDay(day);clock.setCurrentTime(time);
                WeatherManager.setWeather(level,weather);
            }
        }).thenSucceed();
    }
}
