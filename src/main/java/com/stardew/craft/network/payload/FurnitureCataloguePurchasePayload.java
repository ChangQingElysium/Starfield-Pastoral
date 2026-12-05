package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.FurnitureCatalogueBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client → Server: player requested a free item from the Furniture Catalogue.
 * Sends item ID directly (not index-based) because the catalogue list is
 * dynamically built and filtered client-side.
 */
@SuppressWarnings("null")
public record FurnitureCataloguePurchasePayload(
    String itemId,
    int    quantity
) implements CustomPacketPayload {

    public static final Type<FurnitureCataloguePurchasePayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "furniture_catalogue_purchase"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FurnitureCataloguePurchasePayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, FurnitureCataloguePurchasePayload::itemId,
            ByteBufCodecs.INT,         FurnitureCataloguePurchasePayload::quantity,
            FurnitureCataloguePurchasePayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FurnitureCataloguePurchasePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.quantity() <= 0) return;
            int qty;
            if (payload.itemId().startsWith("wallpaper:") || payload.itemId().startsWith("flooring:")) {
                if (!FurnitureCatalogueBlock.takeStyle(player, payload.itemId())) return;
                qty = 1;
            } else {
                var key = ResourceLocation.tryParse(payload.itemId());
                if (key == null) return;
                var item = BuiltInRegistries.ITEM.get(key);
                qty = FurnitureCatalogueBlock.take(player, item, payload.quantity());
                if (qty == 0) return;
            }

            // Send result back to client
            int money = com.stardew.craft.player.PlayerStardewDataAPI.getMoney(player);
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new FurnitureCatalogueResultPayload(true, money, payload.itemId(), qty));
        });
    }
}
