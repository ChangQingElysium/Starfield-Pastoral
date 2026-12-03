package com.stardew.craft.festival.desert;

import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.quest.FishingQuest;
import com.stardew.craft.quest.ItemDeliveryQuest;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.quest.StardewQuest;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class DesertFestivalWillyFishingService {
    public static final String TARGET_ID = "desert_festival_willy_challenge";
    public static final String MARKER_TAG = "sdv_festival_marker:desert_willy_challenge";
    public static final BlockPos INTERACTION_POS = DesertFestivalMap.tile(14, 14).above(1);

    private static final BlockPos BOARD_MIN = DesertFestivalMap.tile(14, 14);
    private static final BlockPos BOARD_MAX = DesertFestivalMap.tile(15, 14).above(1);

    public static final String QUEST_ID = "98765";

    private static final String CONTEXT = "willy_fishing";
    private static final String YES_ID = "yes";
    private static final String LAST_ACCEPTED_DATE_STAT = "desertFestivalWillyFishingQuestDate";
    private static final String LAST_ACCEPTED_DAY_STAT = "desertFestivalWillyFishingQuestFestivalDay";

    private DesertFestivalWillyFishingService() {
    }

    public static void openChallengeBoard(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!DesertFestivalService.canReachInteraction(player, BOARD_MIN, BOARD_MAX)) {
            return;
        }
        int currentDate = currentDateKey();
        if (PlayerStardewDataAPI.getStat(player, LAST_ACCEPTED_DATE_STAT) == currentDate) {
            return;
        }
        int festivalDay = currentFestivalDay();
        sendQuestion(player, Component.translatable("stardewcraft.desert_festival.willy.offer." + festivalDay), List.of(
            response(YES_ID, Component.translatable("stardewcraft.desert_festival.willy.accept"), player),
            response("no", Component.translatable("stardewcraft.desert_festival.willy.decline"), player)
        ));
    }

    public static void handleQuestionResponse(ServerPlayer player, String context, int offeredDay, String choiceId) {
        if (player == null || !CONTEXT.equals(context) || !YES_ID.equals(choiceId) || offeredDay != currentFestivalDay()) {
            return;
        }
        acceptChallenge(player);
    }

    public static boolean tryCompleteFishingReport(ServerPlayer player, StardewNpcEntity npc, String npcId) {
        if (npc == null || player == null || !"willy".equalsIgnoreCase(npcId)) {
            return false;
        }
        FishingQuest quest = findReadyFishingQuest(player);
        if (quest == null) {
            return false;
        }
        int festivalDay = PlayerStardewDataAPI.getStat(player, LAST_ACCEPTED_DAY_STAT);
        QuestManager.of(player).completeActiveQuest(quest.getId(), player);
        int points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), npcId);
        npc.facePlayerTemporarily(player, 60, () -> NpcInteractionService.sendDialoguePacket(
                player, npcId, returnKey(festivalDay), points));
        return true;
    }

    public static boolean canCompleteFishingReport(ServerPlayer player, String npcId) {
        return player != null && "willy".equalsIgnoreCase(npcId) && findReadyFishingQuest(player) != null;
    }

    public static void awardFestivalEggs(ServerPlayer player) {
        if (PlayerStardewDataAPI.getStat(player, LAST_ACCEPTED_DATE_STAT) == currentDateKey()
                && DesertFestivalService.isFestivalDay()
                && FestivalService.isPassiveVenuePresent(player.serverLevel(), DesertFestivalService.FESTIVAL_ID)) {
            DesertFestivalService.giveEggs(player, rewardEggs(currentFestivalDay()));
        }
    }

    public static boolean shouldForceGoldenBobberTreasure(ServerPlayer player) {
        if (player == null || !DesertFestivalService.isFestivalDay() || currentFestivalDay() != 3) {
            return false;
        }
        QuestManager manager = QuestManager.of(player);
        if (manager == null || !(manager.getQuest(QUEST_ID) instanceof ItemDeliveryQuest quest)) {
            return false;
        }
        if (!quest.isAccepted() || quest.isCompleted() || quest.isDestroy()) {
            return false;
        }
        return PlayerStardewDataAPI.getStat(player, LAST_ACCEPTED_DATE_STAT) == currentDateKey()
            && player.getInventory().countItem(ModItems.GOLDEN_BOBBER.get()) <= 0;
    }

    private static void acceptChallenge(ServerPlayer player) {
        if (!DesertFestivalService.canReachInteraction(player, BOARD_MIN, BOARD_MAX)) {
            return;
        }
        QuestManager manager = QuestManager.of(player);
        if (manager == null) return;
        var stale = manager.getQuest(QUEST_ID);
        if (stale != null && PlayerStardewDataAPI.getStat(player, LAST_ACCEPTED_DATE_STAT) != currentDateKey()) {
            manager.removeQuest(QUEST_ID, player);
        }
        if (manager.hasQuest(QUEST_ID) || PlayerStardewDataAPI.getStat(player, LAST_ACCEPTED_DATE_STAT) == currentDateKey()) {
            return;
        }
        int festivalDay = currentFestivalDay();
        StardewQuest quest = festivalDay == 3 ? createGoldenBobberQuest() : createFishingQuest(festivalDay);
        quest.setId(QUEST_ID);
        quest.setDayQuestAccepted(currentDateKey());
        quest.setDaysLeft(1);
        quest.setCanBeCancelled(false);
        manager.acceptQuest(quest, player);
        PlayerStardewDataAPI.setStat(player, LAST_ACCEPTED_DATE_STAT, currentDateKey());
        PlayerStardewDataAPI.setStat(player, LAST_ACCEPTED_DAY_STAT, festivalDay);
    }

    private static FishingQuest createFishingQuest(int festivalDay) {
        boolean dayOne = festivalDay == 1;
        String itemId = dayOne ? "stardewcraft:sandfish" : "stardewcraft:scorpion_carp";
        String itemKey = dayOne ? "item.stardewcraft.sandfish" : "item.stardewcraft.scorpion_carp";
        int count = dayOne ? 3 : 1;
        FishingQuest quest = new FishingQuest();
        quest.setTargetNpc("willy");
        quest.setItemId(itemId);
        quest.setNumberToFish(count);
        quest.setReward(0);
        quest.setLocalizedTitle("stardewcraft.desert_festival.willy.challenge.title");
        quest.setLocalizedDescription("stardewcraft.desert_festival.willy.challenge.description." + festivalDay);
        quest.setLocalizedObjective("stardewcraft.quest.fishing.objective", Integer.toString(count), itemKey);
        return quest;
    }

    private static ItemDeliveryQuest createGoldenBobberQuest() {
        ItemDeliveryQuest quest = new ItemDeliveryQuest();
        quest.setTargetNpc("willy");
        quest.setItemId("stardewcraft:golden_bobber");
        quest.setNumber(1);
        quest.setTargetMessage("stardewcraft.desert_festival.willy.challenge.return.3");
        quest.setLocalizedTitle("stardewcraft.desert_festival.willy.challenge.title");
        quest.setLocalizedDescription("stardewcraft.desert_festival.willy.challenge.description.3");
        quest.setLocalizedObjective("stardewcraft.desert_festival.willy.golden_bobber");
        return quest;
    }

    private static FishingQuest findReadyFishingQuest(ServerPlayer player) {
        QuestManager manager = QuestManager.of(player);
        if (manager == null || !(manager.getQuest(QUEST_ID) instanceof FishingQuest quest)) {
            return null;
        }
        if (!quest.isAccepted() || quest.isCompleted() || quest.isDestroy()) {
            return null;
        }
        return quest.getNumberFished() >= quest.getNumberToFish() ? quest : null;
    }

    private static int currentFestivalDay() {
        return Math.max(1, Math.min(3, FestivalService.getDayOfPassiveFestival(DesertFestivalService.FESTIVAL_ID)));
    }

    private static int currentDateKey() {
        StardewTimeManager time = StardewTimeManager.get();
        return time == null ? 0 : time.getAbsoluteDay();
    }

    private static int rewardEggs(int festivalDay) {
        return switch (festivalDay) {
            case 1 -> 25;
            case 2 -> 50;
            default -> 30;
        };
    }

    private static String returnKey(int festivalDay) {
        return "stardewcraft.desert_festival.willy.challenge.return." + Math.max(1, Math.min(3, festivalDay));
    }

    private static void sendQuestion(ServerPlayer player, Component question, List<OpenDesertFestivalQuestionPayload.ResponseOption> responses) {
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            CONTEXT,
            currentFestivalDay(),
            "",
            Component.Serializer.toJson(question, player.registryAccess()),
            responses
        ));
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(String id, Component label, ServerPlayer player) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(id, Component.Serializer.toJson(label, player.registryAccess()));
    }

}
