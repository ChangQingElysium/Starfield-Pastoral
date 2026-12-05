package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerPreconditionEvaluator;
import com.stardew.craft.farm.*;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class HarveyDinnerGameTests {
    @GameTest(batch = "harvey_dinner_in_upgraded_resident_cabin", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1000)
    public static void harveyDinnerInUpgradedResidentCabin(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int time = clock.getCurrentTime();
        var packets = new ArrayList<CustomPacketPayload>();
        var hostPackets = new ArrayList<CustomPacketPayload>();
        var resident = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(),"Diner",packets::add);
        var host = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Neighbor",hostPackets::add);
        var farms = FarmInstanceRegistry.get(resident.server);
        var farm = farms.createFarm(host.getUUID(),"Neighbor","Lantern",FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var event = EventRegistry.getById("3917626");
        try {
            clock.setCurrentTime(1200);
            var cabin = FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident.getUUID());
            var friendship = friends.getOrCreate(resident.getUUID(),"harvey");
            friendship.addPoints(3500,3749);
            h.assertTrue(friends.engage(resident.getUUID(),"harvey",clock.getAbsoluteDay()) &&
                    friends.finishWedding(resident.getUUID(),clock.getAbsoluteDay()), "Resident married Harvey");
            var home = SpouseResidence.of(level,"harvey");
            var door = home.cabin().door();
            resident.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,event.preconditions()),"Tier one has a kitchen but cannot host this event");
            var buildings = BuildingWorldData.get(resident.server);
            int today = clock.getAbsoluteDay();
            buildings.startCabinUpgrade(cabin,resident.getUUID(),today-3);
            for (int d=today-2; d<=today; d++) buildings.countCabinNight(cabin,d,true);
            FarmhouseUpgrades.finishDueOrders(level);
            h.assertTrue(buildings.cabinRoom(cabin).tier()==2,"Nursery upgrade was actually built");
            var houseGate = event.preconditions().stream().filter(c -> "in_upgraded_house".equals(c.type())).toList();
            host.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
            h.assertTrue(ServerPreconditionEvaluator.evaluate(host,level,houseGate),"A visitor reads the upgraded cabin they actually entered");
            host.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            h.assertFalse(ServerPreconditionEvaluator.evaluate(host,level,houseGate),"Outdoor porch is outside the upgraded-house gate");
            clock.setCurrentTime(1190);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,event.preconditions()),"19:50 is too early");
            clock.setCurrentTime(1450);
            h.assertFalse(ServerPreconditionEvaluator.evaluate(resident,level,event.preconditions()),"00:10 is too late");
            clock.setCurrentTime(1440);
            h.assertTrue(ServerPreconditionEvaluator.evaluate(resident,level,event.preconditions()),"Midnight is included");
            clock.setCurrentTime(1200);
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"harvey"),"Harvey is present");
            var harvey = NpcSpawnManager.getTrackedNpc(level,"harvey");
            harvey.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            enter(resident,door,packets);
            h.assertFalse(started(packets,event.id()),"Absent cook");
            harvey.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(4,1,2)));
            enter(host,door,hostPackets);
            h.assertFalse(started(hostPackets,event.id()),"Host cannot start a resident's dinner");
            enter(resident,door,packets);
            var table = anchor(packets,"dinner_table");
            h.assertTrue(table.distManhattan(home.position(14,1,2))<=4,"Private table in front of actual fireplace");
            var ctx = MarriageRecoveryGameTests.context(resident);
            long session = session(packets,event.id());
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(event.id(),session,true),ctx);
            h.assertTrue(seen.hasSeen(resident.getUUID(),"3917626") && NpcDialogueEventData.get(resident.server)
                    .peekQueuedDialogue(resident.getUUID(),"harvey").isEmpty(),"Skip has no bedtime followup");
            seen.clearSeen(resident.getUUID(),event.id());
            level.setBlockAndUpdate(table,Blocks.BARREL.defaultBlockState());
            var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(table);
            barrel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
            enter(resident,door,packets);
            session = session(packets,event.id());
            h.assertFalse(table.equals(anchor(packets,"dinner_table")),"Reset table around private furniture");
            var stove = anchor(packets,"cook_stove");
            h.assertTrue(stove.distManhattan(home.position(4,1,1))<=3,"Kitchen shot uses assigned cabin's stove");
            for (int i=0;i<event.rawCommands().size();i++) if ("queue_npc_dialogue".equals(event.rawCommands().get(i).get("cmd").getAsString()))
                CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(event.id(),session,i,"queue_npc_dialogue","harvey:event.harvey.dinner.after"),ctx);
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(event.id(),session),ctx);
            h.assertTrue(seen.hasSeen(resident.getUUID(),"3917626") && !seen.hasSeen(host.getUUID(),"3917626") &&
                    "event.harvey.dinner.after".equals(NpcDialogueEventData.get(resident.server).peekQueuedDialogue(resident.getUUID(),"harvey")) &&
                    level.getBlockEntity(table)==barrel && barrel.getItem(0).getCount()==3,"Personal after-dinner line and intact barrel");
            enter(resident,door,packets);
            h.assertFalse(started(packets,event.id()),"No repeated dinner");
            StardewCraft.LOGGER.info("[HARVEY-DINNER] Passed tier-one exclusion, built tier-two cabin, 20:00/midnight limits, spouse presence, host isolation, fireplace placement, occupied table relocation and retained barrel contents, skip and normal after-dinner line.");
        } finally {
            clock.setCurrentTime(time);
            friends.clearPlayer(resident.getUUID());
            farms.deleteFarm(host.getUUID());
        }
        h.succeed();
    }

    private static void enter(ServerPlayer player, BlockPos door, List<CustomPacketPayload> packets) {
        packets.clear();
        player.tickCount=0;
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
        FarmArrivalScene.crossedFarmhouseEntry(player,door);
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(player));
    }
    private static boolean started(List<CustomPacketPayload> packets,String id) {
        return packets.stream().anyMatch(p -> p instanceof TriggerEventPayload t && id.equals(t.eventId()));
    }
    private static long session(List<CustomPacketPayload> packets,String id) {
        return packets.stream().filter(p -> p instanceof TriggerEventPayload t && id.equals(t.eventId()))
                .map(p -> ((TriggerEventPayload)p).sessionId()).findFirst().orElseThrow();
    }
    private static BlockPos anchor(List<CustomPacketPayload> packets,String name) {
        var a = packets.stream().filter(p -> p instanceof CutsceneAnchorPayload t && name.equals(t.name()))
                .map(CutsceneAnchorPayload.class::cast).findFirst().orElseThrow(() -> new AssertionError("Missing "+name));
        return BlockPos.containing(a.x(),a.y(),a.z());
    }
}
