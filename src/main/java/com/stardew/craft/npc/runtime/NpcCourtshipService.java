package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcDialogueText.*;
import static com.stardew.craft.npc.runtime.NpcQuestDelivery.*;
import static com.stardew.craft.npc.runtime.NpcInteractionService.*;
import static com.stardew.craft.npc.runtime.NpcGiftRules.*;

import com.google.gson.JsonObject;
import com.stardew.craft.api.v1.npc.StardewNpcGifts;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.npc.data.NpcCapabilityProfile;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.data.NpcDialoguePart;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pendant, roommate and bouquet offers with their acceptance and refusal lines.
 * Moved verbatim out of {@link NpcInteractionService} (docs/refactor-roadmap-2026-12.md, step 2a).
 */
final class NpcCourtshipService {
    private NpcCourtshipService() {
    }

    public static boolean canBuyBouquet(ServerPlayer player) {
        var friendships = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForPlayer(player.getUUID());
        return friendships.entrySet().stream().anyMatch(entry ->
                entry.getValue() >= 8 * POINTS_PER_HEART && isDatableNpc(entry.getKey()));
    }


    static boolean isDatableNpc(String npcId) {
        NpcCapabilityProfile profile = NpcDataRegistry.capabilities().get(npcId);
        return com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(definition -> definition.profile().datable())
                .orElse(profile != null && profile.datable());
    }


    static boolean isProposalPendant(ItemStack held, String npcId) {
        return held.is(ModItems.MERMAIDS_PENDANT.get())
                || ("krobus".equals(npcId) && held.is(ModItems.VOID_GHOST_PENDANT.get()));
    }


