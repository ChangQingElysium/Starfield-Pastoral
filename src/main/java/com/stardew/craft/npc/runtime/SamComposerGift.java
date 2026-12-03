package com.stardew.craft.npc.runtime;

import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.server.level.ServerPlayer;

/** Event.skipEvent (3918602) and awardFestivalPrize samBoombox (3918603) are separate gifts. */
public final class SamComposerGift {
    private SamComposerGift() {}

    public static void skippedDemo(ServerPlayer player) {
        if (!player.getInventory().contains(ModItems.SAMS_BOOMBOX.get().getDefaultInstance())) {
            NpcGiftReturns.deliver(player, ModItems.SAMS_BOOMBOX.getId());
        }
    }

    public static void premiere(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag("stardewcraft:sam_premiere_boombox")) return;
        NpcGiftReturns.deliver(player, ModItems.SAMS_BOOMBOX.getId());
        data.addMailFlag("stardewcraft:sam_premiere_boombox");
    }
}
