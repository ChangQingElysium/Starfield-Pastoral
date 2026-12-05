package com.stardew.craft.shop;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-side handler for Sandy's Oasis shop interactions.
 * SDV parity: Data/Shops.json → "OasisShop" section.
 */
@SuppressWarnings("null")
public final class SandyService {

    // Counter area: player must be inside this AABB to trigger shop.
    // User coordinates: (-251,29,-147) to (-256,32,-148)
    private static final int COUNTER_MIN_X = -256;
    private static final int COUNTER_MAX_X = -251;
    private static final int COUNTER_MIN_Y = 29;
    private static final int COUNTER_MAX_Y = 32;
    private static final int COUNTER_MIN_Z = -148;
    private static final int COUNTER_MAX_Z = -147;

    // RANDOM_ITEMS orders the original shirt table by one System.Random.Next key per entry
    // before taking the first eligible sale. The first 127 rows are IDs 1000 through 1126.
    static String dailyShirt(long saveSeed, int absoluteDay) {
        var random = com.stardew.craft.util.StardewDeterministicRandom.create(absoluteDay, saveSeed / 2, 0);
        int selected = 1000;
        int lowest = random.nextInt();
        for (int id = 1001; id <= 1126; id++) {
            int rank = random.nextInt();
            if (rank < lowest) {
                selected = id;
                lowest = rank;
            }
        }
        var shirt = com.stardew.craft.item.cosmetic.StardewCosmeticItem.byQualifiedId("(S)" + selected);
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(shirt).toString();
    }

    private static final List<String> TUESDAY_SCONCES = List.of(
            "stardewcraft:light_3", "stardewcraft:light_4", "stardewcraft:light_5", "stardewcraft:light_6");

    static String dailyWallSconce(long saveSeed, int absoluteDay) {
        var random = com.stardew.craft.util.StardewDeterministicRandom.create(absoluteDay, saveSeed / 2, 0);
        // The earlier RandomShirt offer sorts all 303 entries of Data/Shirts before filtering them.
        for (int i = 0; i < 303; i++) random.nextInt();
        return TUESDAY_SCONCES.get(random.nextInt(TUESDAY_SCONCES.size()));
    }

    private SandyService() {}

    private static final ShopCounterFront CUSTOMER_AREA = new ShopCounterFront(COUNTER_MIN_X, COUNTER_MIN_Y,
            COUNTER_MIN_Z, COUNTER_MAX_X, COUNTER_MAX_Y, COUNTER_MAX_Z);

    public static boolean isPlayerAtCounter(ServerPlayer player) {
        return CUSTOMER_AREA.contains(player);
    }

    public static InteractionResult handleSandyInteraction(ServerPlayer player, StardewNpcEntity sandy) {
        // Face the player (west = -90 degrees = 270 degrees)
        sandy.setYRot(270f);
        sandy.setYHeadRot(270f);

        ShopRegistry.ShopDefinition shop = ShopRegistry.get("OasisShop");
        if (shop == null) return InteractionResult.PASS;

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer("OasisShop", shop, player);

        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            "OasisShop", money, items,
            shop.ownerNpcId(), shop.ownerDialogue(),
            new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);

        return InteractionResult.SUCCESS;
    }
}
