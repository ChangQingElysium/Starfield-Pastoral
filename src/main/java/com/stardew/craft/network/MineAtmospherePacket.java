package com.stardew.craft.network;

import com.stardew.craft.mining.MineAtmosphere;
import com.stardew.craft.mining.MineFloorAddress;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Snapshot of the receiving player's physical mine room, including shared swarm time. */
public record MineAtmospherePacket(int wing, int floor, boolean dark, boolean dangerous, boolean quarry, int swarmTicks)
        implements CustomPacketPayload {
    public static final Type<MineAtmospherePacket> TYPE = new Type<>(new ResourceLocation("stardewcraft", "mine_atmosphere"));
    public static final StreamCodec<ByteBuf, MineAtmospherePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MineAtmospherePacket::wing, ByteBufCodecs.VAR_INT, MineAtmospherePacket::floor,
            ByteBufCodecs.BOOL, MineAtmospherePacket::dark, ByteBufCodecs.BOOL, MineAtmospherePacket::dangerous,
            ByteBufCodecs.BOOL, MineAtmospherePacket::quarry,
            ByteBufCodecs.VAR_INT, MineAtmospherePacket::swarmTicks, MineAtmospherePacket::new);

    public MineAtmospherePacket(MineFloorAddress room, MineAtmosphere atmosphere, int swarmTicks) {
        this(room.wing(), room.number(), atmosphere.dark(), atmosphere.dangerous(), atmosphere.quarry(), swarmTicks);
    }

    @Override public Type<MineAtmospherePacket> type() { return TYPE; }

    public static void handle(MineAtmospherePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.mining.ClientMineFog.receive(
                new MineFloorAddress(packet.wing, packet.floor),
                new MineAtmosphere(packet.floor, packet.dark, packet.dangerous, packet.quarry), packet.swarmTicks));
    }
}
