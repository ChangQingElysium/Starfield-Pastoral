package com.stardew.craft.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.joja.JojaCDService;
import com.stardew.craft.joja.MorrisService;
import com.stardew.craft.joja.network.JojaPurchaseResultPayload;
import com.stardew.craft.joja.network.OpenJojaCDMenuPayload;
import com.stardew.craft.network.payload.AnswerNpcQuestionPayload;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.npc.runtime.NpcQuestionAuthority;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.money.SharedMoneyService;
import com.stardew.craft.time.StardewTimeManager;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the real question callback and persisted next-day membership, without a client. */
@GameTestHolder("stardewcraft_joja_membership")
@PrefixGameTestTemplate(false)
public final class JojaMembershipGameTests {
    private static final String PREFIX = "stardewcraft.npc.morris.";

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void tourAndDoorStayWithFarmAfterTransfer(GameTestHelper helper) {
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get();
        try (var host = new Reader(helper, 0, false); var successor = new Reader(helper, 0, false);
             var other = new Reader(helper, 0, false)) {
            var first = host.player.getUUID();
            var next = successor.player.getUUID();
            var foreign = other.player.getUUID();
            farms.createFarm(first, "Host", "Tour", com.stardew.craft.farm.FarmType.STANDARD);
            farms.createFarm(foreign, "Other", "Elsewhere", com.stardew.craft.farm.FarmType.STANDARD);
            var owner = first;
            try {
                com.stardew.craft.cutscene.server.EventSeenData.get(helper.getLevel()).markSeen(first, "611439");
                helper.assertTrue(farms.transferFarm(first, next, "Successor"), "Could not transfer farm");
                owner = next;
                helper.assertTrue(CCStoryFlags.farmHasFlag(next, CCStoryFlags.CC_DOOR_UNLOCKED), "Transferred door locked");
                successor.openInvitation();
                helper.assertTrue(successor.dialogue().translateKey().endsWith("_membership"), "New owner lost the tour");
                farms.removeMember(next, first);
                helper.assertTrue(farms.addMember(foreign, first), "Could not change farm");
                helper.assertTrue(!CCStoryFlags.farmHasFlag(foreign, CCStoryFlags.CC_DOOR_UNLOCKED), "Visitor unlocked another farm");
                helper.assertTrue(!com.stardew.craft.communitycenter.state.FarmTownHistory.toured(first), "Personal event leaked to new town");
            } finally {
                farms.deleteFarm(owner);
                farms.deleteFarm(foreign);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void membershipRequiresTourAndCurrentOwner(GameTestHelper helper) {
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get();
        var seen = com.stardew.craft.cutscene.server.EventSeenData.get(helper.getLevel());
        try (var owner = new Reader(helper, 20000); var mate = new Reader(helper, 20000, false)) {
            var id = mate.player.getUUID();
            mate.openInvitation();
            helper.assertTrue(List.of(PREFIX + "first_greeting", PREFIX + "weekend_greeting").contains(mate.dialogue().translateKey()),
                    "Before the tour Morris should only greet the farmer");
            seen.markSeen(id, "611439");
            mate.interact();
            mate.answer(MorrisService.NODE_JOIN_YES);
            farms.createFarm(owner.player.getUUID(), "Host", "Membership", com.stardew.craft.farm.FarmType.STANDARD);
            try {
                helper.assertTrue(farms.addMember(owner.player.getUUID(), id), "Could not join farm");
                int balance = mate.money();
                mate.answer(MorrisService.NODE_SIGNUP_YES);
                helper.assertTrue(mate.money() == balance && !CCStoryFlags.farmHasOrWillHave(mate.player, CCStoryFlags.JOJA_MEMBER),
                        "Stale confirmation enrolled the new farm");
                mate.interact();
                helper.assertTrue(mate.dialogue().translateKey().endsWith("second_player"), "Farmhand received an offer");
            } finally {
                farms.deleteFarm(owner.player.getUUID());
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void confirmationSurvivesThenMembershipOpensDevelopmentForm(GameTestHelper helper) {
        try (var reader = new Reader(helper, 20000)) {
            reader.interact();
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "greeting"), "First meeting skipped greeting");
            reader.interact();
            reader.answer(MorrisService.NODE_JOIN_YES);
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "signup_confirm"), "Invitation did not open confirmation");
            helper.assertTrue(reader.money() == 20000, "Invitation charged before confirmation");
            reader.answer(MorrisService.NODE_SIGNUP_YES);
            helper.assertTrue(reader.money() == 15000, "Second confirmation was rejected: membership did not charge exactly 5000g");
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "signed_up"), "Signup acknowledgement missing");
            helper.assertTrue(reader.data().hasMailFlagForTomorrow(CCStoryFlags.JOJA_MEMBER), "Membership was not queued");
            helper.assertTrue(!reader.data().hasMailFlag(CCStoryFlags.JOJA_MEMBER), "Membership activated before next day");
            reader.interact();
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "come_back_later"), "Same-day interaction offers another membership");
            helper.assertTrue(reader.money() == 15000, "Same-day interaction charged again");

