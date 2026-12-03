package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.festival.fair.FairWheelGameService;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

@SuppressWarnings("null")
public record FairWheelWagerPayload(int wager, boolean green) implements CustomPacketPayload {
    public static final Type<FairWheelWagerPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "fair_wheel_wager"));

    public static final StreamCodec<ByteBuf, FairWheelWagerPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.INT,
            FairWheelWagerPayload::wager,
            ByteBufCodecs.BOOL,
            FairWheelWagerPayload::green,
            FairWheelWagerPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FairWheelWagerPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                FairWheelGameService.wager(player, payload.wager(), payload.green());
            }
        });
    }
}
