package com.stardew.craft.npc.runtime;

import com.stardew.craft.server.ServerScopedState;
import static com.stardew.craft.npc.runtime.NpcFixedResidents.*;

import static com.stardew.craft.npc.runtime.NpcSpawnTracking.*;

import com.stardew.craft.StardewCraft;
import com.google.gson.JsonObject;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.data.NpcCapabilityProfile;
import com.stardew.craft.npc.data.NpcDataRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Prototype spawner for a limited roster so NPCs are visible in-world quickly.
 */
@SuppressWarnings("null")
public final class NpcSpawnManager {
    private static final int FULL_SWEEP_INTERVAL_TICKS = 200;
    private static final int SPAWN_CHECK_INTERVAL_TICKS = 20;
    static final int RESPAWN_CONFIRM_MISSES = 10;
    static final int RESPAWN_COOLDOWN_TICKS = 400;
    static final int TRACKED_ENTITY_RECOVERY_MISSES = 30;
    private static final Set<String> FORCE_SPAWN_IDS = ServerScopedState.track("NpcSpawnManager.FORCE_SPAWN_IDS", java.util.Collections.synchronizedSet(new HashSet<>()));
    private static final Set<String> SUPPRESSED_SPAWN_IDS = ServerScopedState.track("NpcSpawnManager.SUPPRESSED_SPAWN_IDS", java.util.Collections.synchronizedSet(new HashSet<>()));




    private static int tickCounter;
    static boolean initialSweepDone;
    private static MinecraftServer activeServer;
    static final Map<String, UUID> TRACKED_NPC_UUIDS = ServerScopedState.track("NpcSpawnManager.TRACKED_NPC_UUIDS", new LinkedHashMap<>());
    static final Map<String, Integer> TRACKED_MISS_COUNTS = ServerScopedState.track("NpcSpawnManager.TRACKED_MISS_COUNTS", new LinkedHashMap<>());
    static final Map<String, Long> LAST_SPAWN_GAME_TIME = ServerScopedState.track("NpcSpawnManager.LAST_SPAWN_GAME_TIME", new LinkedHashMap<>());
    private static final Map<String, FestivalSpawnTarget> FESTIVAL_SPAWN_TARGETS = ServerScopedState.track("NpcSpawnManager.FESTIVAL_SPAWN_TARGETS", new LinkedHashMap<>());

    // ── Tick-scoped caches to avoid redundant world entity scans ──
    // Valley and mining levels share the same game clock, so they cannot share
    // one entity list without occasionally reading entities from the wrong level.
    private static final Map<ServerLevel, EntityScanCache> ENTITY_SCAN_CACHES = ServerScopedState.track("NpcSpawnManager.ENTITY_SCAN_CACHES", new IdentityHashMap<>());
    private static boolean cachedKentReturned;
    private static boolean cachedLeoRecruited;
    private static Set<String> cachedImplementedIds = Set.of();
    private static Map<String, NpcCapabilityProfile> cachedImplementedCapabilities = Map.of();

    private NpcSpawnManager() {
    }

    public static void prepareServerContext(ServerLevel level) {
        if (level != null) {
            ensureServerContext(level);
        }
    }

    public static void claimFestivalSpawnTarget(String owner, String npcId, Vec3 position, float yaw) {
        String canonicalId = canonicalNpcId(npcId);
        if (owner == null || owner.isBlank() || canonicalId == null || canonicalId.isBlank() || position == null) {
            return;
        }
        FESTIVAL_SPAWN_TARGETS.put(canonicalId, new FestivalSpawnTarget(owner.trim().toLowerCase(java.util.Locale.ROOT), position, yaw));
    }

    public static void releaseFestivalSpawnTargets(String owner) {
        if (owner == null || owner.isBlank()) {
            return;
        }
        String canonicalOwner = owner.trim().toLowerCase(java.util.Locale.ROOT);
        FESTIVAL_SPAWN_TARGETS.entrySet().removeIf(entry -> entry.getValue().owner().equals(canonicalOwner));
    }

    /**
     * Returns a cached list of all loaded StardewNpcEntity instances.
     * The list is refreshed at most once every 10 ticks to avoid expensive
     * world-scan overhead every single tick.
     */
    static List<StardewNpcEntity> getCachedAllNpcs(ServerLevel level) {
        long gameTime = level.getGameTime();
        EntityScanCache cache = ENTITY_SCAN_CACHES.computeIfAbsent(level, ignored -> new EntityScanCache());
        if (cache.gameTime == Long.MIN_VALUE
                || gameTime < cache.gameTime
                || gameTime - cache.gameTime >= 10) {
            // Iterate loaded entities. A world-sized AABB makes EntitySectionStorage
            // visit roughly 3.75 million X columns, even in an almost empty world.
            cache.entities = new ArrayList<>(level.getEntities(
                    EntityTypeTest.forClass(StardewNpcEntity.class), npc -> !npc.isSpectator()));
            cache.gameTime = gameTime;
        }
        return cache.entities;
    }

    /**
     * Returns cached implemented NPC IDs, refreshed when NpcDataRegistry changes.
     */
    private static Set<String> getCachedImplementedIds(ServerLevel level) {
        Map<String, NpcCapabilityProfile> capabilities = NpcDataRegistry.capabilities();
        boolean kentReturned = com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() >= 2;
        boolean leoRecruited = com.stardew.craft.gingerisland.HutFirstParrot.leoLivesOnIsland(level)
                && (!com.stardew.craft.gingerisland.LeoIslandHeartEvents.awayToday(level)
                || com.stardew.craft.gingerisland.LeoMainlandArrival.hasDeparted(level));
        if (capabilities != cachedImplementedCapabilities || kentReturned != cachedKentReturned || leoRecruited != cachedLeoRecruited) {
            cachedLeoRecruited = leoRecruited;
            cachedKentReturned = kentReturned;
            Set<String> ids = new HashSet<>();
            for (Map.Entry<String, NpcCapabilityProfile> entry : capabilities.entrySet()) {
                if (entry.getValue().implemented() && (leoRecruited || !"leo".equals(entry.getValue().npcId())) && (kentReturned || !"kent".equals(entry.getValue().npcId()))) {
                    ids.add(canonicalNpcId(entry.getValue().npcId()));
                }
            }
            cachedImplementedIds = ids;
            cachedImplementedCapabilities = capabilities;
        }
        return cachedImplementedIds;
    }

