package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.CinemaNarration;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD)
public record CinemaReadingPayload(UUID page, String text, int color, Guest guest) implements CustomPacketPayload {
    public record Guest(String npc, String title, String snack, boolean portrait, boolean general, int friendship, boolean garble) {}

    public CinemaReadingPayload(UUID page, String text, int color) {
        this(page, text, color, null);
    }

    public static final Type<CinemaReadingPayload> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "cinema_reading"));
    public static final StreamCodec<FriendlyByteBuf, CinemaReadingPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUUID(p.page); buf.writeUtf(p.text, 256); buf.writeInt(p.color);
                buf.writeNullable(p.guest, (b, g) -> {
                    b.writeUtf(g.npc, 64); b.writeUtf(g.title, 256); b.writeUtf(g.snack, 256);
                    b.writeBoolean(g.portrait); b.writeBoolean(g.general); b.writeVarInt(g.friendship); b.writeBoolean(g.garble);
                });
            }, buf -> new CinemaReadingPayload(buf.readUUID(), buf.readUtf(256), buf.readInt(),
                    buf.readNullable(b -> new Guest(b.readUtf(64), b.readUtf(256), b.readUtf(256),
                            b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readBoolean()))));

    @Override public Type<CinemaReadingPayload> type() { return TYPE; }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToClient(CinemaAudioPayload.TYPE, CinemaAudioPayload.CODEC, CinemaAudioPayload::handle);
        registrar.playToClient(CinemaActorMotionPayload.TYPE, CinemaActorMotionPayload.CODEC, CinemaActorMotionPayload::handle);
        registrar.playToClient(TYPE, CODEC, CinemaReadingPayload::handle);
        registrar.playToServer(CinemaReadingAdvancePayload.TYPE, CinemaReadingAdvancePayload.CODEC,
                CinemaReadingAdvancePayload::handle);
    }

    public static void handle(CinemaReadingPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> CinemaNarration.receive(packet));
    }
}
