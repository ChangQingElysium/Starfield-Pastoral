package com.stardew.craft.client;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/** Client copy of the server-built archive facts (crop seasons, gift tastes) used by the JEI archive pages. */
public final class ClientArchiveCatalog {
    public static final int LOVED = 0, LIKED = 1, NEUTRAL = 2, DISLIKED = 3, HATED = 4;

    private static volatile Snapshot current = Snapshot.EMPTY;

    private ClientArchiveCatalog() {
    }

    public static Snapshot snapshot() {
        return current;
    }

    public static void replace(Snapshot snapshot) {
        current = snapshot == null ? Snapshot.EMPTY : snapshot;
    }

    public static void clear() {
        current = Snapshot.EMPTY;
    }

    /** @param tastesByItem item id → per-NPC taste (NPC ids in {@link #npcs}); NPCs not listed are neutral. */
    /** A shop that buys items of the given type keys from the player. */
    public record Buyer(String shopId, String ownerNpcId, List<String> typeKeys) {
        public Buyer {
            typeKeys = List.copyOf(typeKeys);
        }
    }

    public record Snapshot(boolean synced, Map<ResourceLocation, Integer> cropSeasonMasks, List<String> npcs,
                           Map<ResourceLocation, Map<String, Integer>> tastesByItem, List<Buyer> buyers) {
        public static final Snapshot EMPTY = new Snapshot(false, Map.of(), List.of(), Map.of(), List.of());

        public Snapshot {
            buyers = List.copyOf(buyers);
            cropSeasonMasks = Map.copyOf(cropSeasonMasks);
            npcs = List.copyOf(npcs);
            tastesByItem = Map.copyOf(tastesByItem);
        }

        /** Season mask of the crop block, or -1 when the server did not say. */
        public int seasonMask(ResourceLocation cropBlock) {
            Integer mask = cropSeasonMasks.get(cropBlock);
            return mask == null ? -1 : mask;
        }

        public int taste(ResourceLocation item, String npc) {
            Map<String, Integer> row = tastesByItem.get(item);
            Integer taste = row == null ? null : row.get(npc);
            return taste == null ? NEUTRAL : taste;
        }
    }
}
