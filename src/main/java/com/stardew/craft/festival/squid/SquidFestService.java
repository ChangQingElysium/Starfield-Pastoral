package com.stardew.craft.festival.squid;

import com.stardew.craft.festival.FestivalRegistry;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.FishingFestivalBooths;
import com.stardew.craft.festival.trout.DerbyAttendant;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class SquidFestService {
    public static final String FESTIVAL_ID = "SquidFest";
    public static final String WILLY_NPC_ID = "willy";

    private static final String CONTEXT_BOOTH = "squid_fest_booth";
    private static final String CHOICE_REWARDS = "SquidFestBooth_Rewards";
    private static final String CHOICE_EXPLANATION = "SquidFestBooth_Explanation";
    private static final String CHOICE_LEAVE = "Leave";
    private static final String SQUID_ID = "stardewcraft:squid";
    private static final String CRABBING_BOOK_FLAG = "GotCrabbingBook";


    private SquidFestService() {
    }

    public static boolean isFestivalDay() {
        return FestivalService.isPassiveFestivalDay(FESTIVAL_ID);
    }

    public static boolean isFestivalOpen() {
        return FestivalService.isPassiveFestivalOpen(FESTIVAL_ID);
    }

    public static int forceRefreshNpcSchedules(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
        return NpcSpawnManager.forceNpcToCurrentSchedule(level, WILLY_NPC_ID) ? 1 : 0;
    }

    public static void onFishCaught(ServerPlayer player, ItemStack fish, int numberCaught) {
        if (player == null || fish == null || fish.isEmpty() || numberCaught <= 0 || !FestivalService.isPassiveFestivalDay(FESTIVAL_ID)) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(fish.getItem());
        if (!ResourceLocation.parse(SQUID_ID).equals(id)) {
            return;
        }
        PlayerStardewDataAPI.incrementStat(player, scoreStatKey(activeFestivalDay()), numberCaught);
    }

    public static void handleQuestionResponse(ServerPlayer player, String choiceId) {
        if (player == null || !FishingFestivalBooths.SQUID.atFront(player) || !FishingFestivalBooths.SQUID.canUse(player)) {
            return;
        }
        if (CHOICE_REWARDS.equals(choiceId)) {
            tryClaimRewards(player);
        } else if (CHOICE_EXPLANATION.equals(choiceId)) {
            sendDialogue(player, "stardewcraft.squid_fest.booth.explanation");
        }
    }

    public static void openBoothQuestion(ServerPlayer player) {
        Component question = Component.translatable("stardewcraft.squid_fest.booth.intro");
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            CONTEXT_BOOTH,
            0,
            "",
            Component.Serializer.toJson(question, player.registryAccess()),
            List.of(
                response(CHOICE_REWARDS, Component.translatable("stardewcraft.squid_fest.booth.get_rewards"), player),
                response(CHOICE_EXPLANATION, Component.translatable("stardewcraft.squid_fest.booth.explanation.choice"), player),
                response(CHOICE_LEAVE, Component.translatable("stardewcraft.squid_fest.booth.leave"), player)
            )
        ));
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(String id, Component label, ServerPlayer player) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(id, Component.Serializer.toJson(label, player.registryAccess()));
    }

    private static void tryClaimRewards(ServerPlayer player) {
        StardewTimeManager time = StardewTimeManager.get();
        int year = time.getCurrentYear();
        int festivalDay = activeFestivalDay();
        int[] targets = targetsForDay(festivalDay);
        int score = PlayerStardewDataAPI.getStat(player, scoreStatKey(year, festivalDay));
        PlayerStardewData data = PlayerStardewDataAPI.getData(player);
        if (!data.getSquidFestParcel().isEmpty()) {
            SquidFestRewards.open(player);
            return;
        }
        boolean alreadyGotCrabbingBook = data.hasMailFlag(CRABBING_BOOK_FLAG);

        if (data.hasMailFlag(rewardFlag(year, festivalDay, 3))) {
            sendDialogue(player, "stardewcraft.squid_fest.booth.got_all_rewards_today");
            return;
        }

        List<RewardKey> available = new ArrayList<>();
        boolean alreadyReceivedSomeAvailable = false;
        for (int tier = 0; tier < targets.length; tier++) {
            if (score < targets[tier]) {
                continue;
            }
            String flag = rewardFlag(year, festivalDay, tier);
            if (data.hasMailFlag(flag)) {
                alreadyReceivedSomeAvailable = true;
                continue;
            }
            available.add(new RewardKey(festivalDay, tier));
        }

        if (available.isEmpty()) {
            sendDialogue(player, alreadyReceivedSomeAvailable
                ? "stardewcraft.squid_fest.booth.already_got_available_rewards"
                : "stardewcraft.squid_fest.booth.no_rewards");
            return;
        }

        List<ItemStack> rewards = createRewards(player, available, alreadyGotCrabbingBook);
        if (rewards.isEmpty()) {
            sendDialogue(player, "stardewcraft.squid_fest.booth.no_rewards");
            return;
        }
        SquidFestRewards.pack(player, rewards);
        for (RewardKey key : available) {
            data.addMailFlag(rewardFlag(year, festivalDay, key.tier()));
            if (!alreadyGotCrabbingBook && key.tier() >= 3) {
                data.addMailFlag(CRABBING_BOOK_FLAG);
                alreadyGotCrabbingBook = true;
            }
        }
        SquidFestRewards.open(player);
        DerbyAttendant.SQUID.handOver(player.serverLevel());
        PlayerDataEventHandler.syncPlayerData(player, data);
    }

    private static List<ItemStack> createRewards(ServerPlayer player, List<RewardKey> keys, boolean alreadyGotCrabbingBook) {
        var random = dayRandom(player);
        List<ItemStack> rewards = new ArrayList<>();
        for (RewardKey key : keys) {
            switch (key.day() + "_" + key.tier()) {
                case "12_0" -> rewards.add(new ItemStack(ModItems.DELUXE_BAIT.get(), 20));
                case "12_1" -> {
                    rewards.add(random.nextDouble() < 0.5 ? stackByPath("winter_seeds", 10) : new ItemStack(ModItems.MYSTERY_BOX.get(), 2));
                    rewards.add(stackByPath("dish_o_the_sea", 1));
                }
                case "12_2" -> {
                    rewards.add(new ItemStack(ModItems.PEARL.get()));
                    rewards.add(new ItemStack(ModItems.COFFEE.get(), 3));
                }
                case "12_3" -> {
                    rewards.add(new ItemStack(ModItems.SQUID_KID_PAINTING.get()));
                    addCrabbingBookOrFallback(rewards, alreadyGotCrabbingBook);
                }
                case "13_0" -> rewards.add(new ItemStack(ModItems.TRAP_BOBBER.get()));
                case "13_1" -> {
                    rewards.add(random.nextDouble() < 0.5 ? stackByPath("winter_seeds", 15) : new ItemStack(ModItems.MYSTERY_BOX.get(), 3));
                    rewards.add(stackByPath("dish_o_the_sea", 1));
                }
                case "13_2" -> {
                    rewards.add(new ItemStack(ModItems.TREASURE_CHEST.get()));
                    rewards.add(stackByPath("triple_shot_espresso", 3));
                }
                case "13_3" -> {
                    rewards.add(new ItemStack(ModItems.SQUID_HAT.get()));
                    addCrabbingBookOrFallback(rewards, alreadyGotCrabbingBook);
                }
                default -> {
                }
            }
        }
        return rewards.stream().filter(stack -> !stack.isEmpty()).toList();
    }

    private static void addCrabbingBookOrFallback(List<ItemStack> rewards, boolean alreadyGotCrabbingBook) {
        if (!alreadyGotCrabbingBook) {
            rewards.add(new ItemStack(ModItems.BOOK_CRABBING.get()));
        } else {
            rewards.add(new ItemStack(ModItems.MYSTERY_BOX.get(), 3));
            rewards.add(stackByPath("seafoam_pudding", 1));
        }
    }

    private static ItemStack stackByPath(String path, int count) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("stardewcraft", path);
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, count);
    }

    private static int[] targetsForDay(int day) {
        return day == 13 ? new int[]{2, 5, 7, 10} : new int[]{1, 3, 5, 8};
    }

    private static int activeFestivalDay() {
        StardewTimeManager time = StardewTimeManager.get();
        return time.getCurrentSeason() == FestivalRegistry.WINTER && time.getCurrentDay() == 13 ? 13 : 12;
    }

    static String scoreStatKey(int day) {
        StardewTimeManager time = StardewTimeManager.get();
        return scoreStatKey(time.getCurrentYear(), day);
    }

    private static String scoreStatKey(int year, int day) {
        return "SquidFestScore_" + year + "_" + day;
    }

    private static String rewardFlag(int year, int day, int tier) {
        return "GotSquidFestReward_" + year + "_" + day + "_" + tier;
    }

    private static StardewDeterministicRandom dayRandom(ServerPlayer player) {
        var time = StardewTimeManager.get();
        return StardewDeterministicRandom.create(time.getAbsoluteDay(), player.serverLevel().getSeed() / 2,
                time.getCurrentYear() * 2000L, activeFestivalDay() * 10L, 0);
    }

    private static void sendDialogue(ServerPlayer player, String key) {
        ObjectDialogueService.show(player, Component.translatable(key));
    }

    private record RewardKey(int day, int tier) {
    }
}
