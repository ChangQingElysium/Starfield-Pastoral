package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FarmTotemChantPayload(int caster, long start) implements CustomPacketPayload {
    public static final Type<FarmTotemChantPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "farm_totem_chant"));
    public static final StreamCodec<ByteBuf, FarmTotemChantPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FarmTotemChantPayload::caster,
            ByteBufCodecs.VAR_LONG, FarmTotemChantPayload::start, FarmTotemChantPayload::new);
    @Override public Type<FarmTotemChantPayload> type() { return TYPE; }
    public static void handle(FarmTotemChantPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.cutscene.FarmTotemChant.begin(payload));
    }
}
