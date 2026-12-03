package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FairGalleryPosePayload(int playerId, int pose) implements CustomPacketPayload {
    public static final int FINISHED = 0, HOLDING = 1, DRAWING = 2;
    public static final Type<FairGalleryPosePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "fair_gallery_pose"));
    public static final StreamCodec<ByteBuf, FairGalleryPosePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FairGalleryPosePayload::playerId,
            ByteBufCodecs.VAR_INT, FairGalleryPosePayload::pose, FairGalleryPosePayload::new);

    @Override public Type<FairGalleryPosePayload> type() { return TYPE; }

    public static void handle(FairGalleryPosePayload data, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.festival.FairGalleryInput.pose(data));
    }
}