    /**
     * 标记指定 NPC 下次 tick 时立即生成，跳过 miss-count 和冷却检测。
     */
    public static void forceSpawnNpc(String npcId) {
        String canonicalId = canonicalNpcId(npcId);
        if (canonicalId == null || canonicalId.isBlank() || SUPPRESSED_SPAWN_IDS.contains(canonicalId)) {
            return;
        }
        FORCE_SPAWN_IDS.add(canonicalId);
    }

    /** Original v precondition: a villager in another room or unloaded chunk still counts. */
    public static boolean isVisibleInWorld(ServerLevel level, String npcId) {
        String id = canonicalNpcId(npcId);
        if (id == null || !getCachedImplementedIds(level).contains(id) || SUPPRESSED_SPAWN_IDS.contains(id)) return false;
        var state = NpcRuntimeDataManager.get(level).states().get(id);
        return state == null || !state.isHiddenOnDay(com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
    }

    /** End invisibleWarpOut in the original event script. Normal schedules resume next morning. */
    public static void hideForToday(ServerLevel level, String npcId) {
        var data = NpcRuntimeDataManager.get(level);
        data.getOrCreate(npcId).hideForDay(com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
        data.setDirty();
        UUID tracked = TRACKED_NPC_UUIDS.remove(npcId);
        if (tracked != null && level.getEntity(tracked) instanceof StardewNpcEntity actor) {
            discardWithReason(actor, "event_warp_out");
        }
        for (var actor : getCachedAllNpcs(level)) {
            if (!actor.isRemoved() && npcId.equals(canonicalNpcId(actor.getNpcId()))) discardWithReason(actor, "event_warp_out");
        }
        LAST_SPAWN_GAME_TIME.remove(npcId);
        TRACKED_MISS_COUNTS.remove(npcId);
    }

    public static void temporarilyRemoveNpc(ServerLevel level, String npcId) {
        if (level == null) {
            return;
        }
        String canonicalId = canonicalNpcId(npcId);
        if (canonicalId == null || canonicalId.isBlank()) {
            return;
        }
        SUPPRESSED_SPAWN_IDS.add(canonicalId);
        FORCE_SPAWN_IDS.remove(canonicalId);
        UUID trackedUuid = TRACKED_NPC_UUIDS.remove(canonicalId);
        TRACKED_MISS_COUNTS.remove(canonicalId);
        LAST_SPAWN_GAME_TIME.remove(canonicalId);

        if (trackedUuid != null && level.getEntity(trackedUuid) instanceof StardewNpcEntity trackedNpc) {
            discardWithReason(trackedNpc, "temporarily_removed");
        }
        for (StardewNpcEntity entity : getCachedAllNpcs(level)) {
            if (canonicalId.equals(canonicalNpcId(entity.getNpcId()))) {
                discardWithReason(entity, "temporarily_removed_duplicate");
            }
        }
    }

    public static void resumeNpcSpawn(String npcId) {
        String canonicalId = canonicalNpcId(npcId);
        if (canonicalId == null || canonicalId.isBlank()) {
            return;
        }
        SUPPRESSED_SPAWN_IDS.remove(canonicalId);
    }

    /** These entities have no chunk NBT to reload; a confirmed unload is not a missing-UUID guess. */
    public static void onNpcChunkUnloaded(ServerLevel level, StardewNpcEntity npc) {
        String id=canonicalNpcId(npc.getNpcId());
        if (!npc.getUUID().equals(TRACKED_NPC_UUIDS.get(id))) return;
        NpcActorPersistence.capture(npc);
        TRACKED_NPC_UUIDS.remove(id,npc.getUUID());
        TRACKED_MISS_COUNTS.remove(id);
        LAST_SPAWN_GAME_TIME.remove(id);
        ENTITY_SCAN_CACHES.remove(level);
        NpcCentralMovementService.resetMovementPlan(id);
        NpcExecutionCoordinator.cancel(npc);
        // Mining residents have their own per-tick recovery loop. A mining-only
        // request in the valley force set would keep its 20-tick sweep running every tick.
        if (!SUPPRESSED_SPAWN_IDS.contains(id) && !MINING_DIM_NPC_IDS.contains(id)) FORCE_SPAWN_IDS.add(id);
    }

    /** Leaving the simulation saves actual positions; it does not finish unseen routes by teleporting. */
    public static void onAllPlayersLeft(ServerLevel level) {
        for (String id : new java.util.ArrayList<>(TRACKED_NPC_UUIDS.keySet())) {
            if (MINING_DIM_NPC_IDS.contains(id)) continue;
            var npc=getTrackedNpc(level,id);
            if (npc==null) continue;
            NpcActorPersistence.capture(npc);
            npc.prepareForNpcRelocation();
            NpcCentralMovementService.resetMovementPlan(id);
        }
    }

    /**
     * Overnight recovery: after the date, weather, and 6:00 clock are authoritative,
     * snap loaded scheduled NPCs back to their resolved morning schedule target.
     */
    public static void resetScheduledNpcsForNewDay(ServerLevel level) {
        if (level == null || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())) {
            return;
        }

        ensureServerContext(level);
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);

        Set<String> implementedIds = getCachedImplementedIds(level);
        Map<String, StardewNpcEntity> loadedByNpcId = collectAndDeduplicateLoaded(level, implementedIds);
        Map<String, NpcRuntimeState> runtimeStates = NpcRuntimeDataManager.get(level).states();
        Vec3 sharedSpawn = Vec3.atCenterOf(level.getSharedSpawnPos());

        int moved = 0;
        int skipped = 0;
        for (Map.Entry<String, NpcCapabilityProfile> entry : NpcDataRegistry.capabilities().entrySet()) {
            NpcCapabilityProfile profile = entry.getValue();
            if (profile == null || !implementedIds.contains(profile.npcId())) {
                continue;
            }

            String npcId = canonicalNpcId(profile.npcId());
            if (npcId == null || npcId.isBlank()) {
                continue;
            }
            if (MINING_DIM_NPC_IDS.contains(npcId)) {
                continue;
            }
            if (com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(npcId)) {
                continue;
            }
            if (!NpcDataRegistry.schedules().containsKey(npcId)) {
                continue;
            }

            NpcRuntimeState state = runtimeStates.get(npcId);
            if (state == null) {
                skipped++;
                continue;
            }
            NpcScheduleRuntimeService.TargetPoint target = NpcScheduleRuntimeService.resolveWorldTarget(level, state, sharedSpawn);
            if(target==null && state.activeScheduleKey().isBlank()) {
                var pos=DefaultSpawnTable.json(DefaultSpawnTable.current().strict(npcId));
                Vec3 home=resolveConfiguredHome(level,pos);
                if(home!=null) target=new NpcScheduleRuntimeService.TargetPoint(home,false,false);
            }
            if (target == null || target.position() == null) {
                skipped++;
                continue;
            }

            StardewNpcEntity npc = getTrackedNpc(level, npcId);
            if (npc == null) {
                npc = loadedByNpcId.get(npcId);
            }
            if (npc == null || npc.isRemoved() || !npc.isAlive()) {
                skipped++;
                continue;
            }

            // A sleeper already at their real bed can get up and walk to the new day's first stop.
            var activity = npc.getScheduleActivityEvent();
            if ("bed".equals(activity.getString("support"))) {
                var bed = NpcSupportTarget.resolve(level, activity.getString("point"), npcId);
                if (bed != null && bed.block().asLong() == activity.getLong("block")
                        && npc.position().distanceToSqr(bed.approach()) < .25) {
                    skipped++;
                    continue;
                }
            }

            NpcChunkForceManager.ensureRouteTargetChunkForced(level, npcId, target.position());
            moveNpcToScheduleTarget(level, npc, target.position(), state);
            TRACKED_NPC_UUIDS.put(npcId, npc.getUUID());
            TRACKED_MISS_COUNTS.put(npcId, 0);
            NpcCentralMovementService.resetMovementPlan(npcId);
            moved++;
        }

        if (moved > 0 || skipped > 0) {
            StardewCraft.LOGGER.info("[NPC_DAILY_RESET] reset scheduled NPCs for new day: moved={}, skipped={}", moved, skipped);
        }
    }

