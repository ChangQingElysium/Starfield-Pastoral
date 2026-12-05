package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record CinemaAudioPayload(Playback playback, ResourceLocation sound) implements CustomPacketPayload {
    // The first two wire values also read the original boolean effect/music packets.
    public enum Playback { EFFECT, LOOPING_MUSIC, FINITE_MUSIC }
    public CinemaAudioPayload(boolean music, ResourceLocation sound) {
        this(music ? Playback.LOOPING_MUSIC : Playback.EFFECT, sound);
    }
    public boolean music() { return playback != Playback.EFFECT; }
    public static final ResourceLocation SILENCE = new ResourceLocation("intentionally_empty");
    public static final Type<CinemaAudioPayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "cinema_audio"));
    public static final StreamCodec<FriendlyByteBuf, CinemaAudioPayload> CODEC = StreamCodec.of(
            (buf, cue) -> { buf.writeEnum(cue.playback); buf.writeResourceLocation(cue.sound); },
            buf -> new CinemaAudioPayload(buf.readEnum(Playback.class), buf.readResourceLocation()));
    @Override public Type<CinemaAudioPayload> type() { return TYPE; }
    public static void handle(CinemaAudioPayload cue, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.CinemaFilmAudio.play(cue));
    }
}
