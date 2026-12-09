package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class FarmerProposalService {
    enum Offer {
        RING, BOUQUET, BREAKUP;

        static Offer held(ItemStack stack) {
            if (stack.is(ModItems.WEDDING_RING.get())) return RING;
            if (stack.is(ModItems.BOUQUET.get())) return BOUQUET;
            if (stack.is(ModItems.WILTED_BOUQUET.get())) return BREAKUP;
            return null;
        }
    }

    private record Proposal(UUID token, UUID sender, UUID target, Offer offer, int slot, ItemStack gift, boolean sent) {}
    private static final Map<UUID, Proposal> pending = ServerScopedState.track("FarmerProposalService.pending", new HashMap<>());

    private FarmerProposalService() {}

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer a)
                || !(event.getTarget() instanceof ServerPlayer b) || a == b || !available(a, b)) return;
        var offer = Offer.held(a.getMainHandItem());
        if (offer == null) {
            if (a.getMainHandItem().isEmpty() && !pending.containsKey(a.getUUID())
                    && !pending.containsKey(b.getUUID()) && FarmerKiss.tryKiss(a, b)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        var data = NpcFriendshipDataManager.get(a.serverLevel());
        if (pending.containsKey(a.getUUID())) return;
        if (pending.containsKey(b.getUUID())) {
            message(a, "Proposal_PlayerBusy", b);
            return;
        }
        if (!eligible(data, a.getUUID(), b.getUUID(), offer)) {
            if (offer == Offer.RING) message(a, "AskedToMarry_NotSingle", data.hasCommitment(a.getUUID()) ? a : b);
            else a.displayClientMessage(Component.translatable("stardewcraft.bouquet.meaningless", PlayerDisplayName.get(b)), true);
            return;
        }
        var p = new Proposal(UUID.randomUUID(), a.getUUID(), b.getUUID(), offer, a.getInventory().selected,
                a.getMainHandItem().copyWithCount(1), false);
        reserve(p);
        var text = offer == Offer.RING ? original("AskToMarry", b)
                : Component.translatable("stardewcraft.family." + (offer == Offer.BOUQUET ? "date" : "breakup"), PlayerDisplayName.get(b));
        FarmerProposalWindow.open(a, p.token, text, false);
    }

    private static boolean available(ServerPlayer a, ServerPlayer b) {
        return a != null && b != null && a.isAlive() && b.isAlive() && !a.isSpectator() && !b.isSpectator()
                && !a.isSleeping() && !b.isSleeping() && a.level() == b.level() && PortEntities.canInteractWithEntity(a, b, 0)
                && !ActiveFestivalHandlers.isParticipant(a) && !ActiveFestivalHandlers.isParticipant(b)
                && !ServerCutsceneTracker.isActive(a.getUUID()) && !ServerCutsceneTracker.isActive(b.getUUID());
    }

    static boolean eligible(NpcFriendshipDataManager data, UUID a, UUID b, Offer offer) {
        if (a.equals(b)) return false;
        var relation = data.farmers().between(a, b);
        if (offer == Offer.BREAKUP) return relation != null && !relation.married();
        return !data.hasCommitment(a) && !data.hasCommitment(b) && (offer == Offer.RING || relation == null);
    }

    private static void reserve(Proposal p) {
        pending.put(p.sender, p);
        pending.put(p.target, p);
    }

    static void answer(ServerPlayer player, UUID token, boolean yes) {
        answer(player, token, yes ? FarmerProposalWindow.Reply.ACCEPT : FarmerProposalWindow.Reply.DECLINE);
    }

    static void answer(ServerPlayer player, UUID token, FarmerProposalWindow.Reply reply) {
        boolean yes = reply == FarmerProposalWindow.Reply.ACCEPT;
        var p = pending.get(player.getUUID());
        if (p == null || !p.token.equals(token)) {
            if (FamilyNight.answerProposal(player,token,reply)) return;
            if (!MarriageMemoryShrine.answer(player, token, yes) && !ChildrenShrine.answer(player,token,yes))
                MarriageRegister.answer(player, token, yes);
            return;
        }
        boolean sender = player.getUUID().equals(p.sender);
        if (!sender && !p.sent || sender && p.sent && yes) return;
        var server = player.server;
        var a = server.getPlayerList().getPlayer(p.sender);
        var b = server.getPlayerList().getPlayer(p.target);
        if (!stillValid(a, b, p)) {
            close(server, p);
            return;
        }
        if (!yes) {
            Component notice = sender && p.sent && reply == FarmerProposalWindow.Reply.DECLINE
                    ? Component.translatable("stardewcraft.family.proposal_withdrawn", PlayerDisplayName.get(a)) : Component.empty();
            close(server, p, notice);
            if (!sender && p.offer == Offer.RING)
                message(a, reply == FarmerProposalWindow.Reply.BUSY ? "Proposal_PlayerBusy" : "AskedToMarry_Rejected", b);
            return;
        }
        var data = NpcFriendshipDataManager.get(a.serverLevel());
        if (!eligible(data, p.sender, p.target, p.offer)) {
            close(server, p);
            if (p.offer == Offer.RING) message(a, "AskedToMarry_NotSingle", data.hasCommitment(p.target) ? b : a);
            return;
        }
        if (sender && p.offer != Offer.BREAKUP) {
            reserve(new Proposal(p.token, p.sender, p.target, p.offer, p.slot, p.gift, true));
            FarmerProposalWindow.open(a, p.token, Component.translatable("message.stardewcraft.festival.flower_dance.proposal_pending"), true);
            FarmerProposalWindow.invite(b, p.token, p.offer == Offer.RING ? original("AskedToMarry", a)
                    : Component.translatable("stardewcraft.family.date_offer", PlayerDisplayName.get(a)));
            return;
        }
        close(server, p);
        var held = a.getMainHandItem();
        if (p.offer == Offer.RING) {
            var ring = p.gift.copy();
            ItemEntity overflow = null;
            if (b.getInventory().getSlotWithRemainingSpace(ring) < 0 && b.getInventory().getFreeSlot() < 0) {
                overflow = new ItemEntity(b.serverLevel(), b.getX(), b.getY() + .12, b.getZ(), ring);
                overflow.setDefaultPickUpDelay();
                if (!b.serverLevel().addFreshEntity(overflow)) return;
            }
            if (!data.farmers().engage(p.sender, p.target, NpcMarriage.nextWeddingDay(a))) {
                if (overflow != null) overflow.discard();
                return;
            }
            held.shrink(1);
            if (overflow == null) b.getInventory().add(ring);
            message(a, "AskedToMarry_Accepted", b);
            ObjectDialogueService.show(b, "stardewcraft.family.wedding_arranged");
            server.getPlayerList().broadcastSystemMessage(Component.translatable("stardewcraft.marriage.chat_engaged",
                    PlayerDisplayName.get(b), PlayerDisplayName.get(a)), false);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(b, new EmoteBroadcastPayload(b.getId(), 20));
        } else {
            boolean dating = p.offer == Offer.BOUQUET;
            if (!(dating ? data.farmers().date(p.sender, p.target) : data.farmers().breakUp(p.sender, p.target))) return;
            held.shrink(1);
            server.getPlayerList().broadcastSystemMessage(Component.translatable(dating
                    ? "stardewcraft.bouquet.chat_dating" : "stardewcraft.bouquet.chat_breakup",
                    PlayerDisplayName.get(a), PlayerDisplayName.get(b)), false);
        }
        a.inventoryMenu.broadcastChanges();
        b.inventoryMenu.broadcastChanges();
        FarmerSocialOverview.send(a);
        FarmerSocialOverview.send(b);
    }

    private static boolean stillValid(ServerPlayer a, ServerPlayer b, Proposal p) {
        return available(a, b) && a.getInventory().selected == p.slot
                && ItemStack.isSameItemSameTags(a.getMainHandItem(), p.gift);
    }

    private static Component original(String key, ServerPlayer subject) {
        String gender = PlayerDataManager.getPlayerData(subject).isMale() ? ".male" : ".female";
        return Component.translatable("stardewcraft.family." + key.toLowerCase(java.util.Locale.ROOT) + gender, PlayerDisplayName.get(subject));
    }

    private static void message(ServerPlayer to, String key, ServerPlayer subject) {
        ObjectDialogueService.show(to, original(key, subject));
    }

    private static void close(MinecraftServer server, Proposal p) {
        close(server, p, Component.empty());
    }

    private static void close(MinecraftServer server, Proposal p, Component recipientNotice) {
        pending.remove(p.sender, p);
        pending.remove(p.target, p);
        FarmerProposalWindow.close(server.getPlayerList().getPlayer(p.sender), p.token);
        if (p.sent) FarmerProposalWindow.close(server.getPlayerList().getPlayer(p.target), p.token, recipientNotice);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FamilyNight.left(player);
            var p = pending.get(player.getUUID());
            if (p != null) close(player.server, p);
        }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (pending.isEmpty() || event.getServer().getTickCount() % 10 != 0) return;
        var server = event.getServer();
        for (var p : java.util.Set.copyOf(pending.values()))
            if (!stillValid(server.getPlayerList().getPlayer(p.sender), server.getPlayerList().getPlayer(p.target), p)) close(server, p);
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent event) { pending.clear(); }
}
