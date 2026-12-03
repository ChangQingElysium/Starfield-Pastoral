package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Dismiss the departing festival's counter without replacing a newer screen or cutscene. */
public record CloseFestivalShopPayload(String shopId) implements CustomPacketPayload {
    public static final Type<CloseFestivalShopPayload> TYPE =
            new Type<>(new ResourceLocation(StardewCraft.MODID, "close_festival_shop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloseFestivalShopPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, CloseFestivalShopPayload::shopId, CloseFestivalShopPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(CloseFestivalShopPayload message, IPayloadContext context) {
        context.enqueueWork(() -> close(message.shopId));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void close(String shopId) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.screen instanceof com.stardew.craft.client.gui.ShopScreen screen && screen.acceptsPurchaseResult(shopId)) {
            screen.onClose();
        }
    }
}
