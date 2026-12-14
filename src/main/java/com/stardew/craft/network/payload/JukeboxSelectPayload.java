package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.utility.MiniJukeboxBlock;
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

            var state = serverLevel.getBlockState(payload.pos());
            if (!(state.getBlock() instanceof MiniJukeboxBlock machine)) return;
            var root = machine.findMainPos(serverLevel, payload.pos(), state);
            if (root == null || JukeboxInteractHandler.selectionBlocked(serverLevel, root) != null) return;
            var tracks = JukeboxTrackRegistry.availableIds(
                    com.stardew.craft.player.PlayerDataManager.getPlayerData(player).getSongsHeard());
            String trackId = payload.trackId();

            if (MiniJukeboxBlock.isSaloonSite(serverLevel, root)) {
                if (tracks.contains(trackId)) com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                        new JukeboxPlayPayload(root, trackId));
                return;
            }
            // 处理随机
            if (JukeboxTrackRegistry.RANDOM.equals(trackId)) {
                if (!tracks.isEmpty()) {
                    trackId = tracks.get(serverLevel.getRandom().nextInt(tracks.size()));
                } else {
                    return;
                }
            }

            if (!JukeboxTrackRegistry.TURN_OFF.equals(trackId) && !tracks.contains(trackId)) return;

            var data = JukeboxData.get(serverLevel);
            boolean changed = !trackId.equals(data.getTrack(root));
            data.setTrack(root, trackId);
            var valley = serverLevel.getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
            boolean playing = !JukeboxTrackRegistry.TURN_OFF.equals(trackId)
                    && valley != null && !"GreenRain".equals(com.stardew.craft.weather.WeatherManager.getCurrentWeather(valley));
            MiniJukeboxBlock.showPlaying(serverLevel, root, playing);
            if (playing && changed) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE, root.getX() + 0.5,
                        root.getY() + 1.85, root.getZ() + 0.5, 4, 0.2, 0.12, 0.2, 0);
            }
            for (var nearby : serverLevel.players()) {
                if (root.distToCenterSqr(nearby.position()) <= 4096) JukeboxInteractHandler.sync(nearby);
            }
        });
    }
}
