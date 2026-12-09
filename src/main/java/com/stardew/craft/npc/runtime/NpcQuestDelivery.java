package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcDialogueText.*;
import static com.stardew.craft.npc.runtime.NpcCourtshipService.*;
import static com.stardew.craft.npc.runtime.NpcInteractionService.*;
import static com.stardew.craft.npc.runtime.NpcGiftRules.*;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Item delivery for quests and lost-item returns.
 * Moved verbatim out of {@link NpcInteractionService} (docs/refactor-roadmap-2026-12.md, step 2a).
 */
final class NpcQuestDelivery {
    private NpcQuestDelivery() {
    }

    /** LostItemQuest.OnNpcSocialized accepts the lost item from the farmer's inventory. */
    static boolean returnLostItem(ServerPlayer player, StardewNpcEntity npc, String npcId, ItemStack held,
                                          String questId, net.minecraft.world.item.Item item) {
        var quests = com.stardew.craft.quest.QuestManager.of(player);
        var quest = quests == null ? null : quests.getQuest(questId);
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
        if (quest == null || !quest.matchesItemDelivery(npcId, itemId)) return false;
        var inventory = player.getInventory();
        int ordinarySlot = -1;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(item)) {
                ordinarySlot = slot;
                break;
            }
        }
        // LostItemQuest.OnNpcSocialized runs before NPC.tryToReceiveActiveObject.
        if (ordinarySlot < 0 && !(isLewis(npcId) && held.is(ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.get()))) {
            return false;
        }
        if (!quests.deliverQuestItem(quest, player, npcId, itemId, 1)) return false;
        if (ordinarySlot >= 0) {
            inventory.removeItem(ordinarySlot, 1);
        } else {
            held.shrink(1);
            if ("IslandSouth".equals(com.stardew.craft.gingerisland.IslandClimate.authoredCoast(player.level(), player.blockPosition()))) {
                NpcDialogueEventData.get(player.server).activate(player.getUUID(),
                        com.stardew.craft.gingerisland.ResortVisitors.LEWIS_SHORTS_DIALOGUE, 28);
            }
        }
        inventory.setChanged();
        showDeliveryReply(player, npc, npcId, quest);
        return true;
    }


    /**
     * 找到当前玩家已接受、未完成、未销毁、且 target NPC + itemId 与手上物品匹配的
     * 交付任务。返回第一个匹配，没有则返回 null。
     */
    @javax.annotation.Nullable
    static com.stardew.craft.quest.StardewQuest findMatchingDeliveryQuest(
            ServerPlayer player, String npcId, ItemStack held) {
        if (held.isEmpty()) return null;
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        com.stardew.craft.quest.QuestManager mgr = com.stardew.craft.quest.QuestManager.of(player);
        if (mgr == null) return null;
        for (com.stardew.craft.quest.StardewQuest q : mgr.getQuestLog()) {
            if (q.matchesItemDelivery(npcId, itemId)
                    && held.getCount() >= requiredDeliveryCount(q)) {
                return q;
            }
        }
        return null;
    }


    static int requiredDeliveryCount(com.stardew.craft.quest.StardewQuest quest) {
        int total = quest.getTotalObjectiveCount();
        if (total <= 1) {
            return 1;
        }
        return Math.max(1, total - Math.max(0, quest.getCurrentObjectiveCount()));
    }


    /**
     * 玩家在 "送X给Y完成任务?" 对话框点"是"后，服务端执行交付。
     * 重新校验（手上还拿着、任务还在）后消耗物品 + 完成任务 + 播 SDV questComplete 音效。
     */
    public static void handleConfirmedQuestDelivery(ServerPlayer player, String npcId, String questId) {
        Level level = player.level();
        if (!(level instanceof ServerLevel serverLevel)) return;
        StardewNpcEntity npcEntity = NpcSpawnManager.getTrackedNpc(serverLevel, npcId);
        if (npcEntity != null && npcEntity.isSleepingOnSchedule()) return;

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) held = player.getOffhandItem();
        if (held.isEmpty()) return;

        com.stardew.craft.quest.StardewQuest matching = findMatchingDeliveryQuest(player, npcId, held);
        if (matching == null || !com.stardew.craft.quest.QuestDataLoader.idsEqual(matching.getId(), questId)) {
            // 玩家在等对话框期间换了物品 / 改了任务 — 静默丢弃
            return;
        }

        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        int deliveryCount = requiredDeliveryCount(matching);
        if (!com.stardew.craft.quest.QuestManager.of(player).deliverQuestItem(matching, player, npcId, itemId, deliveryCount)) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(deliveryCount);
        }

        // SDV parity: "questComplete" — QuestCompletePayload.handleClient 会广播给
        // 完成任务的玩家自己（在 QuestManager.cleanupDestroyed 发包时触发），
        // 这里不再额外播声。

        // 让 NPC 说一句感谢台词
        if (npcEntity != null) {
            showDeliveryReply(player, npcEntity, npcId, matching);
        }
    }


    static void showDeliveryReply(ServerPlayer player, net.minecraft.world.entity.Entity actor,
            String npcId, com.stardew.craft.quest.StardewQuest quest) {
        int points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), npcId);
        boolean garbled = npcId.equals("dwarf") && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player);
        Runnable reply = () -> sendDialoguePacket(player, npcId, questDeliveryDialogueText(quest), points, garbled);
        if (actor instanceof StardewNpcEntity npc) faceForConversation(npc, player, reply);
        else reply.run();
    }


    static String questDeliveryDialogueText(com.stardew.craft.quest.StardewQuest quest) {
        String targetMessage = quest != null ? quest.getDeliveryTargetMessage() : "";
        return targetMessage == null || targetMessage.isBlank()
            ? "stardewcraft.npc.generic.quest_delivery_thanks"
            : targetMessage;
    }
}
