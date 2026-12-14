package com.stardew.craft.shop;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.book.BooksellerSchedule;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.OpenBooksellerMenuPayload;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class BooksellerService {
    private static final String READ_A_BOOK_FLAG = "read_a_book";

    private BooksellerService() {
    }

    private static boolean isVisiting(ServerPlayer player) {
        return player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && PortEntities.canInteractWithBlock(player, BooksellerEvents.POS, 2.0)
                && BooksellerSchedule.isToday(player.serverLevel());
    }

    public static boolean shopAvailable(ServerPlayer player, String shopId) {
        return switch (shopId) {
            case "Bookseller" -> isVisiting(player);
            case "BooksellerTrade" -> isVisiting(player)
                    && PlayerDataManager.getPlayerData(player).hasMailFlag(READ_A_BOOK_FLAG);
            default -> true;
        };
    }

    public static boolean handleInteraction(ServerPlayer player) {
        if (!isVisiting(player)) return false;
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (!data.hasMailFlag(READ_A_BOOK_FLAG)) {
            openShop(player, "Bookseller");
            return true;
        }
        PacketDistributor.sendToPlayer(player, new OpenBooksellerMenuPayload());
        return true;
    }

    public static void handleMenuChoice(ServerPlayer player, int choice) {
        switch (choice) {
            case 0 -> openShop(player, "Bookseller");
            case 1 -> openShop(player, "BooksellerTrade");
            default -> {
            }
        }
    }

    private static void openShop(ServerPlayer player, String shopId) {
        if (!shopAvailable(player, shopId)) return;
        ShopRegistry.ShopDefinition shop = ShopRegistry.get(shopId);
        if (shop == null) {
            return;
        }

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer(shopId, shop, player);
        OpenShopScreenPayload payload = new OpenShopScreenPayload(
                shopId,
                money,
                items,
                shop.ownerNpcId(),
                shop.ownerDialogue(),
                new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }
}
