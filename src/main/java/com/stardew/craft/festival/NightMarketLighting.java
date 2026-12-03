package com.stardew.craft.festival;

import java.util.BitSet;
import java.util.HashSet;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Publish the finished block light after a berth is installed, upgraded or removed. */
final class NightMarketLighting {
    private final ServerLevel level;
    private final HashSet<ChunkPos> chunks = new HashSet<>();

    NightMarketLighting(ServerLevel level) {
        this.level = level;
    }

    void changed(BlockPos pos, BlockState before, BlockState after) {
        int oldLight = before.getLightEmission(level, pos);
        int newLight = after.getLightEmission(level, pos);
        if (oldLight == newLight) return;
        int reach = Math.max(oldLight, newLight) - 1;
        for (int x = (pos.getX() - reach) >> 4; x <= (pos.getX() + reach) >> 4; x++) {
            for (int z = (pos.getZ() - reach) >> 4; z <= (pos.getZ() + reach) >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
    }

    void send() {
        var source = level.getChunkSource();
        chunks.removeIf(chunk -> !source.hasChunk(chunk.x, chunk.z));
        if (chunks.isEmpty()) return;
        var engine = source.getLightEngine();
        var pending = chunks.stream().map(chunk -> com.stardew.craft.port.PortLevels.waitForPendingTasks(engine, chunk.x, chunk.z))
                .toArray(CompletableFuture<?>[]::new);
        engine.tryScheduleUpdate();
        CompletableFuture.allOf(pending).thenRunAsync(() -> {
            for (var chunk : chunks) {
                var players = source.chunkMap.getPlayers(chunk, false);
                if (players.isEmpty()) continue;
                var packet = new ClientboundLightUpdatePacket(chunk, engine, new BitSet(), null);
                players.forEach(player -> player.connection.send(packet));
            }
        }, level.getServer());
    }
}
