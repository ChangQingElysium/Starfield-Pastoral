package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.server.performance.TickingChunkIndex;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;


/** The chunk tick collects ticking chunks from the holders that can have one; see {@link TickingChunkIndex}. */
@Mixin(ServerChunkCache.class)
abstract class TickingChunkCacheMixin {
    @WrapOperation(method = "tickChunks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkMap;getChunks()Ljava/lang/Iterable;"))
    private Iterable<ChunkHolder> stardewcraft$tickingCandidates(ChunkMap chunkMap, Operation<Iterable<ChunkHolder>> getChunks) {
        it.unimi.dsi.fastutil.objects.ObjectArrayList<ChunkHolder> candidates = ((TickingChunkIndex.Map) chunkMap).stardewcraft$tickingCandidates();
        if (TickingChunkIndex.VERIFY) TickingChunkIndex.verify(getChunks.call(chunkMap), candidates);
        return candidates;
    }
}
