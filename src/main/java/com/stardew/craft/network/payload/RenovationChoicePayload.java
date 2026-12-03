package com.stardew.craft.network.payload;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record RenovationChoicePayload(UUID visit, boolean confirm) implements CustomPacketPayload {
    public static final Type<RenovationChoicePayload> TYPE = new Type<>(new ResourceLocation("stardewcraft","renovation_choice"));
    public static final StreamCodec<FriendlyByteBuf,RenovationChoicePayload> CODEC = StreamCodec.of(
            (buf,p) -> { buf.writeUUID(p.visit); buf.writeBoolean(p.confirm); },
            buf -> new RenovationChoicePayload(buf.readUUID(),buf.readBoolean()));
    @Override public Type<RenovationChoicePayload> type() { return TYPE; }
    public static void handle(RenovationChoicePayload p, IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer player)
            com.stardew.craft.shop.RenovationVisit.choose(player,p.visit,p.confirm); });
    }
}
