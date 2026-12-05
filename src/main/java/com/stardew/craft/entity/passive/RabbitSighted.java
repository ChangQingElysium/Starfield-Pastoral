package com.stardew.craft.entity.passive;

import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Only the observing client knows its current camera, projection and viewport. */
public record RabbitSighted(int entityId) implements CustomPacketPayload {
    public static final Type<RabbitSighted> TYPE = new Type<>(new ResourceLocation("stardewcraft:rabbit_sighted"));
    public static final StreamCodec<FriendlyByteBuf, RabbitSighted> CODEC = StreamCodec.of(
            (buf, report) -> buf.writeVarInt(report.entityId), buf -> new RabbitSighted(buf.readVarInt()));

    @Override public Type<RabbitSighted> type() { return TYPE; }

    public static void handle(RabbitSighted report, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer viewer && viewer.level().getEntity(report.entityId) instanceof WildRabbit rabbit)
                rabbit.sightedBy(viewer);
        });
    }
}
