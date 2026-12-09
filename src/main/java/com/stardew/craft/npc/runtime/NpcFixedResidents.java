package com.stardew.craft.npc.runtime;

import static com.stardew.craft.npc.runtime.NpcSpawnManager.*;
import static com.stardew.craft.npc.runtime.NpcSpawnTracking.findLoadedNpcById;
import static com.stardew.craft.npc.runtime.NpcSpawnTracking.hasTrackedNpc;
import static com.stardew.craft.npc.runtime.NpcSpawnTracking.promoteStaleTrackedNpcToMissing;

import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.data.NpcCapabilityProfile;
import com.stardew.craft.npc.data.NpcDataRegistry;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Residents held at fixed homes: the Dwarf in the mines and Krobus in the sewer.
 * Moved verbatim out of {@link NpcSpawnManager} (docs/refactor-roadmap-2026-12.md, step 2b).
 */
final class NpcFixedResidents {
    private NpcFixedResidents() {
    }

    /** NPCs that live in the mining dimension instead of Stardew Valley. */
    static final Set<String> MINING_DIM_NPC_IDS = Set.of("dwarf");
    /** SDV Characters/Dwarf: Mine tile (43,6), facing down (Minecraft south). */
    static final float DWARF_SPAWN_YAW = 0.0F;
    static final String KROBUS_NPC_ID = "krobus";
    static final double KROBUS_FIXED_X = 30.5D;
    static final double KROBUS_FIXED_Y = 51.0D;
    static final double KROBUS_FIXED_Z = 54.5D;
    static final float KROBUS_FIXED_YAW = 0.0F;
    static final double KROBUS_FIXED_EPSILON_SQ = 1.0e-4D;

    /** Public accessor for other services that need to skip mining-dimension NPCs. */
    public static boolean isMiningDimensionNpc(String npcId) {
        return MINING_DIM_NPC_IDS.contains(npcId);
    }


    /**
     * Tick for NPCs that live in the mining dimension (currently only "dwarf").
     * Called from NpcSystem when any player is in stardew_mining.
     */
    public static void tickMiningDimension(ServerLevel mineLevel) {
        if (!ModMiningDimensions.STARDEW_MINING.equals(mineLevel.dimension())) {
            return;
        }

        tickMiningResidents(mineLevel);
    }


    // Separate the dimension dispatch from residency so the same logic can be tested in a fixture world.
    static void tickMiningResidents(ServerLevel mineLevel) {
        com.stardew.craft.mining.OrdinaryMineRuntime.ensure(mineLevel, 0);
        var layout = com.stardew.craft.mining.OrdinaryMineLayout.load(mineLevel, 0);
        var tile = layout.metadata.getAsJsonArray("dwarf_spawn_reserved");
        var block = layout.position(0, tile.get(0).getAsInt(), tile.get(1).getAsInt());
        Vec3 home = Vec3.atLowerCornerOf(block).add(0.5, 0, 0.5);

        for (String npcId : MINING_DIM_NPC_IDS) {
            NpcCapabilityProfile profile = NpcDataRegistry.capabilities().get(npcId);
            if (profile == null || !profile.implemented()) {
                continue;
            }

            // Force-load the spawn chunk so the entity can be found
            NpcChunkForceManager.ensureRouteTargetChunkForced(mineLevel, npcId,
                home);

            if (hasTrackedNpc(mineLevel, npcId)) {
                enforceMiningHome(mineLevel, getTrackedNpc(mineLevel, npcId), home);
                continue;
            }

            UUID stillTracked = TRACKED_NPC_UUIDS.get(npcId);
            if (stillTracked != null) {
                if (!promoteStaleTrackedNpcToMissing(mineLevel, npcId, stillTracked, true)) {
                    continue;
                }
            }

            // Check if already loaded
            StardewNpcEntity existing = findLoadedNpcById(mineLevel, npcId, null);
            if (existing != null) {
                TRACKED_NPC_UUIDS.put(npcId, existing.getUUID());
                TRACKED_MISS_COUNTS.put(npcId, 0);
                enforceMiningHome(mineLevel, existing, home);
                continue;
            }

            // Miss-count / cooldown
            int misses = TRACKED_MISS_COUNTS.getOrDefault(npcId, 0) + 1;
            TRACKED_MISS_COUNTS.put(npcId, misses);
            if (misses <= RESPAWN_CONFIRM_MISSES) {
            }
            if (misses < RESPAWN_CONFIRM_MISSES) {
                continue;
            }
            Long lastSpawn = LAST_SPAWN_GAME_TIME.get(npcId);
            if (lastSpawn != null && (mineLevel.getGameTime() - lastSpawn) < RESPAWN_COOLDOWN_TICKS) {
                continue;
            }

            StardewNpcEntity npc = ModEntities.STARDEW_NPC.get().create(mineLevel);
            if (npc == null) continue;

            npc.setNpcId(npcId);
            npc.moveTo(home.x, home.y, home.z, DWARF_SPAWN_YAW, 0.0F);
            npc.setCustomNameVisible(false);
            NpcCentralMovementService.snapToSurface(mineLevel, npc);
            boolean added = mineLevel.addFreshEntity(npc);
            if (added) {
                TRACKED_NPC_UUIDS.put(npcId, npc.getUUID());
                TRACKED_MISS_COUNTS.put(npcId, 0);
                LAST_SPAWN_GAME_TIME.put(npcId, mineLevel.getGameTime());
                com.stardew.craft.api.v1.npc.StardewNpcLifecycleEvents
                        .announceSpawned(
                                npcId, npc, "mining_dimension_spawn");
            } else {
            }
        }
    }


