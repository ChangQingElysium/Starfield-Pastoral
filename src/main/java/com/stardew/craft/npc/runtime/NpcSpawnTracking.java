package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcSpawnManager.*;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Tracking of the one official entity per resident: lookup, duplicate cleanup, stale-entry recovery and discard.
 * Moved verbatim out of {@link NpcSpawnManager} (docs/refactor-roadmap-2026-12.md, step 2b).
 */
final class NpcSpawnTracking {
    private NpcSpawnTracking() {
    }

    static Map<String, StardewNpcEntity> collectAndDeduplicateLoaded(ServerLevel level, Set<String> implementedIds) {
        List<StardewNpcEntity> all = getCachedAllNpcs(level);
        Map<String, StardewNpcEntity> byId = new LinkedHashMap<>();
        List<StardewNpcEntity> toDiscard = new ArrayList<>();

        for (StardewNpcEntity entity : all) {
            if (entity.isRemoved() || !entity.isAlive()) {
                continue;
            }
            if (entity.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)) {
                continue;
            }
            String id = entity.getNpcId();
            String canonicalId = canonicalNpcId(id);
            // Joja NPCs 完全由 JojaNpcEvents 管理 —— 不入这里的 byId 去重表也不加入 discard 列表。
            if (com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(canonicalId)) {
                continue;
            }
            if (canonicalId == null || canonicalId.isBlank() || !implementedIds.contains(canonicalId)) {
                toDiscard.add(entity);
                continue;
            }

            StardewNpcEntity keep = byId.putIfAbsent(canonicalId, entity);
            if (keep != null && keep != entity) {
                toDiscard.add(entity);
            }
        }

        for (StardewNpcEntity duplicate : toDiscard) {
            discardWithReason(duplicate, "collect_deduplicate");
        }

        for (Map.Entry<String, StardewNpcEntity> entry : byId.entrySet()) {
            TRACKED_NPC_UUIDS.put(entry.getKey(), entry.getValue().getUUID());
        }