    static String roommateRefusal(ServerPlayer player) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var id = player.getUUID();
        if ("krobus".equals(data.committedPartner(id))) return "RejectRoommateProposal_AlreadyAccepted";
        if (data.isClaimed("krobus")) return "RejectRoommateProposal_NpcWithSomeoneElse";
        if (data.hasCommitment(id)) return "RejectRoommateProposal_PlayerWithSomeoneElse";
        var state = data.get(id, "krobus");
        if (state == null || state.points() < 2500) return "RejectRoommateProposal_LowFriendship";
        return NpcMarriage.hasUpgradedHome(player) ? null : "RejectRoommateProposal_SmallHouse";
    }


    static GiftProcessResult offerRoommatePendant(ServerPlayer player, ItemStack held, String npcId,
                                                         NpcFriendshipDataManager.FriendshipState state) {
        var gift = held.copy();
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var home = NpcMarriage.proposalHome(player);
        String reason = roommateRefusal(player);
        if (reason != null) return GiftProcessResult.rejected(
                relationshipLine(dialogueSheet(player, npcId), reason, "RejectRoommateProposal", null),
                gift, StardewNpcGifts.Status.REJECTED_RELATIONSHIP, state.points());
        if (home == null || !data.engage(player.getUUID(), npcId, NpcMarriage.nextWeddingDay(player), home.getInstanceId()))
            return GiftProcessResult.rejected(null, gift, StardewNpcGifts.Status.REJECTED_RELATIONSHIP, state.points());
        var topics = NpcDialogueEventData.get(player.server);
        topics.replaceCurrentDialogue(player.getUUID(), npcId, "stardewcraft.marriage.krobus0");
        topics.removeRelationshipTopic(player.getUUID(), datingTopic(npcId));
        state.clearDeferredDailyDialogue();
        int before = state.points();
        state.addPoints(1, getMaxFriendshipPointsFor(npcId, state));
        held.shrink(1);
        return new GiftProcessResult("stardewcraft.marriage.krobus_accept", gift, StardewNpcGifts.Status.RELATIONSHIP_CHANGED,
                null, "", false, state.points() - before, state.points());
    }


    static GiftProcessResult offerPendant(ServerPlayer player, ItemStack held, String npcId,
                                                  NpcFriendshipDataManager.FriendshipState state) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        int before = state.points();
        var gift = held.copy();
        boolean accepted = false;
        String reply;
        var sheet = dialogueSheet(player, npcId);
        var partner = data.committedPartner(player.getUUID());
        boolean male = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(def -> def.profile().gender() == 0).orElse(true);
        var home = NpcMarriage.proposalHome(player);
        boolean objectRefusal = false;
        if (npcId.equals(partner)) {
            reply = relationshipLine(sheet, "RejectMermaidPendant_AlreadyAccepted_" + (state.isMarried() ? "Married" : "Engaged"),
                    "RejectMermaidPendant_AlreadyAccepted", null);
        } else if (data.hasCommitment(player.getUUID())) {
            boolean married = data.marriedPartnerKey(player.getUUID()) != null;
            int line = (married ? 3967 : 3965) + player.getRandom().nextInt(2);
            reply = relationshipLine(sheet, "RejectMermaidPendant_PlayerWithSomeoneElse", "RejectMermaidPendant", pendantLine(line, male));
        } else if (!isDatableNpc(npcId) || data.isClaimed(npcId) || state.isDivorced() || before < 1500) {
            objectRefusal = player.getRandom().nextBoolean();
            String key = !isDatableNpc(npcId) ? "NotDatable" : state.isDivorced() ? "Divorced"
                    : data.isClaimed(npcId) ? "NpcWithSomeoneElse" : "Under8Hearts";
            reply = relationshipLine(sheet, "RejectMermaidPendant_" + key, "RejectMermaidPendant",
                    male ? "stardewcraft.marriage.unavailable" : pendantLine(3970, false));
        } else if (before < 2500) {
            boolean again = state.wasProposalRejected();
            int line = (again ? 3974 : 3972) + player.getRandom().nextInt(2);
            reply = relationshipLine(sheet, "RejectMermaidPendant_Under10Hearts", again ? "RejectMermaidPendant" : null,
                    pendantLine(line, male));
            if (again) reply = relationshipLine(sheet, "RejectMermaidPendant_Under10Hearts_AskedAgain", null, reply);
            state.rejectProposal(getMaxFriendshipPointsFor(npcId, state));
        } else if (home == null) {
            objectRefusal = player.getRandom().nextBoolean();
            reply = relationshipLine(sheet, "RejectMermaidPendant_NeedHouseUpgrade", "RejectMermaidPendant",
                    "stardewcraft.marriage.need_home");
        } else {
            accepted = data.engage(player.getUUID(), npcId, NpcMarriage.nextWeddingDay(player), home.getInstanceId());
            reply = accepted ? "stardewcraft.marriage.accept" : "stardewcraft.marriage.unavailable";
            if (accepted) {
                if (player.server.isDedicatedServer() || player.server.getPlayerCount() > 1) {
                    var display = com.stardew.craft.api.v1.npc.StardewNpcDisplays.resolve(npcId);
                    var name = display == null ? Component.literal(npcId) : Component.translatable(display.nameTranslationKey());
                    player.server.getPlayerList().broadcastSystemMessage(Component.translatable(
                            "stardewcraft.marriage.chat_engaged", com.stardew.craft.player.PlayerDisplayName.get(player), name), false);
                }
                state.addPoints(1, getMaxFriendshipPointsFor(npcId, state));
                var topics = NpcDialogueEventData.get(player.server);
                // engagementResponse clears CurrentDialogue before pushing the fiancé's first personal line.
                topics.replaceCurrentDialogue(player.getUUID(),npcId,engagementDialogue(sheet,0));
                state.clearDeferredDailyDialogue();
                topics.removeRelationshipTopic(player.getUUID(), datingTopic(npcId));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
        }
        if (objectRefusal) {
            var display = com.stardew.craft.api.v1.npc.StardewNpcDisplays.resolve(npcId);
            var name = display == null ? Component.literal(npcId) : Component.translatable(display.nameTranslationKey());
            PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(Component.translatable("stardewcraft.marriage.declined", name)));
            reply = null;
        }
        return new GiftProcessResult(reply, gift, accepted ? StardewNpcGifts.Status.RELATIONSHIP_CHANGED
                : StardewNpcGifts.Status.REJECTED_RELATIONSHIP, null, "", false, state.points() - before, state.points());
    }


    static String relationshipLine(JsonObject sheet, String key, String alternate, String fallback) {
        String reply = resolveDialogueTextByKey(sheet, key, currentDayKey());
        if (reply == null && alternate != null) reply = resolveDialogueTextByKey(sheet, alternate, currentDayKey());
        return reply == null ? fallback : reply;
    }


    static String pendantLine(int line, boolean male) {
        return switch (line) {
            case 3972 -> "stardewcraft.marriage.need_home";
            case 3973 -> "stardewcraft.marriage.low";
            case 3974 -> "stardewcraft.marriage.again";
            case 3965, 3966, 3968, 3975 -> "stardewcraft.marriage.line_" + line + (male ? "_male" : "_female");
            default -> "stardewcraft.marriage.line_" + line;
        };
    }


    static GiftProcessResult offerBouquet(ServerPlayer player, net.minecraft.world.entity.Entity npc,
                                                  ItemStack held, String npcId, NpcFriendshipDataManager.FriendshipState state) {
        boolean wilted = held.is(ModItems.WILTED_BOUQUET.get());
        boolean datable = isDatableNpc(npcId);
        boolean claimed = NpcFriendshipDataManager.get(player.serverLevel()).isClaimed(npcId);
        boolean accepted = datable && !state.isDivorced() && (wilted
                ? state.isDating() && !state.isMarried()
                : !claimed && !state.isDating() && state.points() >= 2000);
        int before = state.points();
        var gift = held.copy();
        var sheet = dialogueSheet(player, npcId);
        Component name = npc.getName();
        String dialogue = null;
        String notice = null;

        if (accepted) {
            var topics = NpcDialogueEventData.get(player.server);
            String topic = datingTopic(npcId);
            int emote = 20;
            if (wilted) {
                state.endDating();
                topics.replaceCurrentDialogue(player.getUUID(), npcId, null);
                state.clearDeferredDailyDialogue();
                topics.removeRelationshipTopic(player.getUUID(), topic);
                dialogue = resolveDialogueTextByKey(sheet, "breakUp", currentDayKey());
                player.displayClientMessage(Component.translatable("stardewcraft.bouquet.ended", name), true);
                emote = switch (npcId) {
                    case "maru", "haley" -> 12;
                    case "shane", "alex" -> -1;
                    default -> 28;
                };
            } else {
                state.beginDating();
                state.addPoints(BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), 25),
                        getMaxFriendshipPointsFor(npcId, state));
                topics.activate(player.getUUID(), topic);
                topics.activate(player.getUUID(), "dating");
                dialogue = bouquetReply(player, npcId, sheet, "AcceptBouquet", null, 3962);
                if (dialogue.startsWith("stardewcraft.bouquet.line_")) {
                    var first = new NpcDialoguePart(dialogue, 0, 2);
                    topics.queueDialogue(player.getUUID(), npcId, first.next().reference());
                    dialogue = first.reference();
                }
            }
            if (!player.getAbilities().instabuild) held.shrink(1);
            if (emote >= 0) PacketDistributor.sendToPlayersTrackingEntity(npc, new EmoteBroadcastPayload(npc.getId(), emote));
            if (player.server.isDedicatedServer() || player.server.getPlayerCount() > 1) {
                String key = wilted ? "stardewcraft.bouquet.chat_breakup" : "stardewcraft.bouquet.chat_dating";
                player.server.getPlayerList().broadcastSystemMessage(Component.translatable(key,
                        com.stardew.craft.player.PlayerDisplayName.get(player), name), false);
            }
        } else if (wilted) {
            notice = "stardewcraft.bouquet.meaningless";
        } else if ((!datable || claimed && state.weddingDay() == 0) && player.getRandom().nextBoolean()) {
            notice = "stardewcraft.bouquet.cannot_date";
        } else if (!datable || claimed && state.weddingDay() == 0) {
            dialogue = bouquetReply(player, npcId, sheet, datable ? "RejectBouquet_NpcAlreadyMarried" : "RejectBouquet_NotDatable", "RejectBouquet", 3956);
        } else if (state.isDating()) {
            dialogue = resolveDialogueTextByKey(sheet, "RejectBouquet_AlreadyAccepted_" + (state.isMarried() ? "Married" : state.weddingDay() > 0 ? "Engaged" : "Dating"), currentDayKey());
            if (dialogue == null) dialogue = resolveDialogueTextByKey(sheet, "RejectBouquet_AlreadyAccepted", currentDayKey());
            if (dialogue == null) notice = "stardewcraft.bouquet.already_dating";
        } else if (state.isDivorced()) {
            dialogue = relationshipLine(sheet, "RejectBouquet_Divorced", "RejectBouquet", "stardewcraft.bouquet.divorced");
        } else if (before < 1000) {
            dialogue = bouquetReply(player, npcId, sheet, "RejectBouquet_VeryLowHearts", "RejectBouquet", 3958);
        } else {
            dialogue = bouquetReply(player, npcId, sheet, "RejectBouquet_LowHearts", "RejectBouquet", 3960);
        }
        if (notice != null) PacketDistributor.sendToPlayer(player,
                new OpenObjectDialoguePayload(Component.translatable(notice, name)));
        return new GiftProcessResult(dialogue, gift, accepted ? StardewNpcGifts.Status.RELATIONSHIP_CHANGED
                : StardewNpcGifts.Status.REJECTED_RELATIONSHIP, null, "", false, state.points() - before, state.points());
    }


    static String bouquetReply(ServerPlayer player, String npcId, JsonObject sheet, String key,
                                       String alternate, int firstSourceLine) {
        String text = resolveDialogueTextByKey(sheet, key, currentDayKey());
        if (text == null && alternate != null) text = resolveDialogueTextByKey(sheet, alternate, currentDayKey());
        if (text != null) return text;
        int line = firstSourceLine + player.getRandom().nextInt(2);
        boolean gendered = line == 3957 || line == 3959 || line >= 3962;
        int gender = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(definition -> definition.profile().gender()).orElseGet(() -> {
                    var profile = NpcDataRegistry.capabilities().get(npcId);
                    return profile == null ? 0 : profile.gender();
                });
        return "stardewcraft.bouquet.line_" + line + (gendered ? (gender == 0 ? "_male" : "_female") : "");
    }
}
