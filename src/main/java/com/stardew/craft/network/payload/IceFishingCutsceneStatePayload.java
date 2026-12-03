package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.festival.client.IceFishingCutsceneClientState;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

@SuppressWarnings("null")
public record IceFishingCutsceneStatePayload(boolean playerWon, boolean anyPlayerWon, String winnerText) implements CustomPacketPayload {
    private static final int MAX_WINNER_TEXT_LENGTH = 32767;
    public static final Type<IceFishingCutsceneStatePayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "ice_fishing_cutscene_state"));

    public static final StreamCodec<FriendlyByteBuf, IceFishingCutsceneStatePayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeBoolean(payload.playerWon());
            buf.writeBoolean(payload.anyPlayerWon());
            buf.writeUtf(payload.winnerText() == null ? "" : payload.winnerText(), MAX_WINNER_TEXT_LENGTH);
        },
        buf -> new IceFishingCutsceneStatePayload(buf.readBoolean(), buf.readBoolean(), buf.readUtf(MAX_WINNER_TEXT_LENGTH))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(IceFishingCutsceneStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(IceFishingCutsceneStatePayload payload) {
        IceFishingCutsceneClientState.set(payload.playerWon(), payload.anyPlayerWon(), payload.winnerText());
    }
}
