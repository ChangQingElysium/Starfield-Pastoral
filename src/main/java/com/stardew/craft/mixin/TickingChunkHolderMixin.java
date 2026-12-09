package com.stardew.craft.mixin;

import com.stardew.craft.server.performance.TickingChunkIndex;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import com.mojang.datafixers.util.Either;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Reports when a holder starts or stops being able to tick or save; see {@link TickingChunkIndex}. */
@Mixin(ChunkHolder.class)
abstract class TickingChunkHolderMixin implements TickingChunkIndex.Holder {
    // PORT(1.20.1): chunk futures carry Either<LevelChunk, ChunkLoadingFailure> instead of ChunkResult.
    @Shadow private volatile CompletableFuture<Either<LevelChunk, ChunkHolder.ChunkLoadingFailure>> tickingChunkFuture;
    @Shadow @Final private static CompletableFuture<Either<LevelChunk, ChunkHolder.ChunkLoadingFailure>> UNLOADED_LEVEL_CHUNK_FUTURE;
    @Shadow private boolean wasAccessibleSinceLastSave;
    @Shadow @Final private ChunkHolder.PlayerProvider playerProvider;
    @Unique private long stardewcraft$insertionSequence;
    @Unique private boolean stardewcraft$tickingCandidate;
    @Unique private boolean stardewcraft$saveCandidate;

    // updateFutures is the only place that replaces tickingChunkFuture; it and refreshAccessibility are the only
    // writers of wasAccessibleSinceLastSave.
    @Inject(method = "updateFutures", at = @At("RETURN"))
    private void stardewcraft$trackCandidates(ChunkMap chunkMap, Executor executor, CallbackInfo ci) {
        boolean candidate = tickingChunkFuture != UNLOADED_LEVEL_CHUNK_FUTURE;
        if (candidate != stardewcraft$tickingCandidate) {
            stardewcraft$tickingCandidate = candidate;
            ((TickingChunkIndex.Map) chunkMap).stardewcraft$tickingCandidateChanged((ChunkHolder) (Object) this, candidate);
        }
        stardewcraft$trackSaveCandidate((TickingChunkIndex.Map) chunkMap);
    }

    @Inject(method = "refreshAccessibility", at = @At("RETURN"))
    private void stardewcraft$trackRefreshedAccessibility(CallbackInfo ci) {
        if (playerProvider instanceof TickingChunkIndex.Map map) stardewcraft$trackSaveCandidate(map);
    }

    @Unique
    private void stardewcraft$trackSaveCandidate(TickingChunkIndex.Map map) {
        if (wasAccessibleSinceLastSave != stardewcraft$saveCandidate) {
            stardewcraft$saveCandidate = wasAccessibleSinceLastSave;
            map.stardewcraft$saveCandidateChanged((ChunkHolder) (Object) this, wasAccessibleSinceLastSave);
        }
    }

    @Override
    public long stardewcraft$insertionSequence() {
        return stardewcraft$insertionSequence;
    }

    @Override
    public void stardewcraft$setInsertionSequence(long sequence) {
        stardewcraft$insertionSequence = sequence;
    }

    @Override
    public boolean stardewcraft$tickingCandidate() {
        return stardewcraft$tickingCandidate;
    }

    @Override
    public boolean stardewcraft$saveCandidate() {
        return stardewcraft$saveCandidate;
    }
}
