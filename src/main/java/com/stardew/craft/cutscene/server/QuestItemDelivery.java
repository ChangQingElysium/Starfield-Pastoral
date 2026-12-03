package com.stardew.craft.cutscene.server;

import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

/** Personal deliveries remain paid if the visit is interrupted before its ending. */
public enum QuestItemDelivery {
    CAKE("chocolate_cake", "127", "haleyCakewalkDelivered"),
    FISH("largemouth_bass", "22", "jodiDinnerFishDelivered"),
    CARROT("cave_carrot", "21", "marnieCaveCarrotDelivered");

    private final ResourceLocation item;
    private final String quest;
    final String receipt;

    QuestItemDelivery(String item, String quest, String receipt) {
        this.item = ResourceLocation.fromNamespaceAndPath("stardewcraft", item);
        this.quest = quest;
        this.receipt = receipt;
    }

    public boolean accept(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        boolean first = !data.hasMailFlag(receipt);
        if (first) {
            var inventory = player.getInventory();
            var product = BuiltInRegistries.ITEM.get(item);
            if (product == Items.AIR) return false;
            // Farmer.removeFirstOfThisItemFromInventory consumes the active stack first.
            int slot = inventory.selected;
            if (!inventory.getItem(slot).is(product)) {
                for (slot = 0; slot < inventory.getContainerSize(); slot++) {
                    if (inventory.getItem(slot).is(product)) break;
                }
                if (slot == inventory.getContainerSize()) return false;
            }
            inventory.removeItem(slot, 1);
            inventory.setChanged();
            data.addMailFlag(receipt);
        }
        var quests = data.getQuestManager();
        if (quests.hasQuest(quest)) quests.removeQuest(quest, player);
        if (first && this == CARROT) NpcInteractionService.applyScriptFriendship(player, "marnie", 100);
        PlayerDataEventHandler.syncPlayerData(player, data);
        return true;
    }

    public void clear(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag(receipt)) {
            data.removeMailFlag(receipt);
            PlayerDataEventHandler.syncPlayerData(player, data);
        }
    }
}
