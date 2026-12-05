package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.CinemaScreenings;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record CinemaReadingAdvancePayload(UUID page) implements CustomPacketPayload {
    public static final Type<CinemaReadingAdvancePayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "cinema_reading_advance"));
    public static final StreamCodec<FriendlyByteBuf, CinemaReadingAdvancePayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeUUID(p.page), buf -> new CinemaReadingAdvancePayload(buf.readUUID()));

    @Override public Type<CinemaReadingAdvancePayload> type() { return TYPE; }

    public static void handle(CinemaReadingAdvancePayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer viewer) CinemaScreenings.acknowledge(viewer, packet.page);
        });
    }
}
