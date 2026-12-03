package com.stardew.craft.network.payload;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record NightMarketCoffeePourPayload(long endsAt) implements CustomPacketPayload {
    public static final Type<NightMarketCoffeePourPayload> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:night_market_coffee_pour"));
    public static final StreamCodec<ByteBuf,NightMarketCoffeePourPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG,NightMarketCoffeePourPayload::endsAt,NightMarketCoffeePourPayload::new);
    @Override public Type<NightMarketCoffeePourPayload> type() { return TYPE; }
    public static void handle(NightMarketCoffeePourPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.cutscene.NightMarketCoffeePause.begin(payload.endsAt()));
    }
}