    static void enforceMiningHome(ServerLevel level, StardewNpcEntity npc, Vec3 home) {
        if (npc == null || !npc.isAlive() || npc.isRemoved()
                || !NpcExecutionCoordinator.autonomous(npc)
                || npc.isFacingOverrideActive() || npc.isNativeActivityMovementLocked()) return;
        // Correct already-saved residents too, preserving UUID and all NPC state.
        // Tolerate thin floor coverings; do not teleport the resident every tick.
        if (Math.hypot(npc.getX() - home.x, npc.getZ() - home.z) <= .05
                && Math.abs(npc.getY() - home.y) <= .25) return;
        npc.getNavigation().stop();
        npc.moveTo(home.x, home.y, home.z, DWARF_SPAWN_YAW, 0);
        NpcCentralMovementService.snapToSurface(level, npc);
        npc.getMoveControl().setWantedPosition(npc.getX(), npc.getY(), npc.getZ(), 0);
        npc.setYRot(DWARF_SPAWN_YAW);
        npc.setYHeadRot(DWARF_SPAWN_YAW);
        npc.setYBodyRot(DWARF_SPAWN_YAW);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.fallDistance = 0;
        npc.hasImpulse = false;
    }


    static boolean isKrobus(String npcId) {
        return KROBUS_NPC_ID.equals(canonicalNpcId(npcId));
    }


    static boolean isSewerResident(ServerLevel level, String npcId) {
        return isKrobus(npcId) && com.stardew.craft.farm.SpouseResidence.of(level, npcId) == null;
    }


    static void enforceKrobusFixedPosition(StardewNpcEntity npc) {
        if (npc == null || npc.isRemoved() || !npc.isAlive()) {
            return;
        }
        if(!NpcExecutionCoordinator.autonomous(npc) || npc.isFacingOverrideActive() || npc.isNativeActivityMovementLocked()) return;

        npc.getNavigation().stop();
        double dx = npc.getX() - KROBUS_FIXED_X;
        double dy = npc.getY() - KROBUS_FIXED_Y;
        double dz = npc.getZ() - KROBUS_FIXED_Z;
        if (dx * dx + dy * dy + dz * dz > KROBUS_FIXED_EPSILON_SQ) {
            npc.moveTo(KROBUS_FIXED_X, KROBUS_FIXED_Y, KROBUS_FIXED_Z, KROBUS_FIXED_YAW, 0.0F);
        }
        npc.setYRot(KROBUS_FIXED_YAW);
        npc.setYHeadRot(KROBUS_FIXED_YAW);
        npc.setYBodyRot(KROBUS_FIXED_YAW);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.hasImpulse = false;
    }
}
