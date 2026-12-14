package com.stardew.craft.server.performance;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.server.level.ChunkHolder;

import java.util.Comparator;

/**
 * A subset of a chunk map's holders, handed out in the order {@code visibleChunkMap} iterates them. See
 * {@link TickingChunkIndex} for why insertion sequence numbers give that order.
 */
public final class InsertionOrderedHolders {
    private static final Comparator<ChunkHolder> INSERTION_ORDER =
            Comparator.comparingLong(holder -> ((TickingChunkIndex.Holder) holder).stardewcraft$insertionSequence());

    private final ReferenceOpenHashSet<ChunkHolder> members = new ReferenceOpenHashSet<>();
    private final ObjectArrayList<ChunkHolder> ordered = new ObjectArrayList<>();
    /** Bumped when a holder joins, leaves or is re-inserted as a member: the ordered list must be rebuilt. */
    private int version;
    private int orderedVersion = -1;
    private Long2ObjectLinkedOpenHashMap<ChunkHolder> orderedFor;

    public void set(ChunkHolder holder, boolean member) {
        if (member ? members.add(holder) : members.remove(holder)) version++;
    }

    /**
     * A holder was (re)inserted into the chunk map with a new sequence number; {@code member} is its current flag.
     * Holders outside the set have no place in the ordered list, so their insertion leaves it valid.
     */
    public void inserted(ChunkHolder holder, boolean member) {
        if (member) {
            members.add(holder);
            version++;
        }
    }

    /**
     * Members present in {@code visible}, in its iteration order. The list is reused: callers may iterate it while
     * members change, and must not keep it past the next call.
     */
    public ObjectArrayList<ChunkHolder> ordered(Long2ObjectLinkedOpenHashMap<ChunkHolder> visible) {
        if (orderedVersion != version) {
            ordered.clear();
            // A holder that left the visible map was unloaded or is waiting to be; drop it so it can be collected.
            // If the chunk map takes it back, it is inserted again and re-added from its own flags.
            for (var it = members.iterator(); it.hasNext(); ) {
                ChunkHolder holder = it.next();
                if (visible.get(holder.getPos().toLong()) == holder) ordered.add(holder);
                else it.remove();
            }
            ordered.sort(INSERTION_ORDER);
        } else if (visible != orderedFor) {
            // No member joined or was re-inserted since the last build, and a new visible map only gains holders by
            // insertion, so the order stands; members can only have left the visible map.
            int kept = 0;
            for (int i = 0, n = ordered.size(); i < n; i++) {
                ChunkHolder holder = ordered.get(i);
                if (visible.get(holder.getPos().toLong()) == holder) ordered.set(kept++, holder);
                else members.remove(holder);
            }
            ordered.size(kept);
        }
        orderedFor = visible;
        orderedVersion = version;
        return ordered;
    }
}
