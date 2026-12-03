package com.stardew.craft.network.payload;

import com.stardew.craft.communitycenter.state.FarmCinema.Site;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record CinemaSitePayload(Site site, boolean opened) implements CustomPacketPayload {
    public static final Type<CinemaSitePayload> TYPE = new Type<>(new ResourceLocation("stardewcraft", "cinema_site"));
    public static final StreamCodec<FriendlyByteBuf, CinemaSitePayload> CODEC = StreamCodec.of(
            (buf, packet) -> { buf.writeEnum(packet.site()); buf.writeBoolean(packet.opened()); },
            buf -> new CinemaSitePayload(buf.readEnum(Site.class), buf.readBoolean()));
    @Override public Type<CinemaSitePayload> type() { return TYPE; }
    public static void handle(CinemaSitePayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level instanceof com.stardew.craft.client.CinemaSiteView view) view.stardewcraft$cinemaSite(packet.site(), packet.opened());
        });
    }
}
