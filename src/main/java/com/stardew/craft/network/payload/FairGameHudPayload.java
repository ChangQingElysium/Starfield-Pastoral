package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record FairGameHudPayload(int game, int ticks, int score, int accuracy) implements CustomPacketPayload {
    public static final int FISHING = 1, GALLERY = 2;
    public static final FairGameHudPayload HIDDEN = new FairGameHudPayload(0, 0, 0, -1);
    public static final Type<FairGameHudPayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "fair_game_hud"));
    public static final StreamCodec<ByteBuf, FairGameHudPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FairGameHudPayload::game,
            ByteBufCodecs.VAR_INT, FairGameHudPayload::ticks,
            ByteBufCodecs.VAR_INT, FairGameHudPayload::score,
            ByteBufCodecs.VAR_INT, FairGameHudPayload::accuracy,
            FairGameHudPayload::new);

    @Override public Type<FairGameHudPayload> type() { return TYPE; }

    public static void handle(FairGameHudPayload data, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.festival.FairGameHud.update(data));
    }
}
