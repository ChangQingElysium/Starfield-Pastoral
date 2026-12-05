package com.stardew.craft.world;

import java.util.HashSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Send the final light field to viewers who may already have the old terrain cached. */
public final class StructureLighting {
    private StructureLighting() {}

    public static void afterPlacement(ServerLevel level, Stream<ChunkPos> edited) {
        var source = level.getChunkSource();
        var affected = new HashSet<ChunkPos>();
        edited.distinct().forEach(chunk -> ChunkPos.rangeClosed(chunk, 1).forEach(affected::add));
        affected.removeIf(chunk -> !source.hasChunk(chunk.x, chunk.z));
        if (affected.isEmpty()) return;
        var light = source.getLightEngine();
        var pending = affected.stream().map(chunk -> com.stardew.craft.port.PortLevels.waitForPendingTasks(light, chunk.x, chunk.z))
                .toArray(CompletableFuture<?>[]::new);
        light.tryScheduleUpdate();
        CompletableFuture.allOf(pending).thenRunAsync(() -> {
            for (var chunk : affected) {
                var watchers = source.chunkMap.getPlayers(chunk, false);
                if (watchers.isEmpty() || source.getChunkNow(chunk.x, chunk.z) == null) continue;
                var packet = new ClientboundLightUpdatePacket(chunk, light, null, null);
                watchers.forEach(player -> player.connection.send(packet));
            }
        }, level.getServer());
    }
}
