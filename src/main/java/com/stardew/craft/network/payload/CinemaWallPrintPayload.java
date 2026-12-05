package com.stardew.craft.network.payload;

import com.stardew.craft.client.CinemaSiteView;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record CinemaWallPrintPayload(BlockPos root, int film) implements CustomPacketPayload {
    public static final Type<CinemaWallPrintPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft", "cinema_wall_print"));
    public static final StreamCodec<FriendlyByteBuf, CinemaWallPrintPayload> CODEC = StreamCodec.of(
            (buf, packet) -> { buf.writeBlockPos(packet.root()); buf.writeByte(packet.film()); },
            buf -> new CinemaWallPrintPayload(buf.readBlockPos(), buf.readUnsignedByte()));

    @Override public Type<CinemaWallPrintPayload> type() { return TYPE; }

    public static void handle(CinemaWallPrintPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (net.minecraft.client.Minecraft.getInstance().level instanceof CinemaSiteView view)
                view.stardewcraft$wallPrint(packet.root(), packet.film());
        });
    }
}
