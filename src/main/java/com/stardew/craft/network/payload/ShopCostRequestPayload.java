package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.gingerisland.QiGemShop;
import com.stardew.craft.shop.ShopCostService;
import com.stardew.craft.shop.ShopRegistry;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Optional;

/** Client request for custom cost views of the currently open standard shop. */
public record ShopCostRequestPayload(
        String shopId
) implements CustomPacketPayload {
    public static final Type<ShopCostRequestPayload> TYPE =
            new Type<>(new ResourceLocation(
                    StardewCraft.MODID, "shop_cost_request"));
    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            ShopCostRequestPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8,
                    ShopCostRequestPayload::shopId,
                    ShopCostRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            ShopCostRequestPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player()
                    instanceof ServerPlayer player)) {
                return;
            }
            var shop = ShopRegistry.get(payload.shopId());
            if (shop != null) sendSnapshot(player, payload.shopId(), shop);
        });
    }

    static void sendSnapshot(ServerPlayer player, String shopId, ShopRegistry.ShopDefinition shop) {
        var festivalShop = com.stardew.craft.festival.ActiveFestivalShop.forShop(shop.shopId());
        if (festivalShop != null && !festivalShop.canTrade(player)) return;
        boolean qiShop = QiGemShop.SHOP_ID.equals(shop.shopId());
        if (qiShop && !QiGemShop.canTrade(player)) return;
        boolean vendor = com.stardew.craft.festival.desert.DesertFestivalVendorService.isRotatingVendorShop(shop.shopId());
        var items = ShopRegistry.getFilteredItemsForPlayer(
                shop.shopId(), shop, player);
        ResourceLocation defaultCurrency = ShopCostService.currencyForShop(shop.shopId());
        ArrayList<ShopCostSnapshotPayload.Row> rows =
                new ArrayList<>();
        for (int index = 0; index < items.size(); index++) {
            var resolved = ShopCostService.resolve(
                    player, shop.shopId(), items.get(index),
                    1, defaultCurrency);
            if (resolved.isEmpty()
                    || !resolved.get().modified()) {
                continue;
            }
            rows.add(ShopCostSnapshotPayload.row(
                    player, index, items.get(index).itemId(),
                    resolved.get().cost()));
        }
        PacketDistributor.sendToPlayer(
                player,
                new ShopCostSnapshotPayload(
                        shopId, rows, qiShop || vendor || "Traveler".equals(shopId) ? Optional.of(items) : Optional.empty()));
    }
}
