package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.decor.FrogTerrariumBlock;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SebastianFrogGameTests {
    private static final String MOUNTAIN = "sebastian_rescues_frog";
    private static final String HOME = "sebastian_frog_sanctuary";

    @GameTest(batch = "rescue_and_bring_frog_home", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=600)
    public static void rescueAndBringFrogHome(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int time = clock.getCurrentTime(), day = clock.getCurrentDay();
        String weather = WeatherManager.getCurrentWeather(level);
        var packets = new ArrayList<CustomPacketPayload>();
        var resident = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"FrogKeeper",packets::add);
        var host = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Neighbor",p -> {});
        var farms = FarmInstanceRegistry.get(resident.server);
        var farm = farms.createFarm(host.getUUID(),"Neighbor","Mountain",FarmType.STANDARD);
        var nextResident = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"PondKeeper",p -> {});
        var otherOwner = UUID.randomUUID();
        var otherFarm = farms.createFarm(otherOwner,"OtherHost","Pond",FarmType.STANDARD);
        FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,otherFarm,nextResident.getUUID());
        var nextHome = SpouseResidence.ofResident(level,otherFarm,nextResident.getUUID());
        var friendship = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var topics = NpcDialogueEventData.get(resident.server);
        clock.setCurrentDay(2);
        clock.setCurrentTime(360);
        FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident.getUUID());
        var relation = friendship.getOrCreate(resident.getUUID(),"sebastian");
        relation.addPoints(3499,3749);
        h.assertTrue(friendship.engage(resident.getUUID(),"sebastian",clock.getAbsoluteDay())
                && friendship.finishWedding(resident.getUUID(),clock.getAbsoluteDay()), "Wedding recorded");
        var home = SpouseResidence.of(level,"sebastian");
        var first = new ChunkPos(home.position(-1,0,-1));
        var last = new ChunkPos(home.position(36,5,20));
        var chunks = ChunkPos.rangeClosed(first,last).collect(java.util.stream.Collectors.toSet());
        ChunkPos.rangeClosed(new ChunkPos(nextHome.position(-1,0,-1)),new ChunkPos(nextHome.position(36,5,20))).forEach(chunks::add);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(com.stardew.craft.farm.FarmhouseRenovation.prepareSite(level,chunks),
                "Waiting for residence and occupants")).thenExecute(() -> {
            try {
                h.assertTrue(home.prepare(level),"Original spouse room installed");
                resident.setPos(79.5,81,-101.5);
                host.setPos(resident.position());
                WeatherManager.setWeather(level,"Rain");
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,MOUNTAIN),"Below fourteen hearts");
                relation.addPoints(1,3749);
                WeatherManager.setWeather(level,"Sun");
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,MOUNTAIN),"Clear mountain");
                WeatherManager.setWeather(level,"Rain");
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(host,MOUNTAIN),"Other farmer");
                clock.setCurrentTime(1150);
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(resident,MOUNTAIN),"19:10 too late");
                clock.setCurrentTime(1140);
                h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(resident,MOUNTAIN),"19:00 rain accepted");
                finish(resident,packets,MOUNTAIN,false);
                h.assertTrue(seen.hasSeen(resident.getUUID(),"9333219") && topics.isActive(resident.getUUID(),"sebastianFrog"),"Rainy encounter recorded");
                enter(resident,home);
                h.assertFalse(hasScene(packets,HOME),"Still the same day");
                topics.onNewDay();
                clock.setCurrentDay(3);
                clock.setCurrentTime(370);
                enter(resident,home);
                h.assertFalse(hasScene(packets,HOME),"06:10 too early");
                clock.setCurrentTime(380);
                var tank = home.position(31,1,6);
                var occupant = level.getBlockState(tank);
                level.setBlockAndUpdate(tank,Blocks.CHEST.defaultBlockState());
                enter(resident,home);
                h.assertFalse(hasScene(packets,HOME),"Furniture collision postpones the scene");
                h.assertTrue(level.getBlockState(tank).is(Blocks.CHEST),"Resident chest preserved");
                level.setBlockAndUpdate(tank,occupant);
                enter(resident,home);
                h.assertTrue(hasScene(packets,HOME),"06:20 next-day entry starts the sanctuary");
                h.assertTrue(level.getBlockState(tank).getBlock() instanceof FrogTerrariumBlock,"Terrarium installed at the scene anchor");
                var occupiedHome=SpouseResidence.ofResident(level,home.farm(),resident.getUUID());
                var frogSpot=com.stardew.craft.farm.FarmhouseInterior.targetAt(level,occupiedHome,com.stardew.craft.farm.FarmhouseInterior.FROG_SPOT);
                h.assertTrue(net.minecraft.core.BlockPos.containing(frogSpot).equals(tank.north()) && occupiedHome.hasChildFloor(level,tank.north())
                        && !FamilyMorning.kitchenBlocked(level,tank.north()),"Sebastian can stand facing south next to the rescued frog");
                h.assertTrue(packets.stream().filter(CutsceneAnchorPayload.class::isInstance).map(CutsceneAnchorPayload.class::cast)
                        .anyMatch(p -> p.name().equals("frog_tank") && net.minecraft.core.BlockPos.containing(p.x(),p.y(),p.z()).equals(tank)),
                        "Jump starts at the resident's actual tank");
                finish(resident,packets,HOME,true);
                h.assertTrue(seen.hasSeen(resident.getUUID(),"9333220") && !seen.hasSeen(host.getUUID(),"9333220")
                        && topics.isActive(resident.getUUID(),"sebastianFrog2"),"Skip preserves personal unlock and follow-up");
                h.assertTrue(SpouseResidence.of(level,"sebastian").prepare(level) && level.getBlockState(tank).getBlock() instanceof FrogTerrariumBlock,
                        "Normal household reconciliation preserves the terrarium");
                enter(resident,home);
                h.assertFalse(hasScene(packets,HOME),"No repeat");
                int display = level.getBlockState(tank).getValue(FrogTerrariumBlock.DISPLAY);
                h.assertTrue(display == 1 || display == 2, "Only the rescued frog can appear during the six-day topic");
                for (int night = 0; night < 7; night++) topics.onNewDay();
                h.assertFalse(topics.isActive(resident.getUUID(),"sebastianFrog2"), "Companion frog available after the topic expires");
                boolean pair = false;
                for (int visit = 0; visit < 100 && !pair; visit++) {
                    enter(resident,home);
                    pair = level.getBlockState(tank).getValue(FrogTerrariumBlock.DISPLAY) == 4;
                }
                h.assertTrue(pair,"Both residents can share the habitat on a later visit");
                var archive = seen.save(new net.minecraft.nbt.CompoundTag());
                h.assertTrue(EventSeenData.load(archive,level.registryAccess()).hasWorldState("sebastianFrog"),"Shared frog habitat survives reload");
                archive.remove("WorldStates");
                h.assertTrue(EventSeenData.load(archive,level.registryAccess()).hasWorldState("sebastianFrog"),"Old personal event records restore the world unlock");
                friendship.getOrCreate(nextResident.getUUID(),"sebastian").addPoints(2500,2500);
                h.assertFalse(friendship.engage(nextResident.getUUID(),"sebastian",clock.getAbsoluteDay()),"Current marriage excludes a second proposal");
                friendship.fileDivorce(resident.getUUID(),"sebastian");
                friendship.settleDivorces(level);
                h.assertTrue(friendship.engage(nextResident.getUUID(),"sebastian",clock.getAbsoluteDay())
                        && friendship.finishWedding(nextResident.getUUID(),clock.getAbsoluteDay()),"New household is married");
                h.assertTrue(nextHome.prepare(level)
                        && level.getBlockState(nextHome.position(31,1,6)).getBlock() instanceof FrogTerrariumBlock,
                        "The rescued frog moves with Sebastian to the new residence");
                h.assertFalse(seen.hasSeen(nextResident.getUUID(),"9333220"),"New spouse keeps their own unseen story");
                com.stardew.craft.StardewCraft.LOGGER.info("[SEBASTIAN-FROG] Passed rainy mountain, overnight gate, collision retry, resident-only scene, skip, terrarium, companion visits, legacy save and remarriage across farms");
            } finally {
                ServerCutsceneTracker.clear(resident);
                friendship.clearPlayer(resident.getUUID());
                clock.setCurrentDay(day);
                clock.setCurrentTime(time);
                WeatherManager.setWeather(level,weather);
                friendship.clearPlayer(nextResident.getUUID());
                farms.deleteFarm(host.getUUID());
                farms.deleteFarm(otherOwner);
            }
        }).thenSucceed();
    }

    private static void enter(ServerPlayer player, SpouseResidence home) {
        var door = home.position(9,1,9);
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
        player.tickCount = 0;
        FarmArrivalScene.crossedFarmhouseEntry(player,door);
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(player));
    }

    private static boolean hasScene(List<CustomPacketPayload> packets, String id) {
        return packets.stream().anyMatch(p -> p instanceof TriggerEventPayload start && start.eventId().equals(id));
    }

    private static void finish(ServerPlayer player,List<CustomPacketPayload> packets,String id,boolean skipped) {
        var start = packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(p -> p.eventId().equals(id)).findFirst().orElseThrow();
        var commands = EventRegistry.getById(id).rawCommands();
        var context = MarriageRecoveryGameTests.context(player);
        for (int i=0; i<commands.size(); i++) {
            var command = commands.get(i);
            var action = command.get("cmd").getAsString();
            String value;
            if (action.equals("add_conversation_topic")) value = command.get("days")+":"+command.get("id").getAsString();
            else continue;
            CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(id,start.sessionId(),i,action,value),context);
        }
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(id,start.sessionId(),skipped),context);
        packets.clear();
    }
}
