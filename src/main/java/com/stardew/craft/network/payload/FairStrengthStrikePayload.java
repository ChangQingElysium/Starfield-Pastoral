package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.festival.fair.FairStrengthGameService;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

@SuppressWarnings("null")
public record FairStrengthStrikePayload(net.minecraft.core.BlockPos machine, long attempt) implements CustomPacketPayload {
    public static final Type<FairStrengthStrikePayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "fair_strength_strike"));

    public static final StreamCodec<ByteBuf, FairStrengthStrikePayload> STREAM_CODEC =
        StreamCodec.composite(
            com.stardew.craft.port.PortCodecs.BLOCK_POS,
            FairStrengthStrikePayload::machine,
            ByteBufCodecs.VAR_LONG, FairStrengthStrikePayload::attempt,
            FairStrengthStrikePayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FairStrengthStrikePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                FairStrengthGameService.strike(player, payload.machine(), payload.attempt());
            }
        });
    }
}
