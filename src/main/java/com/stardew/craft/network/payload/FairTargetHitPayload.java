package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record FairTargetHitPayload(double x, double y, double z, int typeIndex) implements CustomPacketPayload {
    public static final Type<FairTargetHitPayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "fair_target_hit"));
    public static final StreamCodec<ByteBuf, FairTargetHitPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, FairTargetHitPayload::x,
            ByteBufCodecs.DOUBLE, FairTargetHitPayload::y,
            ByteBufCodecs.DOUBLE, FairTargetHitPayload::z,
            ByteBufCodecs.VAR_INT, FairTargetHitPayload::typeIndex,
            FairTargetHitPayload::new);

    @Override public Type<FairTargetHitPayload> type() { return TYPE; }

    public static void handle(FairTargetHitPayload data, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.festival.FairTargetImpact.hit(data));
    }
}
