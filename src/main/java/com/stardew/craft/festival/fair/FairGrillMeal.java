package com.stardew.craft.festival.fair;

import com.stardew.craft.festival.FairFestivalService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.player.PlayerDataManager;

public final class FairGrillMeal {
    private FairGrillMeal() {}

    public static void serve(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (!FairFestivalService.canUseFairInteraction(player)) {
            ObjectDialogueService.show(player, "message.stardewcraft.fair.grill.closed");
            return;
        }
        int day = StardewTimeManager.get().getAbsoluteDay();
        var data = PlayerDataManager.getPlayerData(player);
        if (data.getLastFairGrillBurgerDateKey() == day) {
            ObjectDialogueService.show(player, "message.stardewcraft.fair.grill.claimed");
            return;
        }
        var burger = ModItems.COOKING_DISHES.get("survival_burger").get().getDefaultInstance();
        var inventory = player.getInventory();
        if ((inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(burger) < 0) || !inventory.add(burger)) {
            ObjectDialogueService.show(player, "message.stardewcraft.fair.grill.inventory_full");
            return;
        }
        data.setLastFairGrillBurgerDateKey(day);
        player.containerMenu.broadcastChanges();
        ObjectDialogueService.show(player, "message.stardewcraft.fair.grill.received");
    }
}