    /**
     * Called when a player enters the Stardew Valley dimension.
     * Forces an immediate full sweep to clean up duplicates and snap NPCs.
     */
    public static void onPlayerEntered(ServerLevel level) {
        ENTITY_SCAN_CACHES.remove(level);
        Set<String> implementedIds = getCachedImplementedIds(level);
        Map<String, StardewNpcEntity> loadedByNpcId = collectAndDeduplicateLoaded(level, implementedIds);
        for (NpcCapabilityProfile profile : NpcDataRegistry.capabilities().values()) {
            if (profile == null || !implementedIds.contains(profile.npcId())) {
                continue;
            }
            String npcId = canonicalNpcId(profile.npcId());
            if (npcId == null || npcId.isBlank()
                    || MINING_DIM_NPC_IDS.contains(npcId)
                    || SUPPRESSED_SPAWN_IDS.contains(npcId)
                    || com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(npcId)
                    || loadedByNpcId.containsKey(npcId)) {
                continue;
            }
            // Ordinary NPCs are intentionally not serialized. Once their chunk unloads
            // there is no old entity to wait for, so recover immediately on re-entry.
            TRACKED_NPC_UUIDS.remove(npcId);
            TRACKED_MISS_COUNTS.remove(npcId);
            LAST_SPAWN_GAME_TIME.remove(npcId);
            FORCE_SPAWN_IDS.add(npcId);
        }
        initialSweepDone = true;
    }

    /**
     * Called when a StardewNpcEntity is about to join the level.
     * @return true if the entity should be rejected (event should be cancelled)
     */
    public static boolean onNpcJoin(ServerLevel level, StardewNpcEntity npc) {
        boolean isStardew = ModDimensions.STARDEW_VALLEY.equals(level.dimension());
        boolean isMining  = ModMiningDimensions.STARDEW_MINING.equals(level.dimension());
        if (!isStardew && !isMining) {
            return false;
        }

        ensureServerContext(level);

        String npcId = canonicalNpcId(npc.getNpcId());
        if (npcId == null || npcId.isBlank() || (("kent".equals(npcId) || "leo".equals(npcId)) && !getCachedImplementedIds(level).contains(npcId))) {
            return true;
        }
        // Joja NPCs 完全由 JojaNpcEvents 管理 —— 不进老追踪系统。
        // 顺带：加载出来的位置若偏离目标 → 立即 snap 到 Joja Mart，断开陈旧 NBT 的权威。
        if (com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(npcId)) {
            com.stardew.craft.joja.JojaNpcEvents.onJojaNpcJoin(npc, npcId);
            return false;
        }

        if (isSewerResident(level, npcId)) {
            enforceKrobusFixedPosition(npc);
        }

        UUID tracked = TRACKED_NPC_UUIDS.get(npcId);
        if (tracked == null) {
            TRACKED_NPC_UUIDS.put(npcId, npc.getUUID());
            reconcileSingletonByNpcId(level, npcId, npc.getUUID());
            return false;
        }

        if (tracked.equals(npc.getUUID())) {
            reconcileSingletonByNpcId(level, npcId, npc.getUUID());
            return false;
        }

        // A different entity with the same npcId is joining.
        // Check if the currently tracked entity is still alive and loaded.
        var existing = level.getEntity(tracked);
        if (existing instanceof StardewNpcEntity existingNpc
                && !existingNpc.isRemoved() && existingNpc.isAlive()) {
            // Tracked entity is alive → reject the newcomer entirely.
            return true;
        }

        // Tracked entity is gone or unloaded. However, it might still exist
        // serialised in an unloaded chunk. Reject this newcomer too if we spawned
        // one very recently (within cooldown), to avoid the classic
        // "spawn new → old chunk loads → 2 NPCs" race.
        Long lastSpawn = LAST_SPAWN_GAME_TIME.get(npcId);
        if (lastSpawn != null && (level.getGameTime() - lastSpawn) < RESPAWN_COOLDOWN_TICKS) {
            return true;
        }

        // Accept the newcomer as the canonical instance.
        TRACKED_NPC_UUIDS.put(npcId, npc.getUUID());
        reconcileSingletonByNpcId(level, npcId, npc.getUUID());
        return false;
    }

