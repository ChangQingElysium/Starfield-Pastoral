package com.stardew.craft.block.shape;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Neighbour reads for shape code that the light engine also runs. Vanilla hands the light thread the
 * level itself, and a server level read off the main thread always queues a task on the main thread
 * and waits for it, even for a loaded chunk; during generation it waits for a chunk that is itself
 * waiting for light. Off the main thread these reads use the chunk the light engine reads its own
 * blocks from and fall back to the ordinary read only when that chunk is not there, so every read
 * returns the same state as before.
 */
public final class LightThreadReads {
    private LightThreadReads() {}

    public static BlockState state(BlockGetter level, BlockPos pos) {
        if (level instanceof ServerLevel server && !server.getServer().isSameThread() && !server.isOutsideBuildHeight(pos)) {
            var chunk = server.getChunkSource().getChunkForLighting(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null) return chunk.getBlockState(pos);
        }
        return level.getBlockState(pos);
    }
}
