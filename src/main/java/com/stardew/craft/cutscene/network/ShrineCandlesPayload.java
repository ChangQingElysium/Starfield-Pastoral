package com.stardew.craft.cutscene.network;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** The farm's persistent candle count, also sent to visiting players when the shrine comes into view. */
public record ShrineCandlesPayload(BlockPos site, int candles, boolean ignition) implements CustomPacketPayload {
    public static final Type<ShrineCandlesPayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID,"shrine_candles"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShrineCandlesPayload> STREAM_CODEC = StreamCodec.composite(
            com.stardew.craft.port.PortCodecs.BLOCK_POS, ShrineCandlesPayload::site, ByteBufCodecs.VAR_INT, ShrineCandlesPayload::candles,
            ByteBufCodecs.BOOL, ShrineCandlesPayload::ignition, ShrineCandlesPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(ShrineCandlesPayload value, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.render.GrandpaCandles.update(value));
    }
}
