package com.stardew.craft.network.payload;

import com.stardew.craft.communitycenter.TownExterior;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** A view change refreshes loaded facade chunks; a chunk watch refreshes just that chunk. */
public record CinemaSitePayload(TownExterior.View view, long chunk) implements CustomPacketPayload {
    public static final long ALL = Long.MIN_VALUE;
    public static final Type<CinemaSitePayload> TYPE = new Type<>(new ResourceLocation("stardewcraft", "cinema_site"));
    public static final StreamCodec<FriendlyByteBuf, CinemaSitePayload> CODEC = StreamCodec.of(
            (buf, packet) -> {
                var v = packet.view;
                buf.writeEnum(v.center()); buf.writeEnum(v.store()); buf.writeBoolean(v.admitted()); buf.writeBoolean(v.shopOpen());
                buf.writeBoolean(v.struck()); buf.writeVarInt(v.film()); buf.writeVarInt(v.upcoming()); buf.writeLong(packet.chunk);
            },
            buf -> new CinemaSitePayload(new TownExterior.View(buf.readEnum(TownExterior.class), buf.readEnum(TownExterior.class),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt()), buf.readLong()));
    @Override public Type<CinemaSitePayload> type() { return TYPE; }
    public static void handle(CinemaSitePayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null && level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && level instanceof com.stardew.craft.client.CinemaSiteView target)
                target.stardewcraft$cinemaSite(packet.view, packet.chunk);
        });
    }
}
