package com.stardew.craft.npc.runtime;

import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredItem;

/** Personal awards presented by Lewis and Morris in the two Town ceremonies. */
public final class TownCeremonyAwards {
    private TownCeremonyAwards() {}

    public static final String COMMUNITY = "community_center_reopening";
    public static final String JOJA = "joja_warehouse_ceremony";

    public static boolean isCeremony(String id) {
        return COMMUNITY.equals(id) || JOJA.equals(id);
    }

    public static void heroTrophy(ServerPlayer player, String eventId, boolean skipped) {
        if (!EventRegistry.equivalentIds(eventId).contains("191393")) return;
        present(player, ModItems.STARDEW_HERO_TROPHY, skipped);
    }

    public static void sodaMachine(ServerPlayer player, String eventId) {
        if (!EventRegistry.equivalentIds(eventId).contains("502261")) return;
        present(player, ModItems.SODA_MACHINE, false);
    }

    private static void present(ServerPlayer player, DeferredItem<Item> item, boolean skipped) {
        var progress = PlayerDataManager.getPlayerData(player);
        String received = "stardewcraft:received_" + item.getId().getPath();
        if (progress.hasMailFlag(received)) return;
        var gift = item.toStack();
        if (!skipped || !player.getInventory().contains(gift)) {
            NpcGiftReturns.deliver(player, item.getId());
        }
        progress.addMailFlag(received);
        if (!skipped) HoldUpItemPayload.sendTo(player, gift);
    }
}
