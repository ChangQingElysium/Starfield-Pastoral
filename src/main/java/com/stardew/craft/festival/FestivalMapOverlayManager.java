package com.stardew.craft.festival;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.floor.SurfaceFloorData;
import com.stardew.craft.floor.SurfaceFloorItem;
import com.stardew.craft.block.portal.PortalTriggerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Set;

public final class FestivalMapOverlayManager {
    private static final int BLOCKS_PER_TICK = 1500;
    private static final int BULK_REPLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Set<String> MISSING_RECOVERY_WARNINGS =
            ServerScopedState.track("FestivalMapOverlayManager.MISSING_RECOVERY_WARNINGS", new HashSet<>());

    private FestivalMapOverlayManager() {
    }

    public static boolean beginApply(ServerLevel level, FestivalDefinition festival, int year, int season, int day) {
        if (level == null || festival == null || festival.mapOverlayId().isBlank()) {
            return false;
        }
        FestivalMapOverlayDefinition definition =
                FestivalMapOverlayRegistry.get(
                        level, festival.mapOverlayId()).orElse(null);
        if (definition == null) {
            StardewCraft.LOGGER.warn("[FESTIVAL_OVERLAY] Overlay {} for festival {} is not registered yet", festival.mapOverlayId(), festival.id());
            return false;
        }
        FestivalWorldData data = FestivalWorldData.get(level);
        FestivalMapOverlayState state = data.getOrCreateOverlayState(definition.overlayId());
        if (state.hasUnreadablePatch()) {
            warnMissingRecovery(state);
            return false;
        }
        if ((state.phase() == FestivalMapOverlayPhase.APPLIED || state.phase() == FestivalMapOverlayPhase.APPLYING)
                && !state.coversDate(festival, year, season, day)) {
            // Do not adopt a different visit's backup. An expired visit must finish restoring first.
            if (state.year() != year || state.season() != season || state.day() != day) beginRestore(level, state.overlayId());
            return false;
        }
        if (state.phase() == FestivalMapOverlayPhase.APPLIED) {
            ActiveFestivalHandlers.onMapOverlayApplied(level, state.overlayId());
            notifyPassiveOverlayApplied(level, state);
            return true;
        }
        if (state.phase() == FestivalMapOverlayPhase.APPLYING) {
            notifyPassiveOverlayApplyStarted(level, state);
            return true;
        }
        if (state.phase() == FestivalMapOverlayPhase.RESTORING) {
            return false;
        }
        FestivalMapPatch patch = definition.usesRuntimeBase()
            ? FestivalMapPatch.buildFromRuntimeBase(level, definition, year)
            : FestivalMapPatch.build(definition, year, level.getServer().getResourceManager());
        if (patch == null || patch.width() <= 0 || patch.height() <= 0 || patch.length() <= 0) {
            return false;
        }
        if (!definition.usesRuntimeBase()) {
            patch = patch.captureBase(level);
        }
        state.begin(festival.id(), year, season, day, FestivalMapOverlayPhase.APPLYING);
        // Persist the exact applied patch even for fixed-base overlays. This
        // is the recovery contract when a data pack is removed or changes
        // while its festival map is still active.
        state.setRuntimePatch(patch);
        notifyPassiveOverlayApplyStarted(level, state);
        data.setDirty();
        return true;
    }

    public static boolean beginRestore(ServerLevel level, String overlayId) {
        if (level == null || overlayId == null || overlayId.isBlank()) {
            return false;
        }
        FestivalWorldData data = FestivalWorldData.get(level);
        FestivalMapOverlayState state = data.getOverlayState(overlayId)
                .orElse(null);
        if (state == null) {
            return false;
        }
        if (state.phase() == FestivalMapOverlayPhase.RESTORING) {
            return true;
        }
        if (state.phase() != FestivalMapOverlayPhase.APPLIED && state.phase() != FestivalMapOverlayPhase.APPLYING) {
            return false;
        }
        state.beginRestore();
        notifyPassiveOverlayRestoreStarted(level, state);
        data.setDirty();
        return true;
    }

    public static boolean isApplied(ServerLevel level, String overlayId) {
        if (level == null || overlayId == null || overlayId.isBlank()) {
            return false;
        }
        return FestivalWorldData.get(level).getOverlayState(overlayId)
            .map(state -> state.phase() == FestivalMapOverlayPhase.APPLIED)
            .orElse(false);
    }

