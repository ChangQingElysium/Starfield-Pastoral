package com.stardew.craft.block.shape;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * The one lazily filled shape cache blocks share. Entries are derived from model shapes, so every instance empties
 * itself on first use after {@link ModelVoxelShapeCache#clearAll()}, and shapes follow a resource reload instead of
 * keeping the geometry of the models they were first built from.
 *
 * <p>Within one generation it behaves exactly like the {@code ConcurrentHashMap.computeIfAbsent} it replaces: the same
 * key returns the same shape instance.
 */
public final class StateShapeCache<K, V> {
    private static final AtomicInteger GENERATION = new AtomicInteger();

    private final ConcurrentHashMap<K, V> entries = new ConcurrentHashMap<>();
    private volatile int generation = GENERATION.get();

    /** Called by {@link ModelVoxelShapeCache#clearAll()} after the model caches are emptied. */
    static void invalidateAll() {
        GENERATION.incrementAndGet();
    }

    private ConcurrentHashMap<K, V> current() {
        int now = GENERATION.get();
        if (generation != now) {
            entries.clear();
            generation = now;
        }
        return entries;
    }

    public V get(K key, Function<? super K, ? extends V> compute) {
        return current().computeIfAbsent(key, compute);
    }

    public V getIfPresent(K key) {
        return current().get(key);
    }

    public void put(K key, V value) {
        current().put(key, value);
    }

    /** Live view of the current generation, for diagnostics and tests that inspect or evict single entries. */
    public java.util.Map<K, V> view() {
        return current();
    }

    public int size() {
        return current().size();
    }

    public void clear() {
        entries.clear();
    }
}
