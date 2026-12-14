package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.server.performance.InsertionOrderedHolders;
import com.stardew.craft.server.performance.TickingChunkIndex;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the holders that may tick or save, in visibleChunkMap order; see {@link TickingChunkIndex}. */
@Mixin(ChunkMap.class)
abstract class TickingChunkMapMixin implements TickingChunkIndex.Map {
    @Shadow private volatile Long2ObjectLinkedOpenHashMap<ChunkHolder> visibleChunkMap;
    @Unique private final InsertionOrderedHolders stardewcraft$tickingCandidates = new InsertionOrderedHolders();
    @Unique private final InsertionOrderedHolders stardewcraft$saveCandidates = new InsertionOrderedHolders();
    @Unique private long stardewcraft$nextInsertion;

    // The updating map only puts holders that are absent from it, so each put appends; visibleChunkMap is a
    // clone of it and iterates in the same order.
    @WrapOperation(method = "updateChunkScheduling", at = @At(value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectLinkedOpenHashMap;put(JLjava/lang/Object;)Ljava/lang/Object;",
            remap = false))
    private Object stardewcraft$recordInsertion(Long2ObjectLinkedOpenHashMap<ChunkHolder> map, long chunkPos, Object holder,
                                                Operation<Object> put) {
        TickingChunkIndex.Holder indexed = (TickingChunkIndex.Holder) holder;
        indexed.stardewcraft$setInsertionSequence(stardewcraft$nextInsertion++);
        stardewcraft$tickingCandidates.inserted((ChunkHolder) holder, indexed.stardewcraft$tickingCandidate());
        stardewcraft$saveCandidates.inserted((ChunkHolder) holder, indexed.stardewcraft$saveCandidate());
        return put.call(map, chunkPos, holder);
    }

    // The eager save pass: only holders accessible since their last save can do anything in saveChunkIfNeeded.
    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE",
            target = "Lit/unimi/dsi/fastutil/longs/Long2ObjectLinkedOpenHashMap;values()Lit/unimi/dsi/fastutil/objects/ObjectCollection;",
            remap = false))
    private ObjectCollection<ChunkHolder> stardewcraft$saveCandidatesOnly(Long2ObjectLinkedOpenHashMap<ChunkHolder> map,
                                                                         Operation<ObjectCollection<ChunkHolder>> values) {
        if (map != visibleChunkMap) return values.call(map);
        ObjectArrayList<ChunkHolder> candidates = stardewcraft$saveCandidates();
        if (TickingChunkIndex.VERIFY) TickingChunkIndex.verifySaves(values.call(map), candidates);
        return candidates;
    }

    @Override
    public void stardewcraft$tickingCandidateChanged(ChunkHolder holder, boolean candidate) {
        stardewcraft$tickingCandidates.set(holder, candidate);
    }

    @Override
    public void stardewcraft$saveCandidateChanged(ChunkHolder holder, boolean candidate) {
        stardewcraft$saveCandidates.set(holder, candidate);
    }

    @Override
    public ObjectArrayList<ChunkHolder> stardewcraft$tickingCandidates() {
        return stardewcraft$tickingCandidates.ordered(visibleChunkMap);
    }

    @Override
    public ObjectArrayList<ChunkHolder> stardewcraft$saveCandidates() {
        return stardewcraft$saveCandidates.ordered(visibleChunkMap);
    }
}
