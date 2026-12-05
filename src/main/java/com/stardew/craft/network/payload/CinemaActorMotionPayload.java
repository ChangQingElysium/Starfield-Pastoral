package com.stardew.craft.network.payload;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Transient visual motion on the recipient's own copy of a seated actor. */
public record CinemaActorMotionPayload(int entity, int shakeTicks) implements CustomPacketPayload {
    public static final Type<CinemaActorMotionPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft", "cinema_actor_motion"));
    public static final StreamCodec<FriendlyByteBuf, CinemaActorMotionPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeVarInt(p.entity); buf.writeVarInt(p.shakeTicks); },
            buf -> new CinemaActorMotionPayload(buf.readVarInt(), buf.readVarInt()));

    @Override public Type<CinemaActorMotionPayload> type() { return TYPE; }

    public static void handle(CinemaActorMotionPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null && level.getEntity(packet.entity) instanceof EventActorEntity actor) {
                if (packet.shakeTicks == 0) actor.startStoryHop(.28f);
                else actor.shakeDuringMovement(packet.shakeTicks, .055);
            }
        });
    }
}
