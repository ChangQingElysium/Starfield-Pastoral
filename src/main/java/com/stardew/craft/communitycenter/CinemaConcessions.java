package com.stardew.craft.communitycenter;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.network.payload.ShopPurchasePayload;
import com.stardew.craft.network.payload.ShopPurchaseResultPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class CinemaConcessions {
    public static final String SHOP = "stardewcraft:cinema_concessions";
    private record Visit(CinemaAdmission venue, BlockPos sample, UUID farm, int day) {}
    private static final Map<ServerPlayer, Visit> visits = new WeakHashMap<>();
    private CinemaConcessions() {}

    public static void open(ServerPlayer buyer, BlockPos sample) {
        visits.remove(buyer);
        for (var venue : CinemaAdmission.values()) {
            if (!venue.serves(buyer, sample)) continue;
            String reason = CinemaInvitations.snackRefusal(buyer, venue);
            if (reason != null) {
                ObjectDialogueService.show(buyer, reason);
                return;
            }
            var shop = ShopRegistry.get(SHOP);
            if (shop == null) return;
            visits.put(buyer, new Visit(venue, sample.immutable(), CommunityCenterOwnership.progressKey(buyer.getUUID()),
                    StardewTimeManager.get().getAbsoluteDay()));
            PacketDistributor.sendToPlayer(buyer, new OpenShopScreenPayload(SHOP, PlayerStardewDataAPI.getMoney(buyer),
                    ShopRegistry.getFilteredItemsForPlayer(SHOP, shop, buyer), "", "", List.of()));
            return;
        }
    }

    public static void buy(ServerPlayer buyer, ShopPurchasePayload request) {
        var visit = visits.get(buyer);
        var shop = ShopRegistry.get(SHOP);
        boolean sold = false;
        if (shop != null && visit != null && visit.day == StardewTimeManager.get().getAbsoluteDay()
                && visit.farm.equals(CommunityCenterOwnership.progressKey(buyer.getUUID()))
                && visit.venue.serves(buyer, visit.sample) && request.quantity() == 1
                && buyer.serverLevel().getBlockState(visit.sample).is(ModBlocks.CINEMA_CONCESSION.get())) {
            for (var entry : ShopRegistry.getFilteredItemsForPlayer(SHOP, shop, buyer)) {
                if (entry.itemId().equals(request.itemId())) {
                    sold = CinemaInvitations.orderSnack(buyer, visit.venue, entry.itemId(), entry.price());
                    break;
                }
            }
        }
        PacketDistributor.sendToPlayer(buyer, new ShopPurchaseResultPayload(sold, SHOP, PlayerStardewDataAPI.getMoney(buyer),
                "", 0, request.itemIndex()));
        if (sold) {
            visits.remove(buyer);
            ObjectDialogueService.show(buyer, "stardewcraft.cinema.snack.served", CinemaInvitations.guestName(buyer),
                    net.minecraft.network.chat.Component.translatable("item." + request.itemId().replace(':','.')));
        }
    }
}
