package com.stardew.craft.server.performance;

import com.stardew.craft.StardewCraft;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ChunkHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Vanilla {@code ServerChunkCache.tickChunks} walks every chunk holder of a level each tick (about 2,500 with one
 * player at view distance 10, most of them only loaded for world generation) to collect the few hundred whose
 * ticking future holds a chunk, and then shuffles that list with the level's random source.
 *
 * <p>Only holders whose ticking future is not the shared unloaded future can return a ticking chunk. The chunk map
 * keeps those holders and hands them to the walk in the order the full walk would meet them, so the collected list,
 * the shuffle and everything after it are unchanged. {@code visibleChunkMap} iterates in insertion order of the
 * updating map, which only appends holders that were absent, and every insertion is published by
 * {@code promoteChunkMap} before the next chunk tick, so the insertion sequence of each holder gives that order.
 *
 * <p>The eager save pass at the end of {@code ChunkMap.processUnloads} walks the same map each tick until 20 chunks
 * were saved or the tick's time is used up. A holder that was not accessible since its last save returns false from
 * {@code saveChunkIfNeeded} before touching anything, so the pass walks only the holders with that flag, in the same
 * order. The flag is only written by {@code updateFutures} and {@code refreshAccessibility}. Saves only write to disk;
 * vanilla already stops the pass by wall-clock time, so the fewer time checks only let it reach further in a tick.
 *
 * <p>STARDEWCRAFT_VERIFY_TICKING_CHUNKS=1 builds the vanilla lists as well and counts any difference.
 */
public final class TickingChunkIndex {
    public static final boolean VERIFY = "1".equals(System.getenv("STARDEWCRAFT_VERIFY_TICKING_CHUNKS"));
    public static final AtomicLong CHECKS = new AtomicLong();
    public static final AtomicLong MISMATCHES = new AtomicLong();
    public static final AtomicLong SAVE_CHECKS = new AtomicLong();
    public static final AtomicLong SAVE_MISMATCHES = new AtomicLong();

    private TickingChunkIndex() {}

    /** Implemented on ChunkHolder by TickingChunkHolderMixin. */
    public interface Holder {
        long stardewcraft$insertionSequence();

        void stardewcraft$setInsertionSequence(long sequence);

        boolean stardewcraft$tickingCandidate();

        boolean stardewcraft$saveCandidate();
    }

    /** Implemented on ChunkMap by TickingChunkMapMixin. */
    public interface Map {
        void stardewcraft$tickingCandidateChanged(ChunkHolder holder, boolean candidate);

        void stardewcraft$saveCandidateChanged(ChunkHolder holder, boolean candidate);

        /** Holders that may have a ticking chunk, in visibleChunkMap order. Read-only; valid until the next call. */
        ObjectArrayList<ChunkHolder> stardewcraft$tickingCandidates();

        /** Holders accessible since their last save, in visibleChunkMap order. Read-only; valid until the next call. */
        ObjectArrayList<ChunkHolder> stardewcraft$saveCandidates();
    }

    public static void verifySaves(Iterable<ChunkHolder> vanilla, List<ChunkHolder> candidates) {
        List<ChunkHolder> expected = new ArrayList<>();
        for (ChunkHolder holder : vanilla) {
            if (holder.wasAccessibleSinceLastSave()) expected.add(holder);
        }
        List<ChunkHolder> actual = new ArrayList<>();
        for (ChunkHolder holder : candidates) {
            if (holder.wasAccessibleSinceLastSave()) actual.add(holder);
        }
        SAVE_CHECKS.incrementAndGet();
        boolean same = expected.size() == actual.size() && actual.size() == candidates.size();
        for (int i = 0; same && i < expected.size(); i++) same = expected.get(i) == actual.get(i);
        if (!same && SAVE_MISMATCHES.incrementAndGet() <= 5) {
            StardewCraft.LOGGER.warn("[TICKING_CHUNKS] save candidates differ: vanilla {} chunks {}, indexed {} of {} chunks {}",
                    expected.size(), positions(expected), actual.size(), candidates.size(), positions(actual));
        }
    }

    public static void verify(Iterable<ChunkHolder> vanilla, List<ChunkHolder> candidates) {
        List<ChunkHolder> expected = new ArrayList<>();
        for (ChunkHolder holder : vanilla) {
            if (holder.getTickingChunk() != null) expected.add(holder);
        }
        List<ChunkHolder> actual = new ArrayList<>();
        for (ChunkHolder holder : candidates) {
            if (holder.getTickingChunk() != null) actual.add(holder);
        }
        CHECKS.incrementAndGet();
        boolean same = expected.size() == actual.size();
        for (int i = 0; same && i < expected.size(); i++) same = expected.get(i) == actual.get(i);
        if (!same && MISMATCHES.incrementAndGet() <= 5) {
            StardewCraft.LOGGER.warn("[TICKING_CHUNKS] collected list differs: vanilla {} chunks {}, indexed {} chunks {}",
                    expected.size(), positions(expected), actual.size(), positions(actual));
        }
    }

    private static String positions(List<ChunkHolder> holders) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.min(12, holders.size()); i++) out.append(holders.get(i).getPos()).append(' ');
        return out.toString();
    }
}