    public static boolean isRestored(ServerLevel level, String overlayId) {
        if (level == null || overlayId == null || overlayId.isBlank()) {
            return false;
        }
        return FestivalWorldData.get(level).getOverlayState(overlayId)
            .map(state -> state.phase() == FestivalMapOverlayPhase.RESTORED || state.phase() == FestivalMapOverlayPhase.NONE)
            .orElse(true);
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalWorldData data = FestivalWorldData.get(level);
        for (FestivalMapOverlayState state : data.overlayStates()) {
            if (state.phase() != FestivalMapOverlayPhase.APPLYING && state.phase() != FestivalMapOverlayPhase.RESTORING) {
                continue;
            }
            FestivalMapOverlayDefinition definition =
                    FestivalMapOverlayRegistry.get(
                            level, state.overlayId()).orElse(null);
            FestivalMapPatch patch = state.runtimePatch();
            if (patch == null && !state.hasUnreadablePatch() && definition != null && !definition.usesRuntimeBase()) {
                // Legacy fixed templates predate persisted snapshots. Never recapture a live venue mid-operation.
                patch = FestivalMapPatch.build(definition, state.year(), level.getServer().getResourceManager());
                if (patch.width() > 0 && patch.height() > 0 && patch.length() > 0) {
                    state.setRuntimePatch(patch);
                } else {
                    patch = null;
                }
            }
            if (patch == null) {
                warnMissingRecovery(state);
                continue;
            }
            clearMissingRecoveryWarning(state);
            applyBatch(level, state, patch, BLOCKS_PER_TICK);
            data.setDirty();
        }
    }

