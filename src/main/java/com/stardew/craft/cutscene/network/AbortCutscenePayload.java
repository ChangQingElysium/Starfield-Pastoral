package com.stardew.craft.cutscene.network;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Release the matching playback when its viewer leaves or the client cannot start it. */
public record AbortCutscenePayload(String eventId, long sessionId) implements CustomPacketPayload {
    public static final Type<AbortCutscenePayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "abort_cutscene"));

    public static final StreamCodec<ByteBuf, AbortCutscenePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AbortCutscenePayload::eventId,
            ByteBufCodecs.VAR_LONG, AbortCutscenePayload::sessionId,
            AbortCutscenePayload::new);

    @SuppressWarnings("null")
    public static void handle(AbortCutscenePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                com.stardew.craft.cutscene.runtime.EventPlayer.get().cancelFromServer(payload.eventId, payload.sessionId);
                return;
            }
            boolean aborted = com.stardew.craft.cutscene.server.ServerCutsceneTracker.abortSession(
                    player, payload.sessionId, payload.eventId);
            if (aborted) {
                com.stardew.craft.festival.ActiveFestivalHandlers
                        .onCutsceneUnavailable(player, payload.eventId);
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
