package com.stardew.craft.farm;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * A farmhand in the original game always has a cabin bed. Here the farmhand's starter gift box
 * carries one single bed; farmhands whose box was opened before that get the bed once directly.
 */
public final class FarmhandBed {
    static final String RECEIVED = "farmhandBedReceived";

    private FarmhandBed() {}

    public static boolean isFarmhand(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.getMembers().contains(player.getUUID());
    }

    public static void markReceived(PlayerStardewData data) {
        data.addMailFlag(RECEIVED);
    }

    public static void giveMissed(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        if (!data.isStarterToolsGiven() || data.hasMailFlag(RECEIVED) || !isFarmhand(player)) return;
        markReceived(data);
        ItemStack bed = ModItems.BED_1.toStack();
        if (!player.getInventory().add(bed)) player.drop(bed, false);
    }
}