    public static void tick(ServerLevel level) {
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension())) {
            return;
        }

        ensureServerContext(level);

        DefaultSpawnTable spawnTable = DefaultSpawnTable.current();
        Set<String> implementedIds = getCachedImplementedIds(level);

        tickCounter++;

        if (!initialSweepDone) {
            cleanupUnknownAndDuplicated(level, implementedIds);
            initialSweepDone = true;
        } else if (tickCounter % FULL_SWEEP_INTERVAL_TICKS == 0) {
            cleanupUnknownAndDuplicated(level, implementedIds);
            // Proactively evict stale UUID mappings pointing to confirmed-dead entities.
            // Skip mining-dimension NPCs — they live in a different level so
            // level.getEntity() would return null and incorrectly evict them.
            // IMPORTANT: null means the entity's chunk is unloaded, NOT that it's gone.
            // Only evict when we have a positive confirmation of death/removal.
            TRACKED_NPC_UUIDS.entrySet().removeIf(e -> {
                if (MINING_DIM_NPC_IDS.contains(e.getKey())) return false;
                net.minecraft.world.entity.Entity ent = level.getEntity(e.getValue());
                return ent != null && (ent.isRemoved() || !ent.isAlive());
            });
        }

        if (tickCounter % SPAWN_CHECK_INTERVAL_TICKS != 0 && FORCE_SPAWN_IDS.isEmpty()) {
            return;
        }

        Map<String, StardewNpcEntity> loadedByNpcId = collectAndDeduplicateLoaded(level, implementedIds);

        var runtimeStates = NpcRuntimeDataManager.get(level).states();
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        for (Map.Entry<String, NpcCapabilityProfile> entry : NpcDataRegistry.capabilities().entrySet()) {
            NpcCapabilityProfile profile = entry.getValue();
            if (!implementedIds.contains(profile.npcId())) {
                continue;
            }
            String npcId = canonicalNpcId(profile.npcId());
            // Skip NPCs that belong in the mining dimension
            if (MINING_DIM_NPC_IDS.contains(npcId)) {
                continue;
            }
            var runtimeState = runtimeStates.get(npcId);
            if (SUPPRESSED_SPAWN_IDS.contains(npcId) || (runtimeState != null && runtimeState.isHiddenOnDay(today))) {
                FORCE_SPAWN_IDS.remove(npcId);
                StardewNpcEntity existing = loadedByNpcId.get(npcId);
                if (existing == null) existing = getTrackedNpc(level, npcId);
                if (existing != null) {
                    discardWithReason(existing, "suppressed_spawn_tick");
                }
                TRACKED_NPC_UUIDS.remove(npcId);
                TRACKED_MISS_COUNTS.remove(npcId);
                continue;
            }
            // Skip Joja Mart NPCs — handled by JojaNpcEvents (固定生成，与骆驼商人同套机制)
            if (com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(npcId)) {
                continue;
            }
            DefaultSpawnTable.Entry spawnEntry = spawnTable.lenient(npcId, profile.npcId());
            JsonObject pos = DefaultSpawnTable.json(spawnEntry);

            double x = 150.0D;
            double y = -13.0D;
            double z = 119.0D;
            float yaw = 0.0F;
            boolean homeAvailable = pos != null;
            if (pos != null) {
                DefaultSpawnTable.SpawnCoords coords = spawnEntry.coords();
                x = coords.hasX() ? coords.x() : x;
                y = coords.hasY() ? coords.y() : y;
                z = coords.hasZ() ? coords.z() : z;
                yaw = coords.hasYaw() ? coords.yaw() : yaw;
                if (pos.has("point")) {
                    Vec3 home = resolveConfiguredHome(level,pos);
                    // An explicitly referenced home must not silently fall back to stale XYZ.
                    homeAvailable = home != null;
                    if (home != null) { x=home.x; y=home.y; z=home.z; }
                }
            }

            boolean sewerResident = isSewerResident(level, npcId);
            if (sewerResident) {
                x = KROBUS_FIXED_X;
                y = KROBUS_FIXED_Y;
                z = KROBUS_FIXED_Z;
                yaw = KROBUS_FIXED_YAW;
            } else {
                // Prefer current runtime schedule target so newly spawned NPC starts at the
                // correct active location instead of a stale static bootstrap point.
                Vec3 runtimeScheduleSpawn = resolveRuntimeScheduleSpawn(level, npcId);
                if (runtimeScheduleSpawn != null) {
                    x = runtimeScheduleSpawn.x;
                    y = runtimeScheduleSpawn.y;
                    z = runtimeScheduleSpawn.z;
                } else if (!homeAvailable) {
                    continue;
                }
            }

            double spawnX = x;
            double spawnY = y;
            double spawnZ = z;
            boolean desertFestivalMarlon = NpcScheduleRuntimeService.isDesertFestivalMarlonOverride(npcId);
            if (desertFestivalMarlon) {
                NpcScheduleRuntimeService.TargetPoint target = NpcScheduleRuntimeService.resolveDesertFestivalMarlonTarget();
                spawnX = target.position().x;
                spawnY = target.position().y;
                spawnZ = target.position().z;
                yaw = yawFromSdvFacing(NpcScheduleRuntimeService.desertFestivalMarlonFacing());
            }
            FestivalSpawnTarget festivalTarget = FESTIVAL_SPAWN_TARGETS.get(npcId);
            if (festivalTarget != null) {
                spawnX = festivalTarget.position().x;
                spawnY = festivalTarget.position().y;
                spawnZ = festivalTarget.position().z;
                yaw = festivalTarget.yaw();
            }

            // Chunk forcing is fully managed by NpcChunkForceManager now.
            // SpawnManager only tracks UUID→entity mapping.

            // Force-load the chunk at the NPC's expected position BEFORE checking
            // hasTrackedNpc so that serialised-but-unloaded entities become visible
            // to UUID / getEntitiesOfClass lookups, preventing false misses that
            // would otherwise trigger duplicate spawns.
            // Leo reappears when a player streams his island. Do not acquire a ticking ticket to spawn him.
            if ("leo".equals(npcId) && NpcChunkForceManager.playerStreamsLeo(level,npcId,new Vec3(spawnX,spawnY,spawnZ))
                    && !level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(spawnX,spawnY,spawnZ))) continue;
            var liveNpc = getTrackedNpc(level,npcId);
            if (liveNpc != null && spawnEntry != null && spawnEntry.isRetiredPosition(liveNpc.position())
                    && liveNpc.position().distanceToSqr(new Vec3(spawnX,spawnY,spawnZ))>4
                    && NpcExecutionCoordinator.autonomous(liveNpc)
                    && !NpcInteractionService.isDialogueMovementLocked(npcId)
                    && !liveNpc.isNativeActivityMovementLocked()
                    && !com.stardew.craft.festival.FestivalNpcController.controlsNpc(npcId)) {
                liveNpc.prepareForNpcRelocation();
                NpcChunkForceManager.ensureRouteTargetChunkForced(level,npcId,new Vec3(spawnX,spawnY,spawnZ));
                liveNpc.moveTo(spawnX,spawnY,spawnZ,yaw,0);
                liveNpc.setOnGround(true);
                rememberRelocatedPosition(level,liveNpc);
                NpcCentralMovementService.resetMovementPlan(npcId);
                StardewCraft.LOGGER.info("[NPC_SPAWN] Migrated retired map position for {}",npcId);
            }
            if (liveNpc == null) NpcChunkForceManager.ensureRouteTargetChunkForced(level,npcId,new Vec3(spawnX,spawnY,spawnZ));

            if (hasTrackedNpc(level, npcId)) {
                FORCE_SPAWN_IDS.remove(npcId);
                if (desertFestivalMarlon) {
                    enforceDesertFestivalMarlonPosition(level, getTrackedNpc(level, npcId));
                }
                if (sewerResident) {
                    enforceKrobusFixedPosition(getTrackedNpc(level, npcId));
                }
                TRACKED_MISS_COUNTS.put(npcId, 0);
                continue;
            }

            StardewNpcEntity existing = loadedByNpcId.get(npcId);
            if (existing != null) {
                FORCE_SPAWN_IDS.remove(npcId);
                if (desertFestivalMarlon) {
                    enforceDesertFestivalMarlonPosition(level, existing);
                }
                if (sewerResident) {
                    enforceKrobusFixedPosition(existing);
                }
                TRACKED_NPC_UUIDS.put(npcId, existing.getUUID());
                TRACKED_MISS_COUNTS.put(npcId, 0);
                continue;
            }

            boolean forced = FORCE_SPAWN_IDS.remove(npcId);
            if (desertFestivalMarlon) {
                TRACKED_NPC_UUIDS.remove(npcId);
                TRACKED_MISS_COUNTS.remove(npcId);
                forced = true;
            }
            if (!forced) {
                // If a tracked UUID still exists for this NPC but the entity wasn't
                // found above, give it a short grace window for chunk reload.
                // If it remains unresolved for long enough, treat it as truly
                // missing and self-heal by clearing the stale tracked UUID.
                UUID stillTracked = TRACKED_NPC_UUIDS.get(npcId);
                if (stillTracked != null) {
                    if (sewerResident) {
                        TRACKED_NPC_UUIDS.remove(npcId, stillTracked);
                    } else if (!promoteStaleTrackedNpcToMissing(level, npcId, stillTracked, false)) {
                        continue;
                    }
                }

                int misses = TRACKED_MISS_COUNTS.getOrDefault(npcId, 0) + 1;
                TRACKED_MISS_COUNTS.put(npcId, misses);
                if (misses < RESPAWN_CONFIRM_MISSES) {
                    continue;
                }

                long now = level.getGameTime();
                Long lastSpawn = LAST_SPAWN_GAME_TIME.get(npcId);
                if (lastSpawn != null) {
                    long delta = now - lastSpawn;
                    if (delta < RESPAWN_COOLDOWN_TICKS) {
                        continue;
                    }
                }
            }

            StardewNpcEntity npc = ModEntities.STARDEW_NPC.get().create(level);
            if (npc == null) {
                continue;
            }

            npc.setNpcId(npcId);
            npc.moveTo(spawnX, spawnY, spawnZ, yaw, 0.0F);
            NpcActorPersistence.restoreOutfit(level,npc,NpcRuntimeDataManager.get(level).states().get(npcId));
            npc.setCustomNameVisible(false);
            if (sewerResident) {
                enforceKrobusFixedPosition(npc);
            } else {
                // Snap to block surface (fixes floating on slabs/stairs)
                NpcCentralMovementService.snapToSurface(level, npc);
            }
            boolean added = level.addFreshEntity(npc);
            if (!added) {
                TRACKED_NPC_UUIDS.remove(npcId);
                continue;
            }
            TRACKED_NPC_UUIDS.put(npcId, npc.getUUID());
            TRACKED_MISS_COUNTS.put(npcId, 0);
            LAST_SPAWN_GAME_TIME.put(npcId, level.getGameTime());
            com.stardew.craft.api.v1.npc.StardewNpcLifecycleEvents
                    .announceSpawned(npcId, npc, "scheduled_spawn");
        }
    }

    private record FestivalHome(Vec3 position, float yaw) {}
    private static final String LAST_FESTIVAL_RETURN = "stardewcraft_last_npc_festival_return";

    private static FestivalHome festivalHome(ServerLevel level, String id) {
        if ("leo".equals(id)) {
            if (com.stardew.craft.gingerisland.LeoMainlandArrival.hasMovedIn(level)) {
                var home = NpcRoutePlanner.pointFromConfig(level, "leo_tree_bed", null);
                return home == null ? null : new FestivalHome(home, 0);
            }
            if (com.stardew.craft.gingerisland.LeoMainlandArrival.hasDeparted(level)) return null;
        }
        var spawn = DefaultSpawnTable.json(DefaultSpawnTable.current().strict(id));
        var home = resolveConfiguredHome(level, spawn);
        return home == null ? null : new FestivalHome(home, spawn.has("yaw") ? spawn.get("yaw").getAsFloat() : 0);
    }

    /** Event.exitEvent sends the town's residents home, including those outside the festival cast. */
    public static void finishFestivalEvening(ServerLevel level) {
        var data = NpcRuntimeDataManager.get(level);
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        for (String id : getCachedImplementedIds(level)) {
            if (isMiningDimensionNpc(id) || com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(id)
                    || SUPPRESSED_SPAWN_IDS.contains(id) || festivalHome(level, id) == null) continue;
            var state = data.getOrCreate(id);
            if (state.isHiddenOnDay(today)) continue;
            state.restAfterFestival(today);
            var npc = getTrackedNpc(level, id);
            if (npc != null) returnFestivalResident(level, npc, today);
        }
        data.setDirty();
    }

    static void returnFestivalResident(ServerLevel level, StardewNpcEntity npc, int today) {
        if (npc.getPersistentData().getInt(LAST_FESTIVAL_RETURN) == today) return;
        String id = canonicalNpcId(npc.getNpcId());
        var home = festivalHome(level, id);
        if (home == null) return;
        npc.prepareForNpcRelocation();
        NpcCentralMovementService.resetMovementPlan(id);
        NpcChunkForceManager.ensureRouteTargetChunkForced(level, id, home.position());
        npc.moveTo(home.position().x, home.position().y, home.position().z, home.yaw(), 0);
        npc.setYBodyRot(home.yaw());
        npc.setYHeadRot(home.yaw());
        npc.setBeachAttire(false);
        npc.setWalking(false);
        npc.setDeltaMovement(Vec3.ZERO);
        NpcCentralMovementService.snapToSurface(level, npc);
        rememberRelocatedPosition(level, npc);
        npc.getPersistentData().putInt(LAST_FESTIVAL_RETURN, today);
    }

    public static boolean snapNpcToCurrentSchedule(ServerLevel level, String npcId) {
        if (level == null || npcId == null || npcId.isBlank()) {
            return false;
        }
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension())) {
            return false;
        }
        String canonicalId = canonicalNpcId(npcId);
        if (canonicalId == null || canonicalId.isBlank()) {
            return false;
        }
        if (MINING_DIM_NPC_IDS.contains(canonicalId) || com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(canonicalId)) {
            return false;
        }
        if (!NpcDataRegistry.schedules().containsKey(canonicalId)) {
            return false;
        }
        StardewNpcEntity npc = getTrackedNpc(level, canonicalId);
        if (npc == null) {
            return false;
        }
        NpcRuntimeState state = NpcRuntimeDataManager.get(level).states().get(canonicalId);
        if (state == null) {
            return false;
        }
        Vec3 sharedSpawn = Vec3.atCenterOf(level.getSharedSpawnPos());
        NpcScheduleRuntimeService.TargetPoint target = NpcScheduleRuntimeService.resolveWorldTarget(level, state, sharedSpawn);
        if (target == null || target.position() == null) {
            return false;
        }
        NpcChunkForceManager.ensureRouteTargetChunkForced(level, canonicalId, target.position());
        moveNpcToScheduleTarget(level, npc, target.position(), state);
        TRACKED_NPC_UUIDS.put(canonicalId, npc.getUUID());
        TRACKED_MISS_COUNTS.put(canonicalId, 0);
        NpcCentralMovementService.resetMovementPlan(canonicalId);
        return true;
    }

    public static void prepareCurrentScheduleTargets(ServerLevel level) {
        if (level == null || !ModDimensions.STARDEW_VALLEY.equals(level.dimension())) {
            return;
        }
        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
    }

    public static boolean forceNpcToCurrentSchedule(ServerLevel level, String npcId) {
        if (level == null || npcId == null || npcId.isBlank()) {
            return false;
        }
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension())) {
            return false;
        }
        ensureServerContext(level);
        String canonicalId = canonicalNpcId(npcId);
        if (canonicalId == null || canonicalId.isBlank()) {
            return false;
        }
        if (MINING_DIM_NPC_IDS.contains(canonicalId) || com.stardew.craft.joja.JojaNpcEvents.isJojaMartNpc(canonicalId)) {
            return false;
        }
        if (!NpcDataRegistry.schedules().containsKey(canonicalId)) {
            return false;
        }

        var saved = NpcRuntimeDataManager.get(level).states().get(canonicalId);
        if (saved != null && saved.isHiddenOnDay(com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay())) return false;

        NpcScheduleRuntimeService.invalidateCache();
        NpcScheduleRuntimeService.tick(level);
        NpcRuntimeState state = NpcRuntimeDataManager.get(level).states().get(canonicalId);
        if (state == null) {
            return false;
        }
        Vec3 sharedSpawn = Vec3.atCenterOf(level.getSharedSpawnPos());
        NpcScheduleRuntimeService.TargetPoint target = NpcScheduleRuntimeService.resolveWorldTarget(level, state, sharedSpawn);
        if (target == null || target.position() == null) {
            return false;
        }

        NpcChunkForceManager.ensureRouteTargetChunkForced(level, canonicalId, target.position());
        StardewNpcEntity npc = getTrackedNpc(level, canonicalId);
        if (npc == null) {
            npc = findLoadedNpcById(level, canonicalId, null);
        }
        if (npc != null) {
            moveNpcToScheduleTarget(level, npc, target.position(), state);
            TRACKED_NPC_UUIDS.put(canonicalId, npc.getUUID());
            TRACKED_MISS_COUNTS.put(canonicalId, 0);
            NpcCentralMovementService.resetMovementPlan(canonicalId);
            return true;
        }

        TRACKED_NPC_UUIDS.remove(canonicalId);
        TRACKED_MISS_COUNTS.remove(canonicalId);
        LAST_SPAWN_GAME_TIME.remove(canonicalId);
        FORCE_SPAWN_IDS.add(canonicalId);
        tick(level);

        npc = getTrackedNpc(level, canonicalId);
        if (npc == null) {
            npc = findLoadedNpcById(level, canonicalId, null);
        }
        if (npc == null) {
            return false;
        }
        moveNpcToScheduleTarget(level, npc, target.position(), state);
        TRACKED_NPC_UUIDS.put(canonicalId, npc.getUUID());
        TRACKED_MISS_COUNTS.put(canonicalId, 0);
        NpcCentralMovementService.resetMovementPlan(canonicalId);
        return true;
    }

    private static Vec3 resolveRuntimeScheduleSpawn(ServerLevel level, String npcId) {
        if (level == null || npcId == null || npcId.isBlank()) {
            return null;
        }
        if (!NpcDataRegistry.schedules().containsKey(npcId)) {
            return null;
        }
        NpcRuntimeState state = NpcRuntimeDataManager.get(level).states().get(npcId);
        if (state == null) {
            return null;
        }
        if (state.restsAfterFestival(com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay())) {
            var home = festivalHome(level, npcId);
            return home == null ? null : home.position();
        }
        var actual=NpcActorPersistence.currentDayPosition(level,state);
        var spawnEntry=DefaultSpawnTable.current().strict(npcId);
        if (actual != null) {
            var savedPosition = new Vec3(actual.x(), actual.y(), actual.z());
            if (!NpcChunkForceManager.playerStreamsLeo(level,npcId,savedPosition)
                    && (spawnEntry==null || !spawnEntry.isRetiredPosition(savedPosition)))
                return savedPosition;
        }
        if ("island".equals(state.activeScheduleKey()) && "islandsouth".equals(state.locationName())) {
            return resolveConfiguredHome(level,DefaultSpawnTable.json(spawnEntry));
        }
        Vec3 sharedSpawn = Vec3.atCenterOf(level.getSharedSpawnPos());
        NpcScheduleRuntimeService.TargetPoint target = NpcScheduleRuntimeService.resolveWorldTarget(level, state, sharedSpawn);
        if (target == null || target.position() == null) {
            return null;
        }

        // If schedule resolution returns the world shared spawn, let static/explicit spawn points
        // handle bootstrap instead.
        if (target.position().distanceToSqr(sharedSpawn) < 0.25D) {
            return null;
        }
        return target.position();
    }

    /** Read where this resident is or where the normal spawner would recover them. */
    static Vec3 mapPosition(ServerLevel level, String npcId) {
        var loaded = getTrackedNpc(level, npcId);
        if (loaded != null) return loaded.isInvisible() ? null : loaded.position();

        var state = NpcRuntimeDataManager.get(level).states().get(npcId);
        if (isMiningDimensionNpc(npcId)) {
            var saved = state == null ? null : NpcActorPersistence.currentDayPosition(level, state);
            return saved == null ? null : new Vec3(saved.x(), saved.y(), saved.z());
        }
        Vec3 position = resolveRuntimeScheduleSpawn(level, npcId);
        if (position != null) return position;
        return resolveConfiguredHome(level, DefaultSpawnTable.json(DefaultSpawnTable.current().strict(npcId)));
    }

    private static void moveNpcToScheduleTarget(ServerLevel level, StardewNpcEntity npc, Vec3 target, NpcRuntimeState state) {
        npc.prepareForNpcRelocation();
        npc.moveTo(target.x, target.y, target.z, yawFromSdvFacing(state.facing()), 0.0F);
        if (!com.stardew.craft.gingerisland.IslandClimate.contains(level.dimension(),npc.blockPosition())) npc.setBeachAttire(false);
        NpcCentralMovementService.snapToSurface(level, npc);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.hasImpulse = false;
        applyScheduleFacing(npc, state);
        npc.setWalking(false);
        rememberRelocatedPosition(level,npc);
    }

    private static Vec3 resolveConfiguredHome(ServerLevel level, JsonObject spawn) {
        if (spawn==null) return null;
        if (spawn.has("point")) return NpcRoutePlanner.pointFromConfig(level,spawn.get("point").getAsString(),null);
        if (!spawn.has("x") || !spawn.has("y") || !spawn.has("z")) return null;
        return new Vec3(spawn.get("x").getAsDouble(),spawn.get("y").getAsDouble(),spawn.get("z").getAsDouble());
    }

    private static void rememberRelocatedPosition(ServerLevel level, StardewNpcEntity npc) {
        var data=NpcRuntimeDataManager.get(level);
        if(data.getOrCreate(npc.getNpcId()).rememberPosition(new NpcRuntimeState.ActualPosition(
                level.dimension().location().toString(),npc.getX(),npc.getY(),npc.getZ(),npc.getYRot(),
                com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay(),npc.wearsBeachAttire()))) data.setDirty();
    }

    private static void applyScheduleFacing(StardewNpcEntity npc, NpcRuntimeState state) {
        if (npc == null || state == null || (npc.isFacingOverrideActive() || npc.isNativeActivityMovementLocked()) || npc.isIdleLookActive()) {
            return;
        }
        float yaw = yawFromSdvFacing(state.facing());
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
    }

    private static void enforceDesertFestivalMarlonPosition(ServerLevel level, StardewNpcEntity npc) {
        if (level == null || npc == null || npc.isRemoved() || !npc.isAlive()) {
            return;
        }
        if(!NpcExecutionCoordinator.autonomous(npc) || npc.isFacingOverrideActive() || npc.isNativeActivityMovementLocked()) return;
        NpcScheduleRuntimeService.TargetPoint target = NpcScheduleRuntimeService.resolveDesertFestivalMarlonTarget();
        Vec3 pos = target.position();
        float yaw = yawFromSdvFacing(NpcScheduleRuntimeService.desertFestivalMarlonFacing());
        npc.prepareForNpcRelocation();
        npc.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.hasImpulse = false;
        npc.setWalking(false);
        NpcCentralMovementService.resetMovementPlan("marlon");
    }

    private static float yawFromSdvFacing(int facing) {
        return switch (facing) {
            case 0 -> 180.0F;
            case 1 -> -90.0F;
            case 2 -> 0.0F;
            case 3 -> 90.0F;
            default -> 0.0F;
        };
    }

    static String canonicalNpcId(String npcId) {
        if (npcId == null) {
            return null;
        }
        String result = NpcRoutePlanner.canonicalNpcId(npcId);
        return result.isEmpty() ? null : result;
    }

    private static void ensureServerContext(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (activeServer == server) {
            return;
        }

        activeServer = server;
        tickCounter = 0;
        initialSweepDone = false;
        TRACKED_NPC_UUIDS.clear();
        TRACKED_MISS_COUNTS.clear();
        LAST_SPAWN_GAME_TIME.clear();
        SUPPRESSED_SPAWN_IDS.clear();
        FORCE_SPAWN_IDS.clear();
        FESTIVAL_SPAWN_TARGETS.clear();
        ENTITY_SCAN_CACHES.clear();
        cachedImplementedCapabilities = Map.of();
    }

    public static void onServerStopped(MinecraftServer server) {
        if (activeServer != server) {
            return;
        }
        activeServer = null;
        tickCounter = 0;
        initialSweepDone = false;
        TRACKED_NPC_UUIDS.clear();
        TRACKED_MISS_COUNTS.clear();
        LAST_SPAWN_GAME_TIME.clear();
        SUPPRESSED_SPAWN_IDS.clear();
        FORCE_SPAWN_IDS.clear();
        FESTIVAL_SPAWN_TARGETS.clear();
        ENTITY_SCAN_CACHES.clear();
        cachedImplementedIds = Set.of();
        cachedImplementedCapabilities = Map.of();
    }

    private static final class EntityScanCache {
        private long gameTime = Long.MIN_VALUE;
        private List<StardewNpcEntity> entities = List.of();
    }

    private record FestivalSpawnTarget(String owner, Vec3 position, float yaw) {
    }

    public static SpawnDebugSnapshot getDebugSnapshot(ServerLevel level, String npcId) {
        if (level == null || npcId == null || npcId.isBlank()) {
            return null;
        }

        String canonicalId = canonicalNpcId(npcId);
        UUID trackedUuid = TRACKED_NPC_UUIDS.get(canonicalId);
        int missCount = TRACKED_MISS_COUNTS.getOrDefault(canonicalId, 0);
        Long lastSpawn = LAST_SPAWN_GAME_TIME.get(canonicalId);
        long spawnAge = lastSpawn == null ? -1L : (level.getGameTime() - lastSpawn);

        int loadedCount = 0;
        UUID firstLoadedUuid = null;
        for (StardewNpcEntity entity : getCachedAllNpcs(level)) {
            if (!canonicalId.equals(canonicalNpcId(entity.getNpcId()))) {
                continue;
            }
            loadedCount++;
            if (firstLoadedUuid == null) {
                firstLoadedUuid = entity.getUUID();
            }
        }

        String chunk = NpcChunkForceManager.currentForcedTargetChunk(level, canonicalId);

        boolean trackedAlive = false;
        if (trackedUuid != null) {
            var trackedEntity = level.getEntity(trackedUuid);
            trackedAlive = trackedEntity instanceof StardewNpcEntity npc && !npc.isRemoved() && npc.isAlive();
        }

        return new SpawnDebugSnapshot(
            canonicalId,
            trackedUuid == null ? "<none>" : trackedUuid.toString(),
            trackedAlive,
            loadedCount,
            firstLoadedUuid == null ? "<none>" : firstLoadedUuid.toString(),
            missCount,
            spawnAge,
            chunk
        );
    }

    public record SpawnDebugSnapshot(
        String npcId,
        String trackedUuid,
        boolean trackedAlive,
        int loadedCount,
        String firstLoadedUuid,
        int missCount,
        long spawnAgeTicks,
        String forcedChunk
    ) {
    }


    public static StardewNpcEntity getTrackedNpcAtPoint(ServerLevel level, String npcId, String pointId) {
        return NpcSpawnTracking.getTrackedNpcAtPoint(level, npcId, pointId);
    }

    public static StardewNpcEntity getTrackedNpc(ServerLevel level, String npcId) {
        return NpcSpawnTracking.getTrackedNpc(level, npcId);
    }

    public static boolean isOfficialInstance(StardewNpcEntity npc) {
        return NpcSpawnTracking.isOfficialInstance(npc);
    }

    public static boolean isMiningDimensionNpc(String npcId) {
        return NpcFixedResidents.isMiningDimensionNpc(npcId);
    }

    public static void tickMiningDimension(ServerLevel mineLevel) {
        NpcFixedResidents.tickMiningDimension(mineLevel);
    }

    static void tickMiningResidents(ServerLevel mineLevel) {
        NpcFixedResidents.tickMiningResidents(mineLevel);
    }
}