            int today = StardewTimeManager.get().getAbsoluteDay();
            var restored = PlayerStardewData.fromNBT(reader.data().toNBT(helper.getLevel().registryAccess()),
                    reader.player.getUUID(), helper.getLevel().registryAccess());
            PlayerDataManager.get().savePlayerData(reader.player.getUUID(), restored);
            restored.deliverTomorrowMail(today);
            helper.assertTrue(!CCStoryFlags.isJojaMember(reader.player), "Reload activates membership on purchase day");
            restored.deliverTomorrowMail(today + 1);
            helper.assertTrue(CCStoryFlags.isJojaMember(reader.player), "Saved pending membership did not activate next day");
            reader.interact();
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "cd_form_offer"), "Member cannot access development offer");
            reader.answer(MorrisService.NODE_CD_YES);
            var form = reader.last(OpenJojaCDMenuPayload.class);
            helper.assertTrue(form != null && form.money() == 15000 && form.completedMask() == 0, "Development form did not open");
            JojaCDService.handlePurchase(reader.player, 1);
            helper.assertTrue(reader.money() == 0, "Boiler-room project did not charge vanilla 15000g");
            helper.assertTrue(reader.data().hasMailFlagForTomorrow(CCStoryFlags.JOJA_BOILER_ROOM)
                    && reader.data().hasMailFlagForTomorrow(CCStoryFlags.CC_BOILER_ROOM), "Project did not queue both next-day flags");
            helper.assertTrue(reader.last(JojaPurchaseResultPayload.class).resultCode() == 0, "Development purchase failed");
            JojaCDService.handleClose(reader.player, true);
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "cd_confirm"), "Purchase close acknowledgement missing");
            reader.interact();
            helper.assertTrue(reader.dialogue().translateKey().equals(PREFIX + "processing"), "Pending project should be processing");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void eitherDeclineClosesWithoutCharging(GameTestHelper helper) {
        for (boolean reachConfirmation : List.of(false, true)) {
            try (var reader = new Reader(helper, 5000)) {
                reader.openInvitation();
                if (reachConfirmation) reader.answer(MorrisService.NODE_JOIN_YES);
                reader.answer(MorrisService.NODE_DISMISS);
                helper.assertTrue(reader.money() == 5000, "Declining charged money");
                helper.assertTrue(!reader.data().hasMailFlagForTomorrow(CCStoryFlags.JOJA_MEMBER), "Declining scheduled membership");
                // The lock count is shared by every conversation with Morris, including parallel tests in this batch.
                helper.assertTrue(!NpcInteractionService.isInNpcDialogue(reader.player), "Decline retained dialogue lock");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void insufficientFundsGiveFeedbackAndCanRetry(GameTestHelper helper) {
        try (var reader = new Reader(helper, 4999)) {
            reader.openInvitation();
            reader.answer(MorrisService.NODE_JOIN_YES);
            reader.answer(MorrisService.NODE_SIGNUP_YES);
            helper.assertTrue(reader.money() == 4999, "Insufficient funds changed balance");
            helper.assertTrue(!reader.data().hasMailFlagForTomorrow(CCStoryFlags.JOJA_MEMBER), "Insufficient funds scheduled membership");
            var message = reader.last(OpenObjectDialoguePayload.class);
            helper.assertTrue(message != null && !message.messages().isEmpty(), "Insufficient funds were silently ignored");
            SharedMoneyService.setMoney(reader.player, 5000);
            reader.openInvitation();
            reader.answer(MorrisService.NODE_JOIN_YES);
            reader.answer(MorrisService.NODE_SIGNUP_YES);
            helper.assertTrue(reader.money() == 0 && reader.data().hasMailFlagForTomorrow(CCStoryFlags.JOJA_MEMBER),
                    "Retry with exactly 5000g failed");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void membershipAfterFiveDonationsStillInvitesCrew(GameTestHelper helper) {
        try (var buyer = new Reader(helper, 5000); var mate = new Reader(helper, 0)) {
            var farms = com.stardew.craft.farm.FarmInstanceRegistry.get();
            UUID owner = buyer.player.getUUID();
            farms.createFarm(owner, "Buyer", "Donations", com.stardew.craft.farm.FarmType.STANDARD);
            try {
                helper.assertTrue(farms.addMember(owner, mate.player.getUUID()), "Missing farmhand");
                SharedMoneyService.setMoney(buyer.player, 5000);
                for (int i = 0; i < 5; i++)
                    CCStoryFlags.addFarmFlag(buyer.player, CCStoryFlags.jojaButtonToCcFlag(i));
                buyer.openInvitation();
                buyer.answer(MorrisService.NODE_JOIN_YES);
                buyer.answer(MorrisService.NODE_SIGNUP_YES);
                helper.assertTrue(buyer.money() == 0, "Did not sign up");
                int today = StardewTimeManager.get().getAbsoluteDay();
                String letter = com.stardew.craft.gingerisland.WillyInvitation.LETTER;
                com.stardew.craft.gingerisland.WillyInvitation.deliverIfDue(mate.player, today);
                helper.assertTrue(!mate.data().getMailbox().contains(letter), "Invitation arrived before membership");
                com.stardew.craft.gingerisland.WillyInvitation.deliverIfDue(mate.player, today + 1);
                helper.assertTrue(mate.data().getMailbox().contains(letter), "No invitation without a final Joja purchase");
            } finally {
                farms.deleteFarm(owner);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void continuationStillRejectsForgedClosedAndReplayedAnswers(GameTestHelper helper) {
        try (var reader = new Reader(helper, 10000)) {
            reader.openInvitation();
            reader.send("morris", MorrisService.NODE_SIGNUP_YES, -1, "-1");
            reader.send("wizard", MorrisService.NODE_JOIN_YES, -1, "-1");
            reader.send("morris", MorrisService.NODE_JOIN_YES, 10000, "-1");
            helper.assertTrue(reader.money() == 10000 && reader.dialogue().translateKey().endsWith("membership"),
                    "Forged response bypassed invitation");
            reader.answer(MorrisService.NODE_JOIN_YES);
            reader.send("morris", MorrisService.NODE_JOIN_YES, -1, "-1");
            NpcInteractionService.handleDialogueClosed(reader.player, "morris");
            reader.send("morris", MorrisService.NODE_SIGNUP_YES, -1, "-1");
            helper.assertTrue(reader.money() == 10000, "Closed response charged money");
            reader.openInvitation();
            reader.answer(MorrisService.NODE_JOIN_YES);
            reader.answer(MorrisService.NODE_SIGNUP_YES);
            reader.send("morris", MorrisService.NODE_SIGNUP_YES, -1, "-1");
            helper.assertTrue(reader.money() == 5000 && reader.data().hasMailFlagForTomorrow(CCStoryFlags.JOJA_MEMBER),
                    "Confirmation replay was charged or valid confirmation was rejected");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void cinemaOfferAndNextDayOrderAreSharedOncePerFarm(GameTestHelper helper) {
        try (var buyer = new Reader(helper, 499_999); var mate = new Reader(helper, 500_000);
             var outsider = new Reader(helper, 500_000)) {
            var farms = com.stardew.craft.farm.FarmInstanceRegistry.get();
            var owner = buyer.player.getUUID();
            farms.createFarm(owner, "Buyer", "Cinema", com.stardew.craft.farm.FarmType.STANDARD);
            var seen = com.stardew.craft.cutscene.server.EventSeenData.get(helper.getLevel());
            try {
                helper.assertTrue(farms.addMember(owner, mate.player.getUUID()), "Farmhand setup failed");
                CCStoryFlags.addFarmFlag(buyer.player, CCStoryFlags.JOJA_MEMBER);
                for (int index = 0; index < 5; index++)
                    CCStoryFlags.addFarmFlag(buyer.player, CCStoryFlags.jojaButtonToCcFlag(index));
                seen.markSeen(mate.player.getUUID(), "502261");
                buyer.interact();
                helper.assertTrue(buyer.dialogue().translateKey().equals(PREFIX + "cd_form_offer"), "Another farmer's ceremony unlocked the quote");
                buyer.send("morris", MorrisService.NODE_THEATER_YES, -1, "-1");
                helper.assertTrue(buyer.money() == 499_999, "Unsolicited cinema purchase accepted");
                seen.markSeen(owner, "502261");
                buyer.interact();
                buyer.answer(MorrisService.NODE_DISMISS);
                helper.assertTrue(!CCStoryFlags.farmHasOrWillHave(buyer.player, CCStoryFlags.CC_MOVIE_THEATER), "Decline queued construction");
                buyer.interact();
                buyer.answer(MorrisService.NODE_THEATER_YES);
                helper.assertTrue(buyer.money() == 499_999 && buyer.last(OpenObjectDialoguePayload.class) != null
                        && !CCStoryFlags.farmHasOrWillHave(buyer.player, CCStoryFlags.CC_MOVIE_THEATER), "Insufficient funds failed");
                SharedMoneyService.setMoney(buyer.player, 500_000);
                buyer.interact();
                mate.interact();
                buyer.answer(MorrisService.NODE_THEATER_YES);
                helper.assertTrue(buyer.money() == 0 && buyer.dialogue().translateKey().endsWith("theater_bought"), "Exact-price purchase failed");
                mate.answer(MorrisService.NODE_THEATER_YES);
                helper.assertTrue(mate.money() == 500_000 && mate.dialogue().translateKey().endsWith("no_more_cd"), "Stale offer charged twice");
                var progress = com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get();
                int today = StardewTimeManager.get().getAbsoluteDay();
                var record = progress.getAddonData(mate.player.getUUID(), CCStoryFlags.CINEMA_RECORD);
                helper.assertTrue(record != null && record.getInt("BuildDay") == today + 1 && !record.hasUUID("Donor"), "Wrong farm build record");
                for (var reader : List.of(buyer, mate)) {
                    var restored = PlayerStardewData.fromNBT(reader.data().toNBT(helper.getLevel().registryAccess()),
                            reader.player.getUUID(), helper.getLevel().registryAccess());
                    PlayerDataManager.get().savePlayerData(reader.player.getUUID(), restored);
                    restored.deliverTomorrowMail(today);
                    for (var flag : List.of(CCStoryFlags.CC_MOVIE_THEATER, CCStoryFlags.CC_MOVIE_THEATER_JOJA))
                        helper.assertTrue(!restored.hasMailFlag(flag) && restored.hasMailFlagForTomorrow(flag), "Order lost or delivered early: " + flag);
                    restored.deliverTomorrowMail(today + 1);
                    helper.assertTrue(restored.hasMailFlag(CCStoryFlags.CC_MOVIE_THEATER) && restored.hasMailFlag(CCStoryFlags.CC_MOVIE_THEATER_JOJA), "Cinema did not open next day");
                }
                mate.interact();
                helper.assertTrue(mate.dialogue().translateKey().endsWith("no_more_cd"), "Morris offered completed cinema again");
                helper.assertTrue(!CCStoryFlags.farmHasOrWillHave(outsider.player, CCStoryFlags.CC_MOVIE_THEATER)
                        && progress.getAddonData(outsider.player.getUUID(), CCStoryFlags.CINEMA_RECORD) == null, "Cinema leaked to another farm");
            } finally {
                seen.clearSeen(owner);
                seen.clearSeen(mate.player.getUUID());
                farms.deleteFarm(owner);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void allShippedMorrisChoicesMatchServerAuthority(GameTestHelper helper) {
        try (var reader = new Reader(helper, 5000)) {
            for (String language : List.of("de_de", "en_us", "es_es", "fr_fr", "hu_hu", "it_it",
                    "ja_jp", "ko_kr", "pt_br", "ru_ru", "tr_tr", "zh_cn")) {
                var translations = translations(language);
                for (String page : List.of("first_membership", "weekend_membership", "signup_confirm", "cd_form_offer", "cd_form_offer_female", "theater_offer")) {
                    String key = PREFIX + page;
                    var choices = NpcQuestionAuthority.parse(translations.get(key).getAsString());
                    helper.assertTrue(choices.size() == 2, language + " / " + page + " must contain Yes/No");
                    for (var choice : choices) {
                        NpcQuestionAuthority.open(reader.player, "morris", key);
                        helper.assertTrue(NpcQuestionAuthority.consume(reader.player, "morris", choice.id(), choice.points(), choice.next()) != null,
                                language + " / " + page + " has an unauthorized answer");
                    }
                }
            }
        }
        helper.succeed();
    }

    private static JsonObject translations(String language) {
        String path = "assets/stardewcraft/lang/" + language + ".json";
        try (var stream = JojaMembershipGameTests.class.getClassLoader().getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_joja_membership", template = "ring_utilities")
    public static void cinemaGuestCanOnlyAcceptOneTicketWithinEachFarm(GameTestHelper helper) {
        var clock = com.stardew.craft.time.StardewTimeManager.get();
        int day = clock.getCurrentDay(), time = clock.getCurrentTime();
        var level = helper.getLevel();
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get();
        var data = com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level);
        var ticket = com.stardew.craft.item.ModItems.MOVIE_TICKET.get();
        var hand = net.minecraft.world.InteractionHand.OFF_HAND;
        try (var owner = new Reader(helper, 0); var mate = new Reader(helper, 0); var other = new Reader(helper, 0)) {
            farms.createFarm(owner.player.getUUID(), "Host", "Tickets", com.stardew.craft.farm.FarmType.STANDARD);
            farms.createFarm(other.player.getUUID(), "Guest", "Other farm", com.stardew.craft.farm.FarmType.STANDARD);
            try {
                helper.assertTrue(farms.addMember(owner.player.getUUID(), mate.player.getUUID()), "Farmhand must share the invitation ledger");
                clock.setCurrentDay(4);
                clock.setCurrentTime(720);
                var opening = new net.minecraft.nbt.CompoundTag();
                opening.putInt("BuildDay", clock.getAbsoluteDay());
                for (var p : List.of(owner.player, other.player)) data.putAddonData(p.getUUID(), CCStoryFlags.CINEMA_RECORD, opening);
                owner.morris.setNpcId("alex");
                for (var p : List.of(owner.player, mate.player, other.player)) {
                    com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level).getOrCreate(p.getUUID(), "alex");
                    p.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ticket, 2));
                    com.stardew.craft.communitycenter.CinemaInvitations.offer(p, owner.morris, "alex", hand);
                }
                helper.assertTrue(owner.player.getItemInHand(hand).getCount() == 1 && mate.player.getItemInHand(hand).getCount() == 2,
                        "Only the first member pays for a shared guest");
                helper.assertTrue(other.player.getItemInHand(hand).getCount() == 1, "A different farm can invite the same guest");
                clock.setCurrentDay(5);
                com.stardew.craft.communitycenter.CinemaInvitations.offer(mate.player, owner.morris, "alex", hand);
                helper.assertTrue(mate.player.getItemInHand(hand).getCount() == 1, "Yesterday's reservation must expire");
            } finally {
                farms.deleteFarm(owner.player.getUUID());
                farms.deleteFarm(other.player.getUUID());
            }
        } finally {
            clock.setCurrentDay(day);
            clock.setCurrentTime(time);
        }
        helper.succeed();
    }

    private static final class Reader implements AutoCloseable {
        final ServerPlayer player;
        final StardewNpcEntity morris;
        final List<CustomPacketPayload> packets = new ArrayList<>();

        Reader(GameTestHelper helper, int money) {
            this(helper, money, true);
        }

        Reader(GameTestHelper helper, int money, boolean toured) {
            var level = helper.getLevel();
            player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "JojaReader"),
                    ClientInformation.createDefault());
            player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override public void send(Packet<?> packet) {
                    if (packet instanceof ClientboundCustomPayloadPacket custom) packets.add(custom.payload());
                }
            };
            SharedMoneyService.setMoney(player, money);
            if (toured) com.stardew.craft.cutscene.server.EventSeenData.get(level).markSeen(player.getUUID(), "lewis_cc_tour");
            morris = new StardewNpcEntity(ModEntities.STARDEW_NPC.get(), level);
            morris.setNpcId("morris");
            morris.setNoAi(true);
        }

        PlayerStardewData data() { return PlayerDataManager.getPlayerData(player); }
        int money() { return PlayerStardewDataAPI.getMoney(player); }
        void interact() { NpcInteractionService.onInteract(player, morris, InteractionHand.MAIN_HAND); }
        void openInvitation() {
            data().addMailFlag(CCStoryFlags.JOJA_GREETING);
            interact();
        }
        OpenNpcDialogueScreenPayload dialogue() { return last(OpenNpcDialogueScreenPayload.class); }
        <T extends CustomPacketPayload> T last(Class<T> type) {
            for (int i = packets.size() - 1; i >= 0; i--) if (type.isInstance(packets.get(i))) return type.cast(packets.get(i));
            return null;
        }
        void answer(String next) {
            String text = translations("en_us").get(dialogue().translateKey()).getAsString();
            var answer = NpcQuestionAuthority.parse(text).stream().filter(choice -> choice.next().equals(next)).findFirst().orElseThrow();
            send("morris", answer.next(), answer.points(), answer.id());
        }
        void send(String npc, String next, int points, String id) {
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                AnswerNpcQuestionPayload.STREAM_CODEC.encode(buffer, new AnswerNpcQuestionPayload(npc, next, points, id));
                var decoded = AnswerNpcQuestionPayload.STREAM_CODEC.decode(buffer);
                NpcInteractionService.handleClientQuestionAnswer(player, decoded.npcId(), decoded.nextDialogueNode(),
                        decoded.friendshipDelta(), decoded.answerId());
            } finally {
                buffer.release();
            }
        }
        @Override public void close() {
            com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel()).clearSeen(player.getUUID());
            NpcInteractionService.onPlayerLogout(player);
            JojaCDService.handleClose(player, false);
            PlayerDataManager.get().removePlayerData(player.getUUID());
        }
    }
}
