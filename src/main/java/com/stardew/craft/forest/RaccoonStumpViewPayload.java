package com.stardew.craft.forest;

import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record RaccoonStumpViewPayload(RaccoonStumpLayout layout, int berryDay) implements CustomPacketPayload {
    public interface ClientView {
        RaccoonStumpLayout stardewcraft$currentStump();
        int stardewcraft$berryDay();
        void stardewcraft$stumpLayout(RaccoonStumpLayout layout, int day);
    }

    public static final Type<RaccoonStumpViewPayload> TYPE = new Type<>(new ResourceLocation(
            "stardewcraft", "raccoon_stump_view"));
    public static final StreamCodec<FriendlyByteBuf, RaccoonStumpViewPayload> CODEC = StreamCodec.of(
            (buf, packet) -> { buf.writeEnum(packet.layout); buf.writeInt(packet.berryDay); },
            buf -> new RaccoonStumpViewPayload(buf.readEnum(RaccoonStumpLayout.class), buf.readInt()));
    @Override public Type<RaccoonStumpViewPayload> type() { return TYPE; }

    public static void handle(RaccoonStumpViewPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (net.minecraft.client.Minecraft.getInstance().level instanceof ClientView view)
                view.stardewcraft$stumpLayout(packet.layout, packet.berryDay);
        });
    }
}
