package com.stardew.craft.gingerisland;

import com.stardew.craft.api.v1.economy.StardewCurrencies;
import com.stardew.craft.api.v1.economy.StardewCost;
import com.stardew.craft.api.v1.economy.StardewCurrency;
import com.stardew.craft.api.v1.economy.StardewCurrencyCost;
import com.stardew.craft.api.v1.economy.StardewCurrencyHandler;
import com.stardew.craft.api.v1.shop.StardewShopCosts;
import com.stardew.craft.api.v1.shop.StardewShopProductPreparation;
import com.stardew.craft.api.v1.shop.StardewShopProducts;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.PowerSpecialItemService;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.mining.WalnutFeedback;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.sound.ModSounds;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The east shopping station is the right-hand unit of the existing walnut-room console. */
public final class QiGemShop {
    public static final String SHOP_ID = "QiGemShop";
    private static final String FIRST_CHESTS = "gotFirstJunimoChest";
    private static final String EXCHANGE_ITEM = "stardewcraft:qi_gem";
    private static final String EXPRESS_FLAG = "Island_UpgradeParrotPlatform";
    private static final ResourceLocation WALNUTS = new ResourceLocation("stardewcraft:island_walnut_balance");
    private static final ResourceLocation TRANSACTIONS = new ResourceLocation("stardewcraft:qi_gem_shop");

    private QiGemShop() {}

    public static void registerTransactions() {
        StardewCurrencies.register(new StardewCurrency(WALNUTS,
                Component.translatable("item.stardewcraft.golden_walnut"),
                new ItemStack(ModItems.GOLDEN_WALNUT.get()), Integer.MAX_VALUE), new StardewCurrencyHandler() {
            @Override public long balance(ServerPlayer player) {
                return exchangeFarm(player).map(farm -> ledger(player, farm).balance()).orElse(0);
            }

            @Override public boolean withdraw(ServerPlayer player, long amount) {
                return amount > 0 && amount <= Integer.MAX_VALUE && exchangeFarm(player)
                        .filter(farm -> ledger(player, farm).spend((int) amount)).isPresent();
            }

            @Override public boolean deposit(ServerPlayer player, long amount) {
                return amount > 0 && amount <= Integer.MAX_VALUE && exchangeFarm(player)
                        .filter(farm -> ledger(player, farm).refundSpending((int) amount)).isPresent();
            }
        });
        StardewShopCosts.register(TRANSACTIONS, 0, (context, cost) ->
                SHOP_ID.equals(context.shopId()) && EXCHANGE_ITEM.equals(context.entry().item())
                        ? StardewCost.of(new StardewCurrencyCost(WALNUTS, context.quantity())) : cost);
        StardewShopProducts.register(TRANSACTIONS, 0, context -> {
            if (!SHOP_ID.equals(context.shopId())) return StardewShopProductPreparation.pass();
            var player = context.player();
            if (PowerSpecialItemService.KEY_TO_THE_TOWN_ID.equals(context.entry().item())) {
                if (context.quantity() != 1 || !canTrade(player)
                        || PlayerDataManager.getPlayerData(player).hasMailFlag(PowerSpecialItemService.KEY_TO_THE_TOWN_FLAG))
                    return StardewShopProductPreparation.reject();
                return StardewShopProductPreparation.accept(grant -> {
                    var data = PlayerDataManager.getPlayerData(grant.player());
                    data.addMailFlag(PowerSpecialItemService.KEY_TO_THE_TOWN_FLAG);
                    return true;
                });
            }
            if (!EXCHANGE_ITEM.equals(context.entry().item())) return StardewShopProductPreparation.pass();
            var farm = exchangeFarm(player);
            if (farm.isEmpty()) return StardewShopProductPreparation.reject();
            int walnuts = context.quantity();
            if (walnuts <= 0 || walnuts > Integer.MAX_VALUE / 2) return StardewShopProductPreparation.reject();
            var farmLedger = ledger(player, farm.get());
            return StardewShopProductPreparation.accept(grant -> {
                if (!StardewCurrencies.deposit(StardewCurrencies.QI_GEMS, grant.player(), (long) walnuts * 2)) return false;
                farmLedger.recordQiGemExchange(walnuts);
                return true;
            });
        });
    }

    public static void notifyPurchasedService(ServerPlayer player, String itemId, int quantity) {
        if (PowerSpecialItemService.KEY_TO_THE_TOWN_ID.equals(itemId)) {
            PlayerDataEventHandler.syncPlayerData(player, PlayerDataManager.getPlayerData(player));
        } else if (EXCHANGE_ITEM.equals(itemId)) {
            exchangeFarm(player).ifPresent(farm -> WalnutFeedback.spent(player, Optional.of(farm.getInstanceId()),
                    ledger(player, farm).balance(), quantity));
        }
    }

    public static boolean offers(ServerPlayer player, String itemId) {
        return !EXCHANGE_ITEM.equals(itemId) || exchangeFarm(player)
                .filter(farm -> ledger(player, farm).balance() > 0).isPresent();
    }

    private static Optional<FarmInstance> exchangeFarm(ServerPlayer player) {
        if (!canTrade(player)) return Optional.empty();
        return QiWalnutRoom.host(player.serverLevel(), player.blockPosition())
                .filter(farm -> farm.getOwnerUUID().equals(player.getUUID()) || farm.getMembers().contains(player.getUUID()))
                .filter(farm -> ledger(player, farm).firstParrotFed()
                        && PlayerDataManager.getPlayerData(farm.getOwnerUUID()).hasMailFlag(EXPRESS_FLAG)
                        && java.util.Arrays.stream(IslandParrotWorks.values()).allMatch(work -> work.completed(farm)));
    }

    private static GoldenWalnutData ledger(ServerPlayer player, FarmInstance farm) {
        return GoldenWalnutData.get(player.server, farm.getInstanceId());
    }

    public static boolean canTrade(ServerPlayer player) {
        var level = player.serverLevel();
        if (!QiWalnutRoom.island(level)) return false;
        var offset = IslandInstanceSlots.translation(level, player.blockPosition());
        var shop = QiRoomFixtures.SHOP.offset(offset);
        boolean fitted = level.getBlockState(shop).is(com.stardew.craft.block.ModBlocks.QI_GEM_SHOP.get());
        var pos = fitted ? shop : QiWalnutRoom.COMPUTER.offset(offset);
        if (!player.isAlive() || player.isSpectator()
                || pos.distToCenterSqr(player.getX(), player.getY(), player.getZ()) > 30.25
                || !QiWalnutRoom.inRoom(level, player.blockPosition())) return false;
        var state = level.getBlockState(pos);
        return state.is(fitted ? com.stardew.craft.block.ModBlocks.QI_GEM_SHOP.get() : GingerIslandBlocks.get("ginger_qi_computer_desk"))
                && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                && QiWalnutRoom.closedReason(level, player.blockPosition()) == null;
    }

    static void open(ServerPlayer player) {
        if (!canTrade(player)) return;
        var shop = ShopRegistry.get(SHOP_ID);
        if (shop == null) return;
        var stock = ShopRegistry.getFilteredItemsForPlayer(SHOP_ID, shop, player);
        int balance = (int) StardewCurrencies.balance(StardewCurrencies.QI_GEMS, player).orElse(0);
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(SHOP_ID, balance, stock, "", "", List.of()));
        player.playNotifySound(ModSounds.QI_SHOP_OPEN.get(), SoundSource.PLAYERS, 1F, 1F);
    }

    public static void recordFirstChestBundle(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        data.addMailFlag(FIRST_CHESTS);
        PlayerDataEventHandler.syncPlayerData(player, data);
    }
}
