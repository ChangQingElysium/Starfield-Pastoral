package com.stardew.craft.festival.trout;

import com.stardew.craft.inventory.FarmBackpack;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.FishingFestivalBooths;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class TroutDerbyService {
    public static final String FESTIVAL_ID = "TroutDerby";
    public static final String WILLY_NPC_ID = "willy";
    public static final String GOLDEN_TAGS_TURNED_IN_STAT = "GoldenTagsTurnedIn";

    private static final String CONTEXT_BOOTH = "trout_derby_booth";
    private static final String CHOICE_REWARDS = "TroutDerbyBooth_Rewards";
    private static final String CHOICE_EXPLANATION = "TroutDerbyBooth_Explanation";
    private static final String CHOICE_LEAVE = "Leave";


    private record Question(int id, int day) {}
    private static final Map<ServerPlayer, Question> questions = new WeakHashMap<>();
    private static int nextQuestion;

    private TroutDerbyService() {
    }

    public static boolean isFestivalDay() {
        return FestivalService.isPassiveFestivalDay(FESTIVAL_ID);
    }

    public static boolean isFestivalOpen() {
        return FestivalService.isPassiveFestivalOpen(FESTIVAL_ID);
    }

    public static boolean shouldAwardGoldenTag(ServerPlayer player, ItemStack fish, int numberOfFishCaught) {
        if (player == null || fish == null || fish.isEmpty() || numberOfFishCaught <= 0) {
            return false;
        }
        StardewTimeManager time = StardewTimeManager.get();
        boolean sourceDate = time != null && time.getCurrentSeason() == 1 && time.getCurrentDay() >= 20 && time.getCurrentDay() <= 21;
        if (!sourceDate && !FestivalService.isDebugPassiveFestival(FESTIVAL_ID)) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(fish.getItem());
        if (!ResourceLocation.fromNamespaceAndPath("stardewcraft", "rainbow_trout").equals(id)) {
            return false;
        }
        return player.getRandom().nextDouble() < 0.33D * numberOfFishCaught;
    }

    public static ItemStack createGoldenTagStack() {
        return new ItemStack(ModItems.GOLDEN_TAG.get());
    }

    public static void awardGoldenTagWithoutTreasure(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ItemStack tag = createGoldenTagStack();
        ItemStack toAdd = tag.copy();
        player.getInventory().add(toAdd);
        if (!toAdd.isEmpty()) {
            var menu = new net.minecraft.world.SimpleMenuProvider(
                (id, inventory, viewer) -> new com.stardew.craft.gingerisland.ParcelOverflowMenu(id, inventory, toAdd),
                tag.getHoverName());
            if (player.openMenu(menu).isEmpty()) player.drop(toAdd, false);
        }
        HoldUpItemPayload.sendTo(player, tag);
        ItemPickupHudPacket.sendTo(player, tag, 1, false);
    }

    public static int forceRefreshNpcSchedules(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
        return NpcSpawnManager.forceNpcToCurrentSchedule(level, WILLY_NPC_ID) ? 1 : 0;
    }

    public static void handleQuestionResponse(ServerPlayer player, int questionId, String choiceId) {
        var question = questions.get(player);
        if (question == null || question.id() != questionId) return;
        questions.remove(player);
        if (question.day() != StardewTimeManager.get().getAbsoluteDay() || !FishingFestivalBooths.TROUT.canUse(player)) {
            return;
        }
        if (CHOICE_REWARDS.equals(choiceId)) {
            tryClaimReward(player);
        } else if (CHOICE_EXPLANATION.equals(choiceId)) {
            sendDialogue(player, "stardewcraft.trout_derby.booth.explanation");
        }
    }

    public static int openBoothQuestion(ServerPlayer player) {
        if (!FishingFestivalBooths.TROUT.canUse(player)) return -1;
        int id = ++nextQuestion;
        questions.put(player, new Question(id, StardewTimeManager.get().getAbsoluteDay()));
        Component question = Component.translatable("stardewcraft.trout_derby.booth.intro");
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            CONTEXT_BOOTH,
            id,
            "",
            Component.Serializer.toJson(question, player.registryAccess()),
            List.of(
                response(CHOICE_REWARDS, Component.translatable("stardewcraft.trout_derby.booth.get_rewards"), player),
                response(CHOICE_EXPLANATION, Component.translatable("stardewcraft.trout_derby.booth.explanation.choice"), player),
                response(CHOICE_LEAVE, Component.translatable("stardewcraft.trout_derby.booth.leave"), player)
            )
        ));
        return id;
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(String id, Component label, ServerPlayer player) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(id, Component.Serializer.toJson(label, player.registryAccess()));
    }

    private static void tryClaimReward(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int tagSlot = -1;
        var slots = FarmBackpack.availableItems(inventory);
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).is(ModItems.GOLDEN_TAG.get())) {
                tagSlot = i;
                break;
            }
        }
        if (tagSlot < 0 && player.getOffhandItem().is(ModItems.GOLDEN_TAG.get())) tagSlot = Inventory.SLOT_OFFHAND;
        if (tagSlot < 0) {
            sendDialogue(player, "stardewcraft.trout_derby.booth.no_tags");
            return;
        }

        ItemStack reward = createReward(player);
        if (reward.isEmpty()) {
            sendDialogue(player, "stardewcraft.trout_derby.booth.bag_full");
            return;
        }
        if (!fitsAfterTrade(inventory, reward, tagSlot)) {
            sendDialogue(player, "stardewcraft.trout_derby.booth.bag_full");
            return;
        }

        inventory.removeItem(tagSlot, 1);
        inventory.add(reward.copy());
        inventory.setChanged();
        PlayerStardewDataAPI.incrementStat(player, GOLDEN_TAGS_TURNED_IN_STAT);
        DerbyAttendant.TROUT.handOver(player.serverLevel());
        HoldUpItemPayload.sendTo(player, reward);
        ItemPickupHudPacket.sendTo(player, reward, reward.getCount(), false);
    }

    private static ItemStack createReward(ServerPlayer player) {
        int turnedIn = PlayerStardewDataAPI.getStat(player, GOLDEN_TAGS_TURNED_IN_STAT);
        if (turnedIn == 0) {
            return new ItemStack(ModItems.TENT_KIT.get());
        }
        int rewardIndex = Math.floorMod(seededRewardOffset(player) + turnedIn, 10);
        return switch (rewardIndex) {
            case 0 -> new ItemStack(ModItems.BUCKET_HAT.get());
            case 1 -> new ItemStack(ModItems.CRAB_POT.get());
            case 2 -> new ItemStack(ModItems.MYSTERY_BOX.get(), 3);
            case 3 -> new ItemStack(ModItems.DIAMOND.get());
            case 4 -> new ItemStack(ModItems.MOUNTED_TROUT.get());
            case 5 -> new ItemStack(ModItems.DELUXE_BAIT.get(), 20);
            case 6 -> stackByPath("triple_shot_espresso", 2);
            case 7 -> new ItemStack(ModItems.QUALITY_SPRINKLER.get());
            case 8 -> new ItemStack(ModItems.WARP_TOTEM_FARM.get(), 3);
            case 9 -> new ItemStack(ModItems.OMNI_GEODE.get(), 3);
            default -> ItemStack.EMPTY;
        };
    }

    private static int seededRewardOffset(ServerPlayer player) {
        long seed = player.serverLevel().getSeed();
        return StardewDeterministicRandom.create(seed, 0, 0).nextInt(10);
    }

    private static ItemStack stackByPath(String path, int count) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("stardewcraft", path);
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, count);
    }

    private static boolean fitsAfterTrade(Inventory inventory, ItemStack stack, int tagSlot) {
        int remaining = stack.getCount();
        int inventoryMax = inventory.getMaxStackSize();
        var slots = FarmBackpack.availableItems(inventory);
        for (int slot = 0; slot < slots.size(); slot++) {
            ItemStack existing = slots.get(slot);
            if (existing.isEmpty() || (slot == tagSlot && existing.getCount() == 1)) {
                remaining -= Math.min(stack.getMaxStackSize(), inventoryMax);
            } else if (ItemStack.isSameItemSameComponents(existing, stack)) {
                int slotLimit = Math.min(existing.getMaxStackSize(), inventoryMax);
                remaining -= Math.max(0, slotLimit - existing.getCount());
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }

    private static void sendDialogue(ServerPlayer player, String key) {
        ObjectDialogueService.show(player, Component.translatable(key));
    }
}
