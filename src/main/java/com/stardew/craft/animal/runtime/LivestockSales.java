package com.stardew.craft.animal.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.money.SharedMoneyData;
import com.stardew.craft.player.HatShopAchievements;
import com.stardew.craft.player.PlayerDataManager;
import java.io.UncheckedIOException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class LivestockSales {
    private LivestockSales() {}

    static String sell(ServerPlayer seller, LivestockWorldData animals, LivestockRecord animal, int price) {
        var server = seller.server;
        var wallet = SharedMoneyData.get(server);
        if (wallet.pendingSale() != null || !animals.recoverPurchase(server)) return "sale_failed";
        try {
            // Preserve existing produce and the seller's earnings before committing the credit.
            animals.setDirty();
            animals.checkpoint(server);
            PlayerDataManager.get().checkpointStats(server);
            if (!wallet.creditAnimalSale(seller, animal.id(), price)) return "sale_limit";
        } catch (UncheckedIOException failure) {
            StardewCraft.LOGGER.error("Could not save animal sale {}", animal.id(), failure);
            return "sale_failed";
        }
        recover(server, animals);
        return "";
    }

    static void recover(MinecraftServer server, LivestockWorldData animals) {
        var wallet = SharedMoneyData.get(server);
        var sale = wallet.pendingSale();
        if (sale == null || server.getTickCount() < animals.retrySaleAt) return;

        // The wallet already paid the original group. Respect subsequent spending or
        // wallet changes and remove only the sold resident, never its existing produce.
        animals.remove(sale.animal());
        for (var level : server.getAllLevels()) {
            var entity = level.getEntity(sale.animal());
            if (entity != null) entity.discard();
        }
        var players = PlayerDataManager.get();
        players.recordAnimalSale(sale, wallet.getMoney(sale.seller()));
        var online = server.getPlayerList().getPlayer(sale.seller());
        if (online != null) HatShopAchievements.income(online);
        wallet.syncFor(sale.seller());
        try {
            animals.setDirty();
            animals.checkpoint(server);
            players.checkpointStats(server);
        } catch (UncheckedIOException failure) {
            animals.retrySaleAt = server.getTickCount() + 100L;
            StardewCraft.LOGGER.error("Will retry credited animal sale {}", sale.animal(), failure);
            return;
        }
        wallet.finishAnimalSale(sale);
    }
}
