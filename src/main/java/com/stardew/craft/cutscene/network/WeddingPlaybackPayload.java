package com.stardew.craft.cutscene.network;

import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.npc.runtime.NpcMarriage;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** A single cast and date shared by every viewer of this ceremony. */
public record WeddingPlaybackPayload(long sessionId, Cast cast) implements CustomPacketPayload {
    public record Cast(FarmVisitPayload.Farmer farmer, String name, boolean male, String spouse, boolean spouseMale,
                       int day, int season, List<String> absent, List<FarmVisitPayload.Farmer> guests,
                       java.util.Optional<FarmVisitPayload.Farmer> partner) {}

    public static final Type<WeddingPlaybackPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft:wedding_playback"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<FarmVisitPayload.Farmer>> GUESTS =
            FarmVisitPayload.FARMER_CODEC.apply(com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs.list());
    public static final StreamCodec<RegistryFriendlyByteBuf, WeddingPlaybackPayload> STREAM_CODEC = StreamCodec.of((buf, packet) -> {
        var cast = packet.cast;
        buf.writeVarLong(packet.sessionId);
        FarmVisitPayload.FARMER_CODEC.encode(buf, cast.farmer);
        buf.writeUtf(cast.name);
        buf.writeBoolean(cast.male);
        buf.writeUtf(cast.spouse);
        buf.writeBoolean(cast.spouseMale);
        buf.writeVarInt(cast.day);
        buf.writeVarInt(cast.season);
        buf.writeCollection(cast.absent, (b, name) -> b.writeUtf(name));
        GUESTS.encode(buf, cast.guests);
        buf.writeBoolean(cast.partner.isPresent());
        cast.partner.ifPresent(f -> FarmVisitPayload.FARMER_CODEC.encode(buf, f));
    }, buf -> new WeddingPlaybackPayload(buf.readVarLong(), new Cast(FarmVisitPayload.FARMER_CODEC.decode(buf),
            buf.readUtf(), buf.readBoolean(), buf.readUtf(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
            buf.readList(b -> b.readUtf()), GUESTS.decode(buf), buf.readBoolean() ? java.util.Optional.of(FarmVisitPayload.FARMER_CODEC.decode(buf)) : java.util.Optional.empty())));

    public static void handle(WeddingPlaybackPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var event = EventRegistry.getById(NpcMarriage.CEREMONY);
            if (event == null || !EventPlayer.get().startWedding(event, packet))
                PacketDistributor.sendToServer(new AbortCutscenePayload(NpcMarriage.CEREMONY, packet.sessionId));
        });
    }

    @Override public Type<WeddingPlaybackPayload> type() { return TYPE; }
}
