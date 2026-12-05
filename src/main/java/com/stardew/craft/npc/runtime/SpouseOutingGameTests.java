package com.stardew.craft.npc.runtime;

import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.gingerisland.ResortVisitors;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseOutingGameTests {
    @GameTest(batch = "married_outings_keep_conversation_parts", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=900)
    public static void marriedOutingsKeepConversationParts(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms=FarmInstanceRegistry.get(level.getServer());
        var spouseLines=new java.util.ArrayList<String>();
        var visitorLines=new java.util.ArrayList<String>();
        var spouse=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Reader",packet -> {
            if (packet instanceof com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload dialogue)
                spouseLines.add(dialogue.translateKey());
        });
        var visitor=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Visitor",packet -> {
            if (packet instanceof com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload dialogue)
                visitorLines.add(dialogue.translateKey());
        });
        var farm=farms.createFarm(UUID.randomUUID(),"Host","Reading",FarmType.STANDARD);
        var cabin=MarriageHouseholdGameTests.deliveryCabin(h,level,farm,spouse.getUUID(),farm.getOrigin().above(40),0);
        var friends=NpcFriendshipDataManager.get(level);
        var clock=StardewTimeManager.get();
        int date=clock.getAbsoluteDay(),time=clock.getCurrentTime();
        String originalWeather = WeatherManager.getCurrentWeather(level);
        // The clock and weather are separate world state. Fall 15 in this scenario is clear.
        WeatherManager.setWeather(level,"Sun");
        Runnable restore = () -> {
            NpcInteractionService.onPlayerLogout(spouse); NpcInteractionService.onPlayerLogout(visitor);
            level.removePlayerImmediately(spouse,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(visitor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            friends.clearPlayer(spouse.getUUID()); friends.clearPlayer(visitor.getUUID());
            PlayerDataManager.getPlayerData(spouse).removeMailFlag("ccVault");
            BuildingWorldData.get(level.getServer()).demolish(cabin); farms.deleteFarm(farm.getOwnerUUID());
            FamilySettlementGameTest.date(date);clock.setCurrentTime(time);NpcScheduleRuntimeService.invalidateCache();
            WeatherManager.setWeather(level,originalWeather);
        };
        MarriageHouseholdGameTests.restoreAfterFailure(h,restore);
        friends.getOrCreate(spouse.getUUID(),"emily").addPoints(3000,3749);
        h.assertTrue(friends.engage(spouse.getUUID(),"emily",1,farm.getInstanceId()) && friends.finishWedding(spouse.getUUID(),1),"Emily household");
        FamilySettlementGameTest.date(71);
        PlayerDataManager.getPlayerData(spouse).addMailFlag("ccVault");
        var start=NpcRoutePlanner.pointFromConfig(level,"emily_sandy_birthday_storefront",null);
        spouse.setPos(start); visitor.setPos(start);
        level.addNewPlayer(spouse); level.addNewPlayer(visitor);
        var sequence=h.startSequence();
        for (int at : new int[]{780,900,1080}) {
            sequence.thenWaitUntil(()->{
                clock.setCurrentTime(at);
                h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"emily"),"Set up the birthday stop");
            });
            var readers=at==900 ? List.of(spouse,visitor,spouse,spouse,visitor) : List.of(spouse);
            int[] expected=at==900 ? new int[]{0,0,1,2,1} : new int[]{0};
            for (int i=0;i<readers.size();i++) {
                var reader=readers.get(i);
                var lines=reader==spouse ? spouseLines : visitorLines;
                var other=reader==spouse ? visitorLines : spouseLines;
                String wanted="conversation:"+expected[i]+(at==900?"/3:":"/2:")+"stardewcraft.npc.schedule.emily.sandy_birthday_"+(at==900?"lake":"hangout");
                sequence.thenWaitUntil(()->{
                    var actor=NpcSpawnManager.getTrackedNpc(level,"emily");
                    h.assertTrue(actor!=null,"Emily stays in the loaded desert");
                    h.assertTrue(NpcCentralMovementService.hasReachedScheduleTarget(level,actor,NpcRuntimeDataManager.get(level).getOrCreate("emily")),"Ready at the stop");
                }).thenExecute(()->{
                    var actor=NpcSpawnManager.getTrackedNpc(level,"emily");
                    reader.setPos(actor.position().add(1,0,0));
                    lines.clear(); other.clear();
                    actor.mobInteract(reader,net.minecraft.world.InteractionHand.MAIN_HAND);
                }).thenWaitUntil(()->{
                    var actor=NpcSpawnManager.getTrackedNpc(level,"emily");
                    h.assertTrue(actor!=null,"Emily stays in the loaded desert");
                    level.tickNonPassenger(actor);
                    h.assertTrue(lines.equals(List.of(wanted)) && other.isEmpty(),
                            "Birthday conversation at "+at+" for "+reader.getScoreboardName()+" expects "+wanted+" got "+lines);
                }).thenExecute(()->NpcInteractionService.handleDialogueClosed(reader,"emily"));
            }
        }
        sequence.thenExecute(()->{
            restore.run();
            StardewCraft.LOGGER.info("[SPOUSE-CONVERSATION] Passed seven clicks at three birthday stops, separate readers, new first line at the second hangout");
        }).thenSucceed();
    }

    @GameTest(batch = "spouses_in_rain_and_at_the_resort", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=300)
    public static void spousesInRainAndAtTheResort(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(UUID.randomUUID(),"Host","Resort",FarmType.STANDARD);
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Spouse",p -> {});
        var friends = NpcFriendshipDataManager.get(level);
        var cabin = MarriageHouseholdGameTests.deliveryCabin(h,level,farm,owner.getUUID(),farm.getOrigin().above(40),0);
        var time = StardewTimeManager.get();
        int savedDay = time.getAbsoluteDay(), minutes = time.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level);
        var regions = InteriorRegionRegistry.getCachedJson();
        var runtime = NpcRuntimeDataManager.get(level);
        var original = runtime.states().get("elliott");
        var savedActor = original==null ? null : original.toNbt();
        var storage = level.getServer().getCommandStorage();
        var rosterKey = new ResourceLocation("stardewcraft","resort_visitors/"+farm.getInstanceId());
        try {
            FamilySettlementGameTest.date(8);
            var candidates = List.of("abigail","alex","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane");
            for (var npc : candidates) {
                h.assertTrue("marriage_Mon".equals(plan(level,npc,"Sun")) && plan(level,npc,"Rain")==null && plan(level,npc,"Storm")==null,
                        "Clear Monday outing and rainy stay-home day for "+npc);
            }
            FamilySettlementGameTest.date(9);
            for (var npc : List.of("penny","harvey","maru"))
                h.assertTrue("marriageJob".equals(plan(level,npc,"Rain")),"Tuesday shift in rain for "+npc);
            FamilySettlementGameTest.date(71);
            var emily = NpcDataRegistry.schedules().get("emily");
            var fallback = NpcScheduleRuntimeService.marriedDay(level,"emily",emily,time,"Storm",false);
            h.assertTrue("marriage_fall_15".equals(fallback.key()) && fallback.nodes().stream().noneMatch(n -> n.location().equals("oasis")),
                    "Before repairing the bus Emily falls back to her town route");
            PlayerDataManager.getPlayerData(owner).addMailFlag("ccVault");
            var birthday = NpcScheduleRuntimeService.marriedDay(level,"emily",emily,time,"Storm",false);
            h.assertTrue(birthday.nodes().stream().anyMatch(n -> n.time()==1200 && n.location().equals("oasis"))
                    && com.stardew.craft.port.PortJava.getLast(birthday.nodes()).location().equals("farmhouse"),"Sandy's birthday takes priority over storm after bus repair");
            var updated = JsonParser.parseString(regions).getAsJsonObject();
            var area = JsonParser.parseString("""
                    {"dimension":"stardewcraft:stardew_valley","priority":1000000,"ledger_id":"Island",
                     "min":[174,59,1891],"max":[176,62,1893],"properties":{}}
                    """).getAsJsonObject();
            area.getAsJsonObject("properties").addProperty("stardewcraft:ginger_farm_instance",farm.getInstanceId().toString());
            updated.add("stardewcraft:married_resort_test",area);
            InteriorRegionRegistry.applyFromJson(updated.toString());
            PlayerDataManager.getPlayerData(farm.getOwnerUUID()).addMailFlag("Island_Resort");
            friends.getOrCreate(owner.getUUID(),"elliott").addPoints(3500,3500);
            h.assertTrue(friends.engage(owner.getUUID(),"elliott",1,farm.getInstanceId()) && friends.finishWedding(owner.getUUID(),1),"Elliott household");
            int visit = -1;
            for (int monday=8;monday<3000;monday+=7) {
                FamilySettlementGameTest.date(monday);
                if (ResortVisitors.visitingToday(level,"elliott")) { visit=monday; break; }
            }
            h.assertTrue(visit>0 && "island".equals(plan(level,"elliott","Rain")),"Sunny island invitation overrides a rainy town Monday");
            WeatherManager.setWeather(level,"Rain");
            var state = runtime.getOrCreate("elliott");
            for (int hour : List.of(6,12,18,22)) {
                time.setCurrentTime(60*hour);
                NpcScheduleRuntimeService.tick(level);
                String expected = hour==12 ? "islandsouth" : "farmhouse";
                h.assertTrue(expected.equals(state.locationName()),"Resort day at "+hour+" expected "+expected+" got "+state.locationName());
                if (hour==6 || hour==18) h.assertTrue(FarmhouseInterior.KITCHEN.equals(state.namedPointId()),"Resident's kitchen at "+hour);
                if (hour==12 || hour==18) {
                    var home = com.stardew.craft.farm.SpouseResidence.of(level,"elliott");
                    var start = hour==12 ? home.position(4,1,3) : com.stardew.craft.gingerisland.WillyDockLanding.FEET.north(1);
                    var route = NpcRoutePlanner.resolveRoute(level,"elliott",state,start);
                    var steps = route.destinationSteps.stream().map(step -> step.pointId).toList();
                    var expectedSteps = hour==12 ? List.of("main_farmhouse_leave","town_farm_entry","graph_indoor_fishshop",
                            LeoIslandRoute.BOAT_CROSSING,state.namedPointId()) : List.of("resort_quay","resort_return_to_fishshop",
                            "graph_outdoor_exit_fishshop","farm_west_entry",FarmhouseCommute.ENTER,state.namedPointId());
                    int cursor = -1;
                    for (var point : expectedSteps) {
                        h.assertTrue(route.ready() && steps.indexOf(point)>cursor,"Ordered stop "+point+" in "+steps);
                        cursor = steps.indexOf(point);
                    }
                    h.assertTrue(steps.stream().anyMatch(step -> step.startsWith("resort_coast_road_")),"Walk the coast road");
                    StardewCraft.LOGGER.info("[SPOUSE-FERRY] {} {}",hour,steps);
                }
                if (hour==22) h.assertTrue(FarmhouseInterior.BED.equals(state.namedPointId()) && state.scheduleCheckpoint()==2200,"Resident's own bed at night");
            }
            // The book tour departs the day before this already-saved, winning visitor draw.
            FamilySettlementGameTest.date(visit-1);
            ElliottReadingTour.depart(owner);
            FamilySettlementGameTest.date(visit);
            h.assertTrue(!ResortVisitors.visitingToday(level,"elliott") && !ResortVisitors.roster(level).contains("elliott"),"Legacy roster hides the touring author");
            storage.set(rosterKey,new CompoundTag());
            h.assertTrue(!ResortVisitors.roster(level).contains("elliott") && !storage.get(rosterKey).getList("visitors",8)
                    .contains(net.minecraft.nbt.StringTag.valueOf("elliott")),"Fresh draw also excludes the touring author");
            time.setCurrentTime(360);
            for (int i=0;i<6;i++) {
                FamilySettlementGameTest.date(visit+i);
                NpcScheduleRuntimeService.tick(level);
                h.assertTrue(state.activeScheduleKey().isEmpty() && state.namedPointId().isEmpty(),"No public or home checkpoint on tour day "+(i+1));
            }
            FamilySettlementGameTest.date(visit+6);
            NpcScheduleRuntimeService.tick(level);
            h.assertTrue(!state.activeScheduleKey().isEmpty(),"Author resumes his schedule after six days away");
            FamilySettlementGameTest.date(8);
            WeatherManager.setWeather(level,"GreenRain");
            time.setCurrentTime(720);
            NpcScheduleRuntimeService.tick(level);
            h.assertTrue(state.activeScheduleKey().equalsIgnoreCase("GreenRain") && state.locationName().equals("saloon"),"First-year green-rain shelter");
            StardewCraft.LOGGER.info("[SPOUSE-OUTING] Twelve Monday routes, rain and storms, three Tuesday jobs, Sandy birthday with and without bus repair, resort day {} from kitchen to island to home, old and fresh rosters during tour, six absent days, return and green-rain shelter passed",visit);
        } finally {
            PlayerDataManager.getPlayerData(owner).removeMailFlag("ccVault");
            friends.clearPlayer(owner.getUUID());
            if (savedActor==null) runtime.states().remove("elliott"); else runtime.states().put("elliott",NpcRuntimeState.fromNbt(savedActor));
            runtime.setDirty();
            storage.set(rosterKey,new CompoundTag());
            InteriorRegionRegistry.applyFromJson(regions);
            BuildingWorldData.get(level.getServer()).demolish(cabin);
            farms.deleteFarm(farm.getOwnerUUID());
            FamilySettlementGameTest.date(savedDay); time.setCurrentTime(minutes);
            WeatherManager.setWeather(level,weather);
            NpcScheduleRuntimeService.clearExecutionState();
        }
        h.succeed();
    }

    private static String plan(ServerLevel level,String npc,String weather) {
        return NpcScheduleRuntimeService.marriedDay(level,npc,NpcDataRegistry.schedules().get(npc),StardewTimeManager.get(),weather,false).key();
    }
}
