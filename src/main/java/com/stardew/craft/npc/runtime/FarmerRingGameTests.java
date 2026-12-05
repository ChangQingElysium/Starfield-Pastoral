package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class FarmerRingGameTests {
    @GameTest(batch = "farmer_offers_ring_to_another_farmer", templateNamespace="stardewcraft_farmhouse_exterior", template="empty")
    @SuppressWarnings("unchecked")
    public static void farmerOffersRingToAnotherFarmer(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        var server = level.getServer();
        var outgoing = new ArrayList<CustomPacketPayload>();
        var incoming = new ArrayList<CustomPacketPayload>();
        var announcements = new ArrayList<Component>();
        var sender = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(),"River",outgoing::add);
        var receiver = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Rain",incoming::add);
        var observer = new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"Sky")) {
            @Override public void sendSystemMessage(Component message, boolean overlay) { announcements.add(message); }
        };
        var field = PlayerList.class.getDeclaredField("playersByUUID");
        field.setAccessible(true);
        var lookup = (Map<UUID,ServerPlayer>)field.get(server.getPlayerList());
        field = PlayerList.class.getDeclaredField("players");
        field.setAccessible(true);
        var online = (List<ServerPlayer>)field.get(server.getPlayerList());
        var time = StardewTimeManager.get();
        int year=time.getCurrentYear(), season=time.getCurrentSeason(), day=time.getCurrentDay();
        var friends = NpcFriendshipDataManager.get(level);
        var pairs = friends.farmers();
        var ring = ModItems.WEDDING_RING.get().getDefaultInstance();
        PortItemData.set(ring, DataComponents.CUSTOM_NAME,Component.literal("Spring rain"));
        var site = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(1,2,1)));
        sender.setPos(site);
        receiver.setPos(site.add(1,0,0));
        observer.setPos(site.add(0,0,1));
        lookup.put(sender.getUUID(),sender);
        lookup.put(receiver.getUUID(),receiver);
        online.add(observer);
        try {
            time.setCurrentYear(1); time.setCurrentSeason(0); time.setCurrentDay(10);
            sender.setItemInHand(InteractionHand.MAIN_HAND,ring.copy());
            receiver.setItemInHand(InteractionHand.MAIN_HAND,ModItems.WEDDING_RING.get().getDefaultInstance());
            var token = offer(h,sender,receiver,outgoing,incoming);
            int receiverPackets = incoming.size();
            var reverse = new PlayerInteractEvent.EntityInteract(receiver,InteractionHand.MAIN_HAND,sender);
            FarmerProposalService.interact(reverse);
            h.assertTrue(reverse.isCanceled() && incoming.size()==receiverPackets,"Crossed offers preserve the first question");
            receiver.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            FarmerProposalService.answer(receiver,token,FarmerProposalWindow.Reply.BUSY);
            h.assertTrue(notice(outgoing,"proposal_playerbusy") && !notice(outgoing,"askedtomarry_rejected"),"Busy menu has its own response");
            token = offer(h,sender,receiver,outgoing,incoming);
            FarmerProposalService.answer(receiver,token,false);
            h.assertTrue(notice(outgoing,"askedtomarry_rejected") && pairs.commitment(sender.getUUID())==null,"Explicit refusal");
            token = offer(h,sender,receiver,outgoing,incoming);
            FarmerProposalService.answer(sender,token,false);
            FarmerProposalService.answer(receiver,token,true);
            h.assertTrue(incoming.stream().anyMatch(p -> p instanceof FarmerProposalWindow.Window w && !w.open()
                    && w.text().getContents() instanceof TranslatableContents t && t.getKey().equals("stardewcraft.family.proposal_withdrawn"))
                    && sender.getMainHandItem().getCount()==1,"Withdrawal wins over stale acceptance");

            token = offer(h,sender,receiver,outgoing,incoming);
            var substitute = ring.copy();
            PortItemData.set(substitute, DataComponents.CUSTOM_NAME, Component.literal("Different ring"));
            sender.setItemInHand(InteractionHand.MAIN_HAND,substitute);
            FarmerProposalService.answer(receiver,token,true);
            h.assertTrue(pairs.commitment(sender.getUUID())==null && receiver.getInventory().countItem(ring.getItem())==0,"Replacing ring in the same slot cancels");
            sender.setItemInHand(InteractionHand.MAIN_HAND,ring.copy());

            token = offer(h,sender,receiver,outgoing,incoming);
            friends.getOrCreate(receiver.getUUID(),"penny").addPoints(2500,2749);
            h.assertTrue(friends.engage(receiver.getUUID(),"penny",14),"Intervening NPC engagement");
            FarmerProposalService.answer(receiver,token,true);
            h.assertTrue(notice(outgoing,"askedtomarry_notsingle") && pairs.commitment(sender.getUUID())==null,"Only the first commitment survives");
            friends.clearPlayer(receiver.getUUID());

            token = offer(h,sender,receiver,outgoing,incoming);
            FarmerProposalService.logout(new PlayerEvent.PlayerLoggedOutEvent(receiver));
            var reconnected = MarriageHouseholdGameTests.recordingPlayer(level,receiver.getUUID(),"Rain",incoming::add);
            reconnected.setPos(receiver.position());
            receiver = reconnected;
            lookup.put(receiver.getUUID(),receiver);
            level.addNewPlayer(receiver);
            var fresh = offer(h,sender,receiver,outgoing,incoming);
            FarmerProposalService.answer(receiver,token,true);
            FarmerProposalService.answer(observer,fresh,true);
            h.assertTrue(pairs.commitment(sender.getUUID())==null && !fresh.equals(token),"Old session and third party cannot accept");
            for (int i=0; i<receiver.getInventory().items.size(); i++)
                receiver.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
            FarmerProposalService.answer(receiver,fresh,true);
            FarmerProposalService.answer(receiver,fresh,true);
            var pair = pairs.between(sender.getUUID(),receiver.getUUID());
            h.assertTrue(pair!=null && pair.proposer().equals(sender.getUUID()) && pair.weddingDay()==14 && !pair.married(),
                    "Direct ring proposal on Spring 10 skips Egg Festival on Spring 13");
            h.assertTrue(notice(incoming,"wedding_arranged") && notice(outgoing,"askedtomarry_accepted"),"Both personal confirmations");
            h.assertTrue(incoming.stream().filter(EmoteBroadcastPayload.class::isInstance).map(EmoteBroadcastPayload.class::cast)
                    .anyMatch(p -> p.entityId()==reconnected.getId() && p.baseIndex()==20),"Recipient's heart");
            h.assertTrue(announcements.stream().filter(m -> m.getContents() instanceof TranslatableContents t
                    && t.getKey().equals("stardewcraft.marriage.chat_engaged")).count()==1,"One public announcement to the third farmer");
            var drops = level.getEntitiesOfClass(ItemEntity.class,receiver.getBoundingBox().inflate(2),
                    drop -> ItemStack.isSameItemSameTags(drop.getItem(),ring));
            h.assertTrue(drops.size()==1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount()==1 && sender.getMainHandItem().isEmpty()
                    && receiver.getInventory().countItem(ring.getItem())==0,"One named ring at the recipient's feet, nothing removed from their full bag");
            com.stardew.craft.port.PortJava.getFirst(drops).discard();
            var saved = NpcFriendshipDataManager.load(friends.save(new CompoundTag()),level.registryAccess());
            h.assertTrue(pair.equals(saved.farmers().commitment(receiver.getUUID())),"Proposer, recipient and festival-adjusted date survive reload");
            pairs.breakUp(sender.getUUID(),receiver.getUUID());
            receiver.getInventory().setItem(3,ItemStack.EMPTY);
            sender.setItemInHand(InteractionHand.MAIN_HAND,ring.copy());
            fresh = offer(h,sender,receiver,outgoing,incoming);
            FarmerProposalService.answer(receiver,fresh,true);
            h.assertTrue(ItemStack.isSameItemSameTags(receiver.getInventory().getItem(3),ring) && sender.getMainHandItem().isEmpty(),"Free slot receives the exact named ring");
            online.add(sender);
            online.add(receiver);
            try {
                var guestId = observer.getUUID();
                friends.getOrCreate(guestId,"krobus").addPoints(3000,3749);
                h.assertTrue(friends.engage(guestId,"krobus",14),"Observer has a pending roommate");
                var calendar = com.stardew.craft.network.payload.WeddingCalendarPayload.forViewer(observer);
                h.assertTrue(calendar.equals(com.stardew.craft.network.payload.WeddingCalendarPayload.forViewer(sender))
                        && calendar.weddings().size()==1,"The couple and guest see one wedding, without a roommate ceremony");
                var entry = com.stardew.craft.port.PortJava.getFirst(calendar.weddings());
                h.assertTrue(entry.day()==14 && entry.playerPartner()
                        && entry.farmer().equals(com.stardew.craft.player.PlayerDisplayName.get(sender))
                        && entry.partnerName().equals(com.stardew.craft.player.PlayerDisplayName.get(receiver)),"Show both farmer names");
                online.remove(receiver);
                lookup.remove(receiver.getUUID());
                h.assertTrue(com.stardew.craft.network.payload.WeddingCalendarPayload.forViewer(observer).weddings().isEmpty(),"Offline partner hides wedding");
                lookup.put(receiver.getUUID(),receiver);
                online.add(receiver);
                time.setCurrentDay(18);
                h.assertTrue(com.stardew.craft.port.PortJava.getFirst(com.stardew.craft.network.payload.WeddingCalendarPayload.forViewer(observer).weddings()).day()==19,"Overdue pair appears tomorrow");
                time.setCurrentDay(28);
                h.assertTrue(com.stardew.craft.network.payload.WeddingCalendarPayload.forViewer(observer).weddings().isEmpty(),"Next season stays off this page");
                time.setCurrentDay(14);
                h.assertTrue(pairs.finish(sender.getUUID(),14)
                        && com.stardew.craft.network.payload.WeddingCalendarPayload.forViewer(observer).weddings().isEmpty(),"Completed ceremony leaves calendar");
                StardewCraft.LOGGER.info("[WEDDING-CALENDAR] Passed couple and guest, reconnect, overdue date, season boundary and roommate exclusion");
            } finally {
                friends.clearPlayer(observer.getUUID());
                online.remove(sender); online.remove(receiver);
            }
            StardewCraft.LOGGER.info("[FARMER-RING] Busy, refusal, withdrawal, item replacement, competing NPC, reconnect and stale replies verified. Both free-slot and full-bag acceptance transferred one named ring. Spring 10 scheduled Spring 14; both notices, heart, public announcement and saved pair verified.");
            h.succeed();
        } finally {
            FarmerProposalService.logout(new PlayerEvent.PlayerLoggedOutEvent(sender));
            pairs.breakUp(sender.getUUID(),receiver.getUUID());
            friends.clearPlayer(receiver.getUUID());
            lookup.remove(sender.getUUID()); lookup.remove(receiver.getUUID());
            online.remove(observer);
            if (level.players().contains(receiver)) level.removePlayerImmediately(receiver,Entity.RemovalReason.DISCARDED);
            time.setCurrentYear(year); time.setCurrentSeason(season); time.setCurrentDay(day);
        }
    }

    private static UUID offer(GameTestHelper h, ServerPlayer sender, ServerPlayer target,
                              List<CustomPacketPayload> outbound, List<CustomPacketPayload> inbound) {
        outbound.clear(); inbound.clear();
        var click = new PlayerInteractEvent.EntityInteract(sender,InteractionHand.MAIN_HAND,target);
        FarmerProposalService.interact(click);
        h.assertTrue(click.isCanceled(),"Ring interaction recognized");
        var question = outbound.stream().filter(FarmerProposalWindow.Window.class::isInstance)
                .map(FarmerProposalWindow.Window.class::cast).filter(p -> p.open() && !p.waiting()).findFirst().orElseThrow();
        FarmerProposalService.answer(sender,question.token(),true);
        h.assertTrue(inbound.stream().anyMatch(p -> p instanceof FarmerProposalWindow.Window w
                && w.open() && w.incoming() && !w.waiting() && w.token().equals(question.token())),"Recipient sees their question");
        return question.token();
    }

    private static boolean notice(List<CustomPacketPayload> packets, String key) {
        return packets.stream().filter(OpenObjectDialoguePayload.class::isInstance)
                .map(OpenObjectDialoguePayload.class::cast).flatMap(p -> p.messages().stream())
                .anyMatch(m -> m.getContents() instanceof TranslatableContents t &&
                        (t.getKey().equals("stardewcraft.family."+key) || t.getKey().startsWith("stardewcraft.family."+key+".")));
    }
}
