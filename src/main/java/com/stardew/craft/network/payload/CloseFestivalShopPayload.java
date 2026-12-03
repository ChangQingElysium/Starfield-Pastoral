package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Dismiss the departing festival's counter without replacing a newer screen or cutscene. */
public record CloseFestivalShopPayload(String shopId) implements CustomPacketPayload {
    public static final Type<CloseFestivalShopPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "close_festival_shop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloseFestivalShopPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, CloseFestivalShopPayload::shopId, CloseFestivalShopPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CloseFestivalShopPayload message, IPayloadContext context) {
        context.enqueueWork(() -> close(message.shopId));
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static void close(String shopId) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen instanceof com.stardew.craft.client.gui.ShopScreen screen && screen.acceptsPurchaseResult(shopId)) {
            screen.onClose();
        }
    }
}
