package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.SleepInteractionHandler;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.MountainBoulder;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.network.overnight.OvernightSettlementPayload;
import com.stardew.craft.network.overnight.OvernightSettlementTracker;
import com.stardew.craft.network.payload.OpenSleepConfirmScreenPayload;
import com.stardew.craft.network.payload.SleepConfirmChoicePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class FamilySettlementGameTest {
    @GameTest(batch="family_shipping",timeoutTicks=1600,templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void familyBeforeShippingFromBed(GameTestHelper h) {
        withNurserySite(h,(level,home) -> verify(h,level,home));
    }

    @GameTest(batch="family_siblings",timeoutTicks=2000,templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void twoChildrenInEachHousehold(GameTestHelper h) {
        withNurserySite(h,(level,home) -> FamilySiblingsGameTest.run(h,level,home));
    }

    @GameTest(batch="family_home_picker",timeoutTicks=1400,templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void residentsChooseTheirHomeAfterLogin(GameTestHelper h) {
        withNurserySite(h,(level,home) -> MarriageHomePickerGameTest.run(h,level,home));
    }

    private static void withNurserySite(GameTestHelper h,java.util.function.BiConsumer<ServerLevel,SpouseResidence> test) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var farm = FarmInstanceRegistry.get(server).createFarm(UUID.randomUUID(),"Parent","Nursery",FarmType.STANDARD);
        var home = SpouseResidence.main(farm);
        var chunks = ChunkPos.rangeClosed(new ChunkPos(home.position(-15,0,-20)),new ChunkPos(home.position(61,0,29)))
                .collect(java.util.stream.Collectors.toSet());
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Load nursery site"))
                .thenExecute(() -> test.accept(level,home)).thenSucceed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(batch="family_paused",timeoutTicks=100,templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void familyWindowWhileFarmPaused(GameTestHelper h) throws ReflectiveOperationException {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var packets = new ArrayList<CustomPacketPayload>();
        var id = UUID.randomUUID();
        var player = MarriageHouseholdGameTests.recordingPlayer(level,id,"Waiting",packets::add);
        var list = PlayerList.class.getDeclaredField("players");
        list.setAccessible(true);
        var online = (List<ServerPlayer>)list.get(server.getPlayerList());
        online.add(player);
        player.tickCount = 7;
        var family = HouseholdChildren.get(server);
        var friends = NpcFriendshipDataManager.get(level);
        var day = StardewTimeManager.get().getAbsoluteDay();
        var house = UUID.randomUUID();
        var token = UUID.randomUUID();
        friends.getOrCreate(id,"harvey").addPoints(3500,3500);
        h.assertTrue(friends.engage(id,"harvey",day,house) && friends.finishWedding(id,day),"Prepare the family");
        family.put(new HouseholdChildren.Birth(token,id,null,"harvey",house,id,day,HouseholdChildren.Stage.ASK,false,false));
        var settlement = new OvernightSettlementPayload(List.of(),List.of());
        OvernightSettlementTracker.storePendingSettlement(player,settlement);
        com.stardew.craft.time.StardewTimePauseService.beginOvernightSettlement(player);
        FamilyNightWindow.sendSettlement(player,settlement);
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(level),"Farm simulation paused");
            checkWindow(h,packets,FamilyNightWindow.Kind.QUESTION);
        }).thenExecute(() -> FamilyNight.answer(player,token,false,""))
          .thenWaitUntil(() -> checkWindow(h,packets,FamilyNightWindow.Kind.RESUME_SETTLEMENT))
          .thenExecute(() -> {
              h.assertTrue(player.tickCount==7 && !family.births.containsKey(token),"Real server ticks advanced both transitions");
              acknowledge(player); online.remove(player); friends.clearPlayer(id);
              StardewCraft.LOGGER.info("[FAMILY-PAUSE] Delivered question and resumed settlement on server ticks while farmer entity tick remained 7");
          }).thenSucceed();
    }

    @SuppressWarnings("unchecked")
    private static void verify(GameTestHelper h, ServerLevel level, SpouseResidence home) {
        var farm = home.farm();
        var server = level.getServer();
        var packets = new ArrayList<CustomPacketPayload>();
        var id = farm.getOwnerUUID();
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,id,"Parent",packets::add);
        List<ServerPlayer> online;
        Map<UUID,ServerPlayer> lookup;
        try {
            var list = PlayerList.class.getDeclaredField("players");
            var index = PlayerList.class.getDeclaredField("playersByUUID");
            list.setAccessible(true); index.setAccessible(true);
            online = (List<ServerPlayer>)list.get(server.getPlayerList());
            lookup = (Map<UUID,ServerPlayer>)index.get(server.getPlayerList());
        } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
        var clock = StardewTimeManager.get();
        int originalDay = clock.getAbsoluteDay(), originalTime = clock.getCurrentTime();
        var family = HouseholdChildren.get(server);
        try {
            prepareNursery(h,level,home,owner);
            // This established parent has already watched the unrelated wake-up scenes.
            // The client can then complete the shipping menu and sleep again on a later date.
            com.stardew.craft.cutscene.server.EventSeenData.get(level).markSeen(id, "pierre_year_one_seed_notice_wake_up");
            farm.finishGrandpaEvaluation();
            PlayerStardewDataAPI.getData(owner).addMailFlag("sawQiPlane");
            var friends = NpcFriendshipDataManager.get(level);
            int wedding = clock.getAbsoluteDay();
            friends.getOrCreate(id,"leah").addPoints(3500,3500);
            h.assertTrue(friends.engage(id,"leah",wedding,farm.getInstanceId()) && friends.finishWedding(id,wedding),"Leah household");
            online.add(owner); lookup.put(id,owner);
            int morning = wedding+7;
            UUID birth = null;
            for (boolean accept : List.of(false,true)) {
                // Keep the deferred delivery night in winter too, clear of a competing crop fairy.
                while (!winningRoll(level,id,morning) || (accept && (morning - 1) % 112 + 15 >= 112)) morning++;
                date(morning-1);
                OvernightSettlementTracker.recordShipping(owner,new ItemStack(Items.APPLE,2),50);
                if (!accept) PlayerStardewDataAPI.addExperience(owner,SkillType.FISHING,100);
                var saved = sleep(h,level,home,owner,packets);
                h.assertTrue(!saved.shippedItems().isEmpty() && (accept || !saved.levelUps().isEmpty()),"Paid shipment and skill result retained");
                checkWindow(h,packets,FamilyNightWindow.Kind.BEFORE_SETTLEMENT);
                var question = checkWindow(h,packets,FamilyNightWindow.Kind.QUESTION);
                if (accept) {
                    // Reconnect with a fresh connection and the still-pending settlement before answering.
                    acknowledge(owner);
                    h.assertTrue(OvernightSettlementTracker.peekPendingSettlement(owner)==saved,"Early wake cannot discard the settlement");
                    FarmerProposalService.logout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(owner));
                    online.remove(owner);
                    owner = MarriageHouseholdGameTests.recordingPlayer(level,id,"Parent",packets::add);
                    online.add(owner); lookup.put(id,owner);
                    owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(11,1,6)));
                    packets.clear();
                    com.stardew.craft.player.PlayerDataEventHandler.onPlayerLogin(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(owner));
                    FamilyNightWindow.ready(owner);
                    h.assertTrue(checkWindow(h,packets,FamilyNightWindow.Kind.QUESTION).id().equals(question.id()),"Replay the same question");
                }
                FamilyNight.answer(owner,question.id(),accept,"");
                FamilyNightWindow.ready(owner);
                FamilyNightWindow.ready(owner);
                checkWindow(h,packets,FamilyNightWindow.Kind.RESUME_SETTLEMENT);
                h.assertTrue(OvernightSettlementTracker.peekPendingSettlement(owner)==saved,"Retain exact settlement until menu acknowledgement");
                if (accept) {
                    birth = question.id();
                    h.assertTrue(family.births.get(birth).day()==morning+14,"Single due date");
                } else h.assertTrue(!family.births.containsKey(question.id()),"Decline creates no due date");
                acknowledge(owner);
                StardewCraft.LOGGER.info("[FAMILY-ORDER] Confirmed household bed, {} on day {}, shipping {}, level-ups {}",accept?"accepted after reconnect":"declined",morning,saved.shippedItems().size(),saved.levelUps().size());
                morning++;
            }
            int due = family.births.get(birth).day();
            date(due-1);
            MountainBoulder.schedule(owner,false);
            var publicNight = sleep(h,level,home,owner,packets);
            h.assertTrue(publicNight.context().boulderScene().equals(MountainBoulder.JUNIMO)
                    && packets.stream().noneMatch(FamilyNightWindow.Window.class::isInstance)
                    && family.births.get(birth).stage()==HouseholdChildren.Stage.EXPECTING,"Public event takes the due night");
            acknowledge(owner);
            sleep(h,level,home,owner,packets);
            h.assertTrue(checkWindow(h,packets,FamilyNightWindow.Kind.NAME).id().equals(birth),"Overdue delivery after public event");
            FamilyNight.answer(owner,birth,true,"River");
            FamilyNightWindow.ready(owner);
            checkWindow(h,packets,FamilyNightWindow.Kind.RESUME_SETTLEMENT);
            h.assertTrue(family.child(birth).birthday()==due+1,"Birthday is the actual delivery day");
            acknowledge(owner);
            friends.get(id,"leah").divorce();
            var partnerPackets = new ArrayList<CustomPacketPayload>();
            var partner = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Spouse",partnerPackets::add);
            h.assertTrue(FarmInstanceRegistry.get(server).addMember(id,partner.getUUID())
                    && friends.farmers().engage(id,partner.getUUID(),due+2) && friends.farmers().finish(id,due+2),"Married farm members");
            lookup.put(partner.getUUID(),partner); online.add(partner);
            try {
                // The first child has reached toddler age. Pick a night when only the owner's roll wins.
                int next = due+60;
                while (!winningRoll(level,id,next) || winningRoll(level,partner.getUUID(),next)) next++;
                date(next-1);
                var bed = FarmhouseInterior.bedAt(level,home);
                var facing = level.getBlockState(bed.block()).getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING);
                packets.clear();
                clickBed(h,partner,bed.block().relative(facing.getCounterClockWise()),partnerPackets);
                h.assertTrue(StardewTimeManager.get().getAbsoluteDay()==next-1,"First sleep vote waits");
                sleep(h,level,home,owner,packets);
                FamilyNightWindow.ready(partner);
                var question = checkWindow(h,packets,FamilyNightWindow.Kind.QUESTION);
                h.assertTrue(partnerPackets.stream().noneMatch(FamilyNightWindow.Window.class::isInstance),
                        "Other spouse has their own settlement; no first question is shown");
                FamilyNight.answer(owner,question.id(),true,"");
                FamilyNightWindow.ready(owner);
                checkWindow(h,packets,FamilyNightWindow.Kind.WAITING);
                FamilyNightWindow.ready(partner);
                h.assertTrue(partnerPackets.stream().noneMatch(FamilyNightWindow.Window.class::isInstance),"Incoming baby invitation waits for open menus");
                acknowledge(partner);
                FamilyNightWindow.ready(partner);
                checkWindow(h,partnerPackets,FamilyNightWindow.Kind.PARTNER_QUESTION);
                FarmerProposalService.answer(partner,question.id(),true);
                FamilyNightWindow.ready(owner);
                checkWindow(h,packets,FamilyNightWindow.Kind.QUESTION_END);
                checkWindow(h,packets,FamilyNightWindow.Kind.RESUME_SETTLEMENT);
                h.assertTrue(family.births.get(question.id()).day()==next+14,"Two bed votes and two consents, one due date");
                acknowledge(owner);
                StardewCraft.LOGGER.info("[FAMILY-ORDER] Couple confirmed both bed lanes on day {}; receiver finished own settlement, answered Baby, sender resumed",next);
            } finally {
                online.remove(partner); lookup.remove(partner.getUUID());
            }
            StardewCraft.LOGGER.info("[FAMILY-ORDER] Public boulder scene on due day {}, named child on {}, then saved",due,due+1);
        } finally {
            online.remove(owner); lookup.remove(id);
            var friendships = NpcFriendshipDataManager.get(level);
            var couple = friendships.farmers().commitment(id);
            if (couple != null) friendships.farmers().divorce(id,couple.other(id));
            friendships.clearPlayer(id);
            family.removeChildren(family.children(home.id()));
            for (var birth : List.copyOf(family.births.values())) if (birth.parent(id)) family.remove(birth.id());
            FarmInstanceRegistry.get(server).deleteFarm(id);
            date(originalDay); clock.setCurrentTime(originalTime);
        }
    }

    static void prepareNursery(GameTestHelper h, ServerLevel level, SpouseResidence home, ServerPlayer owner) {
        var farm = home.farm();
        var server = level.getServer();
        var clock = StardewTimeManager.get();
        h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generate farm");
        farm.markInitialized();
        h.assertTrue(FarmhouseInterior.prepare(level,farm),"Prepare farmhouse");
        var homes = FarmhouseUpgrades.get(server);
        PlayerStardewDataAPI.setMoney(owner,250000);
        for (int slot=0;slot<8;slot++) owner.getInventory().setItem(slot,new ItemStack(ModItems.WOOD_NORMAL.get(),64));
        owner.getInventory().setItem(8,new ItemStack(ModItems.WOOD_HARD.get(),64));
        owner.getInventory().setItem(9,new ItemStack(ModItems.WOOD_HARD.get(),36));
        for (var offer : List.of(FarmhouseUpgrades.Offer.KITCHEN,FarmhouseUpgrades.Offer.ROOMS)) {
            h.assertTrue(homes.purchase(owner,offer)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Order "+offer);
            date(clock.getAbsoluteDay()+3); FarmhouseUpgrades.finishDueOrders(level);
        }
    }

    private static OvernightSettlementPayload sleep(GameTestHelper h, ServerLevel level, SpouseResidence home,
                                                    ServerPlayer player, List<CustomPacketPayload> packets) {
        packets.clear();
        var bed = FarmhouseInterior.bedAt(level,home);
        h.assertTrue(bed!=null,"Furnished double bed");
        clickBed(h,player,bed.block(),packets);
        FamilyNightWindow.ready(player);
        var settlements = packets.stream().filter(OvernightSettlementPayload.class::isInstance).map(OvernightSettlementPayload.class::cast).toList();
        h.assertTrue(settlements.size()==1,"Bed confirmation sent one settlement, got "+settlements.size());
        var pending = OvernightSettlementTracker.peekPendingSettlement(player);
        h.assertTrue(pending != null, "The server retains the settlement that it sends");
        var sentBytes = new com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        var pendingBytes = new com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        try {
            OvernightSettlementPayload.STREAM_CODEC.encode(sentBytes, settlements.get(0));
            OvernightSettlementPayload.STREAM_CODEC.encode(pendingBytes, pending);
            h.assertTrue(sentBytes.equals(pendingBytes), "All transmitted settlement fields match the pending ledger");
        } finally {
            sentBytes.release();
            pendingBytes.release();
        }
        return pending;
    }

    private static void clickBed(GameTestHelper h,ServerPlayer player,net.minecraft.core.BlockPos cell,List<CustomPacketPayload> packets) {
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(cell.south()));
        StardewTimeManager.get().setCurrentTime(1320);
        SleepInteractionHandler.onRightClickBed(new PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,
                cell,new BlockHitResult(cell.getCenter(),Direction.UP,cell,false)));
        h.assertTrue(player.isSleeping() && packets.stream().anyMatch(OpenSleepConfirmScreenPayload.class::isInstance),"Right-click opened the sleep prompt");
        var choice = new SleepConfirmChoicePayload(true,1320);
        SleepConfirmChoicePayload.handle(choice,com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(player.connection.connection, player));
    }

    private static boolean winningRoll(ServerLevel level, UUID player, int day) {
        // Winter on this farm has no crop-fairy reservation competing with the child question.
        return (day-1)%112 >= 84 && StardewDeterministicRandom.createFromDoubles(
                day,level.getSeed()/2L,470124797,player.getLeastSignificantBits(),0).nextDouble()<.05;
    }

    private static FamilyNightWindow.Window checkWindow(GameTestHelper h, List<CustomPacketPayload> packets, FamilyNightWindow.Kind kind) {
        var found = packets.stream().filter(FamilyNightWindow.Window.class::isInstance).map(FamilyNightWindow.Window.class::cast)
                .filter(w -> w.kind()==kind).toList();
        h.assertTrue(found.size()==1,"Expected one "+kind+", got "+found.size());
        return com.stardew.craft.port.PortJava.getFirst(found);
    }

    private static void acknowledge(ServerPlayer p) {
        var wake = new com.stardew.craft.cutscene.network.PlayerWokeUpPayload();
        com.stardew.craft.cutscene.network.PlayerWokeUpPayload.handle(wake,com.stardew.craft.port.internal.network.PortPayloadContext.serverPlay(p.connection.connection, p));
    }

    static void date(int day) {
        var clock = StardewTimeManager.get();
        clock.setCurrentYear(1+(day-1)/112); clock.setCurrentSeason((day-1)/28%4); clock.setCurrentDay(1+(day-1)%28);
    }
}