    static void applyBatch(ServerLevel level, FestivalMapOverlayState state, FestivalMapPatch patch, int batchSize) {
        int limit = state.entryLimit(patch.entries().size());
        int start = Math.min(state.cursor(), limit);
        int end = start + Math.min(batchSize, limit - start);
        boolean applying = state.phase() == FestivalMapOverlayPhase.APPLYING;
        boolean removeExpiredEggs = !applying && com.stardew.craft.festival.desert.CalicoEggExpiry.snapshotExpired(
            level, state.year(), state.season(), state.day());
        var floors = SurfaceFloorData.get(level);
        floors.batchSync(level, () -> MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (int index = start; index < end; index++) {
                FestivalMapPatchEntry entry = patch.entries().get(index);
                BlockPos worldPos = patch.origin().offset(entry.relativePos());
                if (level.getBlockState(worldPos).getBlock() instanceof PortalTriggerBlock) {
                    continue;
                }
                BlockState targetState = applying ? entry.festivalState() : entry.baseState();
                CompoundTag targetBlockEntity = applying ? entry.festivalBlockEntityTag() : entry.baseBlockEntityTag();
                if (removeExpiredEggs && targetBlockEntity != null) {
                    targetBlockEntity = targetBlockEntity.copy();
                    com.stardew.craft.festival.desert.CalicoEggs.removeStoredItems(
                        targetBlockEntity.contains("Data", Tag.TAG_COMPOUND) ? targetBlockEntity.getCompound("Data") : targetBlockEntity);
                }
                // Normal block replacement drops an unsupported cover. Keep it in the same saved operation as its support.
                if (applying) {
                    var cover = floors.at(worldPos);
                    if (cover != null && (entry.festivalFloor() != null || !SurfaceFloorItem.supports(level, worldPos, targetState))) {
                        state.rememberFloor(index, cover);
                        floors.remove(level, worldPos, false);
                    }
                } else if (entry.festivalFloor() != null && entry.festivalFloor().equals(floors.at(worldPos))) {
                    floors.remove(level, worldPos, false);
                }
                // Painting an otherwise unchanged host must preserve its live block entity.
                if (entry.festivalFloor() == null || entry.baseState() != entry.festivalState()
                        || !java.util.Objects.equals(entry.baseBlockEntityTag(), entry.festivalBlockEntityTag())
                        || removeExpiredEggs && targetBlockEntity != null) {
                    level.removeBlockEntity(worldPos);
                    MapDecorStaticBlock.replaceStructureCell(level, worldPos, targetState, BULK_REPLACE_FLAGS);
                    applyBlockEntity(level, worldPos, targetBlockEntity);
                }
                var targetFloor = applying ? entry.festivalFloor() : state.displacedFloor(index);
                if (targetFloor != null && SurfaceFloorItem.supports(level, worldPos, level.getBlockState(worldPos))) {
                    floors.restore(level, worldPos, targetFloor);
                }
            }
        }));
        state.setCursor(end);
        if (end == limit) {
            state.setPhase(applying ? FestivalMapOverlayPhase.APPLIED : FestivalMapOverlayPhase.RESTORED);
            if ("BeachNightMarket".equals(state.overlayId())) {
                var lighting = new NightMarketLighting(level);
                for (var entry : patch.entries().subList(0, limit)) {
                    lighting.changed(patch.origin().offset(entry.relativePos()), entry.baseState(), entry.festivalState());
                }
                lighting.send();
            }
            if (!applying) {
                state.clearRuntimePatch();
            }
            StardewCraft.LOGGER.info("[FESTIVAL_OVERLAY] {} overlay {} ({} blocks)", applying ? "Applied" : "Restored", state.overlayId(), limit);
            if (applying) {
                ActiveFestivalHandlers.onMapOverlayApplied(level, state.overlayId());
                notifyPassiveOverlayApplied(level, state);
            } else {
                if ("Beach-Luau".equals(state.overlayId())) {
                    com.stardew.craft.npc.runtime.EastBeachBridge.refreshAfterLuau(level);
                }
                notifyPassiveOverlayRestored(level, state);
                if (state.takeWinterCarpetRefresh()) {
                    var time = com.stardew.craft.time.StardewTimeManager.get();
                    if (time.getCurrentYear() == state.year() && time.getCurrentSeason() == state.season()
                            && time.getCurrentDay() == state.day()
                            && !FestivalService.isActiveFestivalEntryClosedForToday(level, state.festivalId())) {
                        FestivalRegistry.get(state.festivalId()).ifPresent(festival ->
                                beginApply(level, festival, state.year(), state.season(), state.day()));
                    }
                }
            }
        }
    }

    private static void notifyPassiveOverlayApplied(ServerLevel level, FestivalMapOverlayState state) {
        notifyPassiveOverlay(level, state, PassiveOverlayEvent.APPLIED);
    }

    private static void notifyPassiveOverlayApplyStarted(ServerLevel level, FestivalMapOverlayState state) {
        notifyPassiveOverlay(level, state, PassiveOverlayEvent.APPLY_STARTED);
    }

    private static void notifyPassiveOverlayRestoreStarted(ServerLevel level, FestivalMapOverlayState state) {
        notifyPassiveOverlay(level, state, PassiveOverlayEvent.RESTORE_STARTED);
    }

    private static void notifyPassiveOverlayRestored(ServerLevel level, FestivalMapOverlayState state) {
        notifyPassiveOverlay(level, state, PassiveOverlayEvent.RESTORED);
    }

    private static void notifyPassiveOverlay(ServerLevel level, FestivalMapOverlayState state, PassiveOverlayEvent event) {
        FestivalDefinition definition = FestivalRegistry.get(state.festivalId())
            .or(() -> FestivalRegistry.getByOverlayId(state.overlayId()))
            .filter(candidate -> candidate.type() == FestivalType.PASSIVE)
            .orElse(null);
        if (definition == null) {
            return;
        }
        FestivalWorldData data = FestivalWorldData.get(level);
        // The map backup can predate the session that is opening now.
        FestivalSessionState session = data.getSession(definition.id()).orElseGet(() ->
                data.getOrCreateSession(definition, state.year(), state.season(), state.day()));
        if (state.coversDate(definition, session.year(), session.season(), session.day())) {
            session.setMapOverlayPhase(state.phase());
        }
        switch (event) {
            case APPLY_STARTED -> PassiveFestivalHandlers.onMapOverlayApplyStarted(level, definition, session);
            case APPLIED -> PassiveFestivalHandlers.onMapOverlayApplied(level, definition, session);
            case RESTORE_STARTED -> PassiveFestivalHandlers.onMapOverlayRestoreStarted(level, definition, session);
            case RESTORED -> PassiveFestivalHandlers.onMapOverlayRestored(level, definition, session);
        }
    }

    private enum PassiveOverlayEvent {
        APPLY_STARTED,
        APPLIED,
        RESTORE_STARTED,
        RESTORED
    }

    private static void applyBlockEntity(ServerLevel level, BlockPos pos, CompoundTag rawTag) {
        if (rawTag == null || rawTag.isEmpty()) {
            // A schematic may omit data for an empty container. Same-state writes
            // can also skip the vanilla block placement callback.
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock block
                && level.getBlockEntity(pos) == null) {
                BlockEntity empty = block.newBlockEntity(pos, state);
                if (empty != null) {
                    level.setBlockEntity(empty);
                }
            }
            return;
        }
        CompoundTag normalized = rawTag.contains("Data", Tag.TAG_COMPOUND)
            ? rawTag.getCompound("Data").copy()
            : rawTag.copy();
        if (!normalized.contains("id", Tag.TAG_STRING) && normalized.contains("Id", Tag.TAG_STRING)) {
            normalized.putString("id", normalized.getString("Id"));
        }
        if (!normalized.contains("id", Tag.TAG_STRING) && rawTag.contains("Id", Tag.TAG_STRING)) {
            normalized.putString("id", rawTag.getString("Id"));
        }
        normalized.putInt("x", pos.getX());
        normalized.putInt("y", pos.getY());
        normalized.putInt("z", pos.getZ());
        if (!normalized.contains("id", Tag.TAG_STRING)) {
            return;
        }
        BlockEntity blockEntity = BlockEntity.loadStatic(pos, level.getBlockState(pos), normalized, level.registryAccess());
        if (blockEntity != null) {
            level.setBlockEntity(blockEntity);
            blockEntity.setChanged();
            BlockState state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            level.getChunkSource().blockChanged(pos);
        }
    }

    private static void warnMissingRecovery(
            FestivalMapOverlayState state
    ) {
        String key = state.overlayId() + "|" + state.phase();
        if (MISSING_RECOVERY_WARNINGS.add(key)) {
            StardewCraft.LOGGER.warn(
                    "[FESTIVAL_OVERLAY] Paused overlay {} in phase {}: "
                            + "no usable recovery patch is available",
                    state.overlayId(), state.phase());
        }
    }

    private static void clearMissingRecoveryWarning(
            FestivalMapOverlayState state
    ) {
        MISSING_RECOVERY_WARNINGS.remove(
                state.overlayId() + "|" + state.phase());
    }
}
