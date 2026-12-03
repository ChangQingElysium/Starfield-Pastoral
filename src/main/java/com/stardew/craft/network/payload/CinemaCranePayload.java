package com.stardew.craft.network.payload;

import com.stardew.craft.communitycenter.CraneMotion;
import com.stardew.craft.communitycenter.CraneBoard;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record CinemaCranePayload(int portal, CraneMotion motion, int hatch) implements CustomPacketPayload {
    public static final Type<CinemaCranePayload> TYPE=new Type<>(new ResourceLocation("stardewcraft:cinema_crane"));
    public static final StreamCodec<FriendlyByteBuf,CinemaCranePayload> CODEC =
            StreamCodec.of(CinemaCranePayload::write, CinemaCranePayload::read);

    private static void write(FriendlyByteBuf buffer, CinemaCranePayload packet) {
        var motion = packet.motion();
        buffer.writeVarInt(packet.portal());
        buffer.writeByte(motion.stage());
        buffer.writeLong(motion.start());
        buffer.writeFloat(motion.lockedX());
        buffer.writeFloat(motion.lockedZ());
        buffer.writeByte(motion.target());
        buffer.writeCollection(motion.bed().slots(), FriendlyByteBuf::writeVarInt);
        buffer.writeByte(packet.hatch());
    }

    private static CinemaCranePayload read(FriendlyByteBuf buffer) {
        int portal = buffer.readVarInt();
        int stage = buffer.readByte();
        long start = buffer.readLong();
        float x = buffer.readFloat(), z = buffer.readFloat();
        int target = buffer.readByte();
        var slots = buffer.readCollection(FriendlyByteBuf.limitValue(java.util.ArrayList<Integer>::new, CraneBoard.SIZE),
                FriendlyByteBuf::readVarInt);
        var motion = new CraneMotion(stage, start, x, z, target, new CraneBoard(slots));
        return new CinemaCranePayload(portal, motion, buffer.readByte());
    }

    @Override public Type<CinemaCranePayload> type() { return TYPE; }
    public static void handle(CinemaCranePayload p,IPayloadContext ctx) {
        ctx.enqueueWork(()->com.stardew.craft.client.CinemaCraneRenderer.receive(p));
    }
}
