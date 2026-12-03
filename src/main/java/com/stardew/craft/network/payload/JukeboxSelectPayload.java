package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.sound.JukeboxData;
import com.stardew.craft.event.JukeboxInteractHandler;
import com.stardew.craft.sound.JukeboxTrackRegistry;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端 → 服务端：玩家在唱片机 GUI 中选择了一首曲目。
 */
public record JukeboxSelectPayload(BlockPos pos, String trackId) implements CustomPacketPayload {

    @SuppressWarnings("null")
    public static final Type<JukeboxSelectPayload> TYPE = new Type<>(
            new ResourceLocation(StardewCraft.MODID, "jukebox_select"));

    public static final StreamCodec<ByteBuf, JukeboxSelectPayload> STREAM_CODEC = StreamCodec.composite(
            com.stardew.craft.port.PortCodecs.BLOCK_POS, JukeboxSelectPayload::pos,
            ByteBufCodecs.STRING_UTF8, JukeboxSelectPayload::trackId,
            JukeboxSelectPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @SuppressWarnings("null")
    public static void handle(JukeboxSelectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            // 距离检查
            if (player.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5,
                    payload.pos().getZ() + 0.5) > 64.0) {
                return;
            }

            if (!(player.level() instanceof ServerLevel serverLevel)) return;

            if (!serverLevel.getBlockState(payload.pos()).is(com.stardew.craft.block.ModBlocks.JUKEBOX.get())) return;
            if (JukeboxInteractHandler.selectionBlocked(serverLevel, payload.pos()) != null) return;
            var tracks = JukeboxTrackRegistry.availableIds(
                    com.stardew.craft.player.PlayerDataManager.getPlayerData(player).getSongsHeard());
            String trackId = payload.trackId();

            // 处理随机
            if (JukeboxTrackRegistry.RANDOM.equals(trackId)) {
                if (!tracks.isEmpty()) {
                    trackId = tracks.get(serverLevel.getRandom().nextInt(tracks.size()));
                } else {
                    return;
                }
            }

            if (!JukeboxTrackRegistry.TURN_OFF.equals(trackId) && !tracks.contains(trackId)) return;

            JukeboxData.get(serverLevel).setTrack(payload.pos(), trackId);
            for (var nearby : serverLevel.players()) {
                if (payload.pos().distToCenterSqr(nearby.position()) <= 4096) JukeboxInteractHandler.sync(nearby);
            }
        });
    }
}
