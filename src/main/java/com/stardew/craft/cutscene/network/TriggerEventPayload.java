package com.stardew.craft.cutscene.network;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.data.EventData;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Server → Client: tells the client to start playing an event.
 * Used by debug commands and time_check triggers.
 */
public record TriggerEventPayload(String eventId, long sessionId, java.util.List<String> answers) implements CustomPacketPayload {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final Type<TriggerEventPayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "trigger_event"));

    public static final StreamCodec<ByteBuf, TriggerEventPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, TriggerEventPayload::eventId,
            ByteBufCodecs.VAR_LONG, TriggerEventPayload::sessionId,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), TriggerEventPayload::answers,
            TriggerEventPayload::new);

    @SuppressWarnings("null")
    public static void handle(TriggerEventPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> play(payload.eventId, payload.sessionId, payload.answers, null));
    }

    static void play(String id, long session, java.util.List<String> answers, FarmVisitPayload.Farmer farmer) {
        EventData data = EventRegistry.getById(id);
        if (data == null) LOGGER.warn("Client EventRegistry has no event '{}'", id);
        if (data == null || !EventPlayer.get().start(data, session, answers, farmer)) {
            PacketDistributor.sendToServer(new AbortCutscenePayload(id, session));
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
