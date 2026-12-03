package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.npc.TravelingCartEntity;
import com.stardew.craft.festival.FestivalInteractionBlocks;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopItemEntry;
import com.stardew.craft.shop.ShopRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

public final class NightMarketShopService {
    public static final String DECORATION_BOAT_TARGET_ID = "night_market_decoration_boat";
    public static final String MAGIC_BOAT_TARGET_ID = "night_market_magic_boat";
    public static final String TRAVELING_CART_MARKER_TAG = "stardewcraft_night_market_traveling_cart";
    public static final String TRAVELING_CART_DIALOGUE = "stardewcraft.shop.night_market.traveling_cart.dialogue";

    public static final BlockPos DECORATION_BOAT_BOTTOM_POS = new BlockPos(47, 60, 148);
    public static final BlockPos DECORATION_BOAT_TOP_POS = new BlockPos(47, 61, 148);
    public static final BlockPos TRAVELING_CART_POS = new BlockPos(78, 60, 135);
    public static final BlockPos MAGIC_BOAT_POS = new BlockPos(92, 61, 154);

    private static final String MAGIC_BOAT_SHOP_ID_PREFIX = "Festival_NightMarket_MagicBoat_Day";

    private NightMarketShopService() {
    }

    public static void install(ServerLevel level) {
        if (!isStardewLevel(level)) {
            return;
        }
        FestivalInteractionBlocks.remove(level, DECORATION_BOAT_BOTTOM_POS, DECORATION_BOAT_TARGET_ID);
        FestivalInteractionBlocks.remove(level, DECORATION_BOAT_TOP_POS, DECORATION_BOAT_TARGET_ID);
        FestivalInteractionBlocks.remove(level, MAGIC_BOAT_POS, MAGIC_BOAT_TARGET_ID);
        removeTravelingCart(level);
    }

    public static void cleanup(ServerLevel level) {
        if (!isStardewLevel(level)) {
            return;
        }
        FestivalInteractionBlocks.remove(level, DECORATION_BOAT_BOTTOM_POS, DECORATION_BOAT_TARGET_ID);
        FestivalInteractionBlocks.remove(level, DECORATION_BOAT_TOP_POS, DECORATION_BOAT_TARGET_ID);
        FestivalInteractionBlocks.remove(level, MAGIC_BOAT_POS, MAGIC_BOAT_TARGET_ID);
        removeTravelingCart(level);
        DecorationBoatSeller.remove(level);
        NightMarketTraveler.remove(level);
        MagicBoatSeller.remove(level);
    }

    public static void openDecorationBoat(ServerPlayer player) {
        if (DecorationBoatSeller.atCounter(player)) openShop(player, DecorationBoatSeller.SHOP);
    }

    public static void openMagicBoat(ServerPlayer player) {
        if (MagicBoatSeller.atCounter(player)) openShop(player, todaysMagicBoatShop());
    }

    private static String todaysMagicBoatShop() {
        return MAGIC_BOAT_SHOP_ID_PREFIX + FestivalService.getDayOfPassiveFestival(NightMarketPainterService.FESTIVAL_ID);
    }

    public static boolean allowsBoatPurchase(ServerPlayer player, String shopId) {
        if (!shopId.startsWith(MAGIC_BOAT_SHOP_ID_PREFIX)) return true;
        return MagicBoatSeller.atCounter(player) && isNightMarketOpen()
                && shopId.equals(todaysMagicBoatShop())
                && FestivalService.isPassiveVenuePresent(player.serverLevel(), NightMarketPainterService.FESTIVAL_ID);
    }

    public static boolean isNightMarketOpen() {
        return FestivalService.isPassiveFestivalOpen(NightMarketPainterService.FESTIVAL_ID);
    }

    public static boolean canOpenBoatShop(ServerPlayer player) {
        if (!FestivalService.isPassiveVenuePresent(player.serverLevel(), NightMarketPainterService.FESTIVAL_ID)) return false;
        if (isNightMarketOpen()) return true;
        com.stardew.craft.network.ObjectDialogueService.show(player, "stardewcraft.night_market.shop.closed");
        return false;
    }

    private static void openShop(ServerPlayer player, String shopId) {
        if (player == null || !canOpenBoatShop(player)) {
            return;
        }
        ShopRegistry.ShopDefinition shop = ShopRegistry.get(shopId);
        if (shop == null) {
            return;
        }

        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer(shopId, shop, player);
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(
            shopId,
            PlayerStardewDataAPI.getMoney(player),
            items,
            shop.ownerNpcId(),
            shop.ownerDialogue(),
            new ArrayList<>(shop.acceptedSellTypes())
        ));
    }

    static void removeTravelingCart(ServerLevel level) {
        level.getEntitiesOfClass(TravelingCartEntity.class, travelingCartScanBox(),
            entity -> entity.getTags().contains(TRAVELING_CART_MARKER_TAG))
            .forEach(Entity::discard);
    }

    private static AABB travelingCartScanBox() {
        return new AABB(TRAVELING_CART_POS).inflate(4.0D);
    }

    private static boolean isStardewLevel(ServerLevel level) {
        return level != null && ModDimensions.STARDEW_VALLEY.equals(level.dimension());
    }
}
