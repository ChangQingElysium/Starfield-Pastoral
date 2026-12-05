package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WoodlandMemorialBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class AbigailWoodlandGameTests {
    @GameTest(batch = "woodland_rescue_and_personal_inscription", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=500)
    public static void woodlandRescueAndPersonalInscription(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var site = WoodlandMemorialBlock.SITE;
        var id = WoodlandMemorialBlock.EVENT;
        var clock = StardewTimeManager.get();
        var originalTime = clock.getCurrentTime();
        var packets = new ArrayList<CustomPacketPayload>();
        var visitorPackets = new ArrayList<CustomPacketPayload>();
        var spouse = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"WoodlandSpouse",packets::add);
        var visitor = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"WoodlandGuest",visitorPackets::add);
        var friendships = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var rel = friendships.getOrCreate(spouse.getUUID(),"abigail");
        var before = level.getBlockState(site);
        var above = level.getBlockState(site.above());
        try {
            h.assertTrue(level.getBlockState(site.below()).isFaceSturdy(level,site.below(),Direction.UP),"Generated map supports the memorial");
            spouse.setPos(-132.5,68,-167.5);
            visitor.setPos(spouse.position());
            rel.addPoints(3499,3749);
            h.assertTrue(friendships.engage(spouse.getUUID(),"abigail",clock.getAbsoluteDay())
                    && friendships.finishWedding(spouse.getUUID(),clock.getAbsoluteDay()), "Marriage");
            clock.setCurrentTime(370);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"3499 points");
            rel.addPoints(1,3749);
            clock.setCurrentTime(360);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"Before 06:10");
            clock.setCurrentTime(1030);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"After 17:00");
            clock.setCurrentTime(1020);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(visitor,id),"Public visitor cannot start rescue");
            spouse.setPos(-100.5,68,-167.5);
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"Outside Backwoods");
            spouse.setPos(visitor.position());
            level.setBlockAndUpdate(site.above(),Blocks.CHEST.defaultBlockState());
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"Occupied site postpones");
            h.assertTrue(level.getBlockState(site).equals(before) && level.getBlockState(site.above()).is(Blocks.CHEST),"Preserves both cells");
            level.setBlockAndUpdate(site.above(),above);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"17:00 natural Backwoods entry");
            h.assertTrue(seen.hasWorldState("golemGrave") && !seen.hasSeen(spouse.getUUID(),id),"World changes at scene start");
            h.assertTrue(level.getBlockState(site).is(ModBlocks.WOODLAND_MEMORIAL.get())
                    && level.getBlockState(site.above()).is(ModBlocks.WOODLAND_MEMORIAL.get()),"Shared two-part map object");
            read(spouse,false);
            read(visitor,true);
            h.assertFalse(packets.stream().anyMatch(OpenObjectDialoguePayload.class::isInstance)
                    || visitorPackets.stream().anyMatch(OpenObjectDialoguePayload.class::isInstance),"Unseen players cannot read");
            var session = start(packets,id);
            var ctx = MarriageRecoveryGameTests.context(spouse);
            var commands = EventRegistry.getById(id).rawCommands();
            for (int i=0; i<commands.size(); i++) {
                var command=commands.get(i);
                if (command.get("cmd").getAsString().equals("queue_npc_dialogue"))
                    CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(id,session,i,"queue_npc_dialogue",
                            "abigail:event.abigail.rescue.after"),ctx);
            }
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(id,session,false),ctx);
            h.assertTrue(NpcDialogueEventData.get(spouse.server).peekQueuedDialogue(spouse.getUUID(),"abigail")
                    .equals("event.abigail.rescue.after"),"Normal conversation receives her sword line");
            read(visitor,false);
            read(spouse,false);
            read(spouse,true);
            h.assertTrue(visitorPackets.stream().noneMatch(OpenObjectDialoguePayload.class::isInstance),"World unlock does not leak inscription");
            var reads=packets.stream().filter(OpenObjectDialoguePayload.class::isInstance).map(OpenObjectDialoguePayload.class::cast).toList();
            h.assertTrue(reads.size()==2 && reads.stream().allMatch(r -> r.messages().size()==2),"Both cells open the two original pages");
            h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"Cannot repeat");
            var save=seen.save(new net.minecraft.nbt.CompoundTag());
            save.remove("WorldStates");
            h.assertTrue(EventSeenData.load(save,level.registryAccess()).hasWorldState("golemGrave"),"Old personal record restores shared state");
            seen.clearSeen(spouse.getUUID(),id);
            packets.clear();
            NpcDialogueEventData.get(spouse.server).clearQueuedDialogue(spouse.getUUID(),"abigail");
            clock.setCurrentTime(370);
            h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(spouse,id),"06:10 inclusive");
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(id,start(packets,id),true),ctx);
            h.assertTrue(seen.hasSeen(spouse.getUUID(),"6963327") && NpcDialogueEventData.get(spouse.server)
                    .peekQueuedDialogue(spouse.getUUID(),"abigail").isEmpty(),"Skip retains memorial without end dialogue");
            com.stardew.craft.StardewCraft.LOGGER.info("[ABIGAIL-RESCUE] Passed source time, marriage, location, collision retry, public marker, private two-page reads, skip, next talk, legacy save");
            h.succeed();
        } finally {
            ServerCutsceneTracker.clear(spouse);
            friendships.clearPlayer(spouse.getUUID());
            level.setBlockAndUpdate(site,before);
            level.setBlockAndUpdate(site.above(),above);
            clock.setCurrentTime(originalTime);
        }
    }

    private static long start(java.util.List<CustomPacketPayload> packets,String event) {
        return packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(p -> p.eventId().equals(event)).findFirst().orElseThrow().sessionId();
    }

    private static void read(ServerPlayer player,boolean upper) {
        var pos=upper? WoodlandMemorialBlock.SITE.above():WoodlandMemorialBlock.SITE;
        PortBlockInteraction.stateUseWithoutItem(player.level().getBlockState(pos), player.level(),player,
                new BlockHitResult(pos.getCenter(),Direction.SOUTH,pos,false));
    }
}
