package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.sound.StardewMusicManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The furniture shakes for everyone nearby, while only its operator switches music. */
public record SamBoomboxPlayback(BlockPos pos) implements CustomPacketPayload {
    public static final Type<SamBoomboxPlayback> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "sam_boombox_playback"));
    public static final StreamCodec<ByteBuf, SamBoomboxPlayback> CODEC =
            BlockPos.STREAM_CODEC.map(SamBoomboxPlayback::new, SamBoomboxPlayback::pos);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SamBoomboxPlayback packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> StardewMusicManager.toggleSamBoombox(packet.pos));
    }
}