        return byId;
    }


    static void cleanupUnknownAndDuplicated(ServerLevel level, Set<String> implementedIds) {
        List<StardewNpcEntity> all = getCachedAllNpcs(level);
        Set<String> seen = new HashSet<>();

        for (StardewNpcEntity entity : all) {
            if (entity.isRemoved() || !entity.isAlive()) {
                continue;
            }
            if (entity.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)) {
                continue;
            }
            String id = canonicalNpcId(entity.getNpcId());
            // Joja Mart NPCs are managed exclusively by JojaNpcEvents (骆驼商人同款独立生命周期)。
            // 不要让通用 sweep 碰它们 —— 否则 profile 尚未加载时会被当作 "unknown" 清掉。
            if (com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(id)) {
                continue;
            }
            if (id == null || id.isBlank() || !implementedIds.contains(id)) {
                discardWithReason(entity, "sweep_unknown_or_unimplemented");
                continue;
            }

            if (!seen.add(id)) {
                discardWithReason(entity, "sweep_duplicate_same_id");
                continue;
            }

            TRACKED_NPC_UUIDS.put(id, entity.getUUID());
        }
    }


    static boolean hasTrackedNpc(ServerLevel level, String npcId) {
        String canonicalId = canonicalNpcId(npcId);
        UUID tracked = TRACKED_NPC_UUIDS.get(canonicalId);
        if (tracked == null) {
            StardewNpcEntity byId = findLoadedNpcById(level, canonicalId, null);
            if (byId != null) {
                TRACKED_NPC_UUIDS.put(canonicalId, byId.getUUID());
                TRACKED_MISS_COUNTS.put(canonicalId, 0);
                return true;
            }
            return false;
        }

        var entity = level.getEntity(tracked);
        if (!(entity instanceof StardewNpcEntity npc)) {
            StardewNpcEntity byId = findLoadedNpcById(level, canonicalId, null);
            if (byId != null) {
                TRACKED_NPC_UUIDS.put(canonicalId, byId.getUUID());
                TRACKED_MISS_COUNTS.put(canonicalId, 0);
                return true;
            }
            // Entity not found — likely in an unloaded chunk. Do NOT evict the
            // tracked UUID or increment miss count here; let the caller's
            // miss-count logic handle respawn decisions. Evicting prematurely
            // causes the classic "spawn new → old chunk loads → duplicate" race.
            return false;
        }

        // Removed/dead entities can remain addressable by UUID briefly; treat them as missing
        // so prototype respawn can recover immediately.
        if (npc.isRemoved() || !npc.isAlive()) {
            TRACKED_NPC_UUIDS.remove(canonicalId);
            TRACKED_MISS_COUNTS.put(canonicalId, TRACKED_MISS_COUNTS.getOrDefault(canonicalId, 0) + 1);
            return false;
        }

        if (!canonicalId.equals(canonicalNpcId(npc.getNpcId()))) {
            TRACKED_NPC_UUIDS.remove(canonicalId);
            TRACKED_MISS_COUNTS.put(canonicalId, TRACKED_MISS_COUNTS.getOrDefault(canonicalId, 0) + 1);
            return false;
        }
        TRACKED_MISS_COUNTS.put(canonicalId, 0);
        return true;
    }


    static StardewNpcEntity findLoadedNpcById(ServerLevel level, String canonicalNpcId, UUID excludeUuid) {
        if (level == null || canonicalNpcId == null || canonicalNpcId.isBlank()) {
            return null;
        }
        for (StardewNpcEntity entity : getCachedAllNpcs(level)) {
            if (entity.isRemoved() || !entity.isAlive()) {
                continue;
            }
            if (entity.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)) {
                continue;
            }
            if (excludeUuid != null && excludeUuid.equals(entity.getUUID())) {
                continue;
            }
            if (canonicalNpcId.equals(canonicalNpcId(entity.getNpcId()))) {
                return entity;
            }
        }
        return null;
    }


    static void reconcileSingletonByNpcId(ServerLevel level, String canonicalNpcId, UUID preferredUuid) {
        if (level == null || canonicalNpcId == null || canonicalNpcId.isBlank()) {
            return;
        }

        StardewNpcEntity keeper = null;
        if (preferredUuid != null) {
            var preferred = level.getEntity(preferredUuid);
            if (preferred instanceof StardewNpcEntity preferredNpc
                && !preferredNpc.isRemoved()
                && preferredNpc.isAlive()
                && canonicalNpcId.equals(canonicalNpcId(preferredNpc.getNpcId()))) {
                keeper = preferredNpc;
            }
        }

        List<StardewNpcEntity> sameId = new ArrayList<>();
        for (StardewNpcEntity entity : getCachedAllNpcs(level)) {
            if (entity.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)) {
                continue;
            }
            if (!canonicalNpcId.equals(canonicalNpcId(entity.getNpcId()))) {
                continue;
            }
            sameId.add(entity);
            if (keeper == null && !entity.isRemoved() && entity.isAlive()) {
                keeper = entity;
            }
        }

        if (keeper == null) {
            return;
        }

        for (StardewNpcEntity entity : sameId) {
            if (entity == keeper) {
                continue;
            }
            discardWithReason(entity, "join_singleton_reconcile");
        }

        TRACKED_NPC_UUIDS.put(canonicalNpcId, keeper.getUUID());
        TRACKED_MISS_COUNTS.put(canonicalNpcId, 0);
    }


    /** Checks the resident's actual tile, including maps with a relocated schedule point. */
    public static StardewNpcEntity getTrackedNpcAtPoint(ServerLevel level, String npcId, String pointId) {
        var resident = getTrackedNpc(level, npcId);
        var point = resident == null ? null : NpcRoutePlanner.pointFromConfig(level, pointId, null);
        return point != null && resident.blockPosition().equals(BlockPos.containing(point)) ? resident : null;
    }


    public static StardewNpcEntity getTrackedNpc(ServerLevel level, String npcId) {
        if (level == null || npcId == null || npcId.isBlank()) {
            return null;
        }

        String canonicalId = canonicalNpcId(npcId);
        UUID tracked = TRACKED_NPC_UUIDS.get(canonicalId);
        if (tracked == null) {
            return null;
        }

        var entity = level.getEntity(tracked);
        // entity == null almost always means "chunk currently unloaded", NOT "entity gone".
        // Do NOT evict the tracked UUID here — doing so caused duplicate prototype
        // respawn (e.g. Sandy) when her Oasis chunk unloaded while the player was in
        // another dimension. Mirror the safe behaviour already present in hasTrackedNpc.
        if (entity == null) {
            return null;
        }

        if (!(entity instanceof StardewNpcEntity npc) || npc.isRemoved() || !npc.isAlive()) {
            TRACKED_NPC_UUIDS.remove(canonicalId);
            return null;
        }

        if (!canonicalId.equals(canonicalNpcId(npc.getNpcId()))) {
            TRACKED_NPC_UUIDS.remove(canonicalId);
            return null;
        }

        return npc;
    }


    static boolean promoteStaleTrackedNpcToMissing(ServerLevel level,
                                                           String npcId,
                                                           UUID trackedUuid,
                                                           boolean miningDimension) {
        int unresolvedMisses = TRACKED_MISS_COUNTS.getOrDefault(npcId, 0) + 1;
        TRACKED_MISS_COUNTS.put(npcId, unresolvedMisses);
        if (unresolvedMisses < TRACKED_ENTITY_RECOVERY_MISSES) {
            return false;
        }

        Long lastSpawn = LAST_SPAWN_GAME_TIME.get(npcId);
        long now = level.getGameTime();
        if (lastSpawn != null && (now - lastSpawn) < RESPAWN_COOLDOWN_TICKS) {
            return false;
        }

        TRACKED_NPC_UUIDS.remove(npcId, trackedUuid);
        StardewCraft.LOGGER.warn(
            "[NPC_SPAWN] Recovering stale tracked NPC {} in {} after {} unresolved checks (tracked UUID: {})",
            npcId,
            miningDimension ? "mining" : "valley",
            unresolvedMisses,
            trackedUuid
        );
        return true;
    }


    static void discardWithReason(StardewNpcEntity npc, String reason) {
        if (npc == null || npc.isRemoved()) {
            return;
        }
        // discard() directly removes the entity from the world.
        // kill() does NOT work here because StardewNpcEntity.hurt() returns false (invulnerable).
        com.stardew.craft.api.v1.npc.StardewNpcLifecycleEvents
                .announceRemoved(npc.getNpcId(), npc, reason);
        npc.discard();
    }


    public static boolean isOfficialInstance(StardewNpcEntity npc) {
        if (npc == null || npc.isRemoved() || npc.level() == null || npc.level().isClientSide) {
            return false;
        }
        if (npc.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)) {
            return true;
        }
        String id = canonicalNpcId(npc.getNpcId());
        if (id == null || id.isBlank()) {
            return false;
        }
        // Joja NPCs 由 JojaNpcEvents 独立管理（不进 TRACKED_NPC_UUIDS）—— 始终视为官方实例。
        if (com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(id)) {
            return true;
        }
        UUID tracked = TRACKED_NPC_UUIDS.get(id);
        if (tracked == null) {
            // Only forgive during early boot (first 60 ticks) before initial sweep runs.
            // After that, untracked entities are NOT official.
            return !initialSweepDone;
        }
        return tracked.equals(npc.getUUID());
    }
}
