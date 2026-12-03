package com.stardew.craft.cutscene.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record FestivalGateStatusPayload(long session, int token, int ready, int total) implements CustomPacketPayload {
    public static final Type<FestivalGateStatusPayload> TYPE = new Type<>(
        new ResourceLocation(StardewCraft.MODID, "festival_gate_status"));
    public static final StreamCodec<ByteBuf, FestivalGateStatusPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, FestivalGateStatusPayload::session, ByteBufCodecs.VAR_INT, FestivalGateStatusPayload::token,
        ByteBufCodecs.VAR_INT, FestivalGateStatusPayload::ready, ByteBufCodecs.VAR_INT, FestivalGateStatusPayload::total,
        FestivalGateStatusPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(FestivalGateStatusPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> EventPlayer.get().onFestivalGateStatus(packet));
    }
}
