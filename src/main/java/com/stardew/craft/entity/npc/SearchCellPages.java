package com.stardew.craft.entity.npc;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;

/**
 * Per-search memo of one value per block, stored in 8x8x8 pages. An A* expansion reads the cells around one node,
 * which nearly always share a page, so most reads skip the hash lookup a per-cell map needs.
 */
final class SearchCellPages {
    private final Long2ObjectOpenHashMap<Object[]> pages = new Long2ObjectOpenHashMap<>();
    private long lastKey;
    private Object[] last;

    /** The stored value, or null if this cell has none. */
    Object get(int x, int y, int z) {
        Object[] page = page(x, y, z, false);
        return page == null ? null : page[index(x, y, z)];
    }

    void put(int x, int y, int z, Object value) {
        page(x, y, z, true)[index(x, y, z)] = value;
    }

    void clear() {
        pages.clear();
        last = null;
    }

    private Object[] page(int x, int y, int z, boolean create) {
        long key = BlockPos.asLong(x >> 3, y >> 3, z >> 3);
        if (last != null && key == lastKey) return last;
        Object[] page = pages.get(key);
        if (page == null) {
            if (!create) return null;
            page = new Object[512];
            pages.put(key, page);
        }
        last = page;
        lastKey = key;
        return page;
    }

    private static int index(int x, int y, int z) {
        return ((x & 7) << 6) | ((y & 7) << 3) | (z & 7);
    }
}
