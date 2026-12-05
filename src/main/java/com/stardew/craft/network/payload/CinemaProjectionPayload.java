package com.stardew.craft.network.payload;

import com.stardew.craft.communitycenter.CinemaReel.Shot;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** The server supplies the current shot, including the offset for late arrivals. */
public record CinemaProjectionPayload(int portal, Shot shot, int elapsed, int filmTick, boolean paused) implements CustomPacketPayload {
    public static final Type<CinemaProjectionPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft","cinema_projection"));
    public static final StreamCodec<FriendlyByteBuf,CinemaProjectionPayload> CODEC = StreamCodec.of(
            (buf,p) -> {
                buf.writeVarInt(p.portal);
                if (p.portal==0) return;
                buf.writeResourceLocation(p.shot.texture());
                buf.writeVarInt(p.shot.columns()); buf.writeVarInt(p.shot.rows()); buf.writeVarInt(p.shot.frames());
                buf.writeVarInt(p.shot.ticks()); buf.writeBoolean(p.shot.shake()); buf.writeVarInt(p.elapsed); buf.writeVarInt(p.filmTick); buf.writeBoolean(p.paused);
            }, buf -> {
                int portal=buf.readVarInt();
                if (portal==0) return off();
                var shot=new Shot(buf.readResourceLocation(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readVarInt(),buf.readBoolean());
                return new CinemaProjectionPayload(portal,shot,buf.readVarInt(),buf.readVarInt(),buf.readBoolean());
            });
    public static CinemaProjectionPayload off() { return new CinemaProjectionPayload(0,null,0,0,false); }
    @Override public Type<CinemaProjectionPayload> type() { return TYPE; }
    public static void handle(CinemaProjectionPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.stardew.craft.client.CinemaProjection.show(p));
    }
}
