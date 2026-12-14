package com.stardew.craft.communitycenter.cutscene;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.state.RoomRestoration;
import com.stardew.craft.communitycenter.junimo.JunimoSpawner;
import com.stardew.craft.communitycenter.junimo.StarPlacementAnimator;
import com.stardew.craft.communitycenter.menu.BundleMenu;
import com.stardew.craft.communitycenter.menu.BundleRewardMenu;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.restore.AreaRestoreHandler;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * 服务端区域修复过场状态机。SDV CommunityCenter.UpdateWhenCurrentLocation 区域修复过场还原。
 * <p>
 * 4 阶段 (匹配 SDV 时间线):
 * Phase 0 (FREEZE): 冻结玩家 (1s / 20 tick) — SDV restoreAreaTimer=1000
 * Phase 1 (APPEAR): 随机生成临时 Junimo + tinyWhip 音效 (3s / 60 tick) — SDV restoreAreaTimer=3000
 * Phase 2 (GLOW):   辉光和风声渐强，满亮后留言和鸣叫 (5.2s / 104 tick) — SDV restoreAreaTimer=999999→5200
 * Phase 3 (RESTORE): 移除临时 Junimo + 方块替换 + 闪白 + wand/woodyHit 音效 (2s / 40 tick) — SDV restoreAreaTimer=2000
 * <p>
 * 单实例，在区域完成时启动；同一时间只能有一个过场在运行。
 */
@SuppressWarnings("null")
public final class AreaRestoreCutscene {

    private AreaRestoreCutscene() {}

    private static boolean running = false;
    private static int currentAreaId = -1;
    private static int phase = -1;
    private static int phaseTicksRemaining = 0;
    private static ServerLevel activeLevel;
    private static CommunityCenterOwnership.Hall activeHall;
    private static final java.util.Set<java.util.UUID> viewers = new java.util.HashSet<>();
    private static final List<JunimoEntity> spawnedJunimos = new ArrayList<>();
    private static final ArrayDeque<PendingRestore> pendingRestores = new ArrayDeque<>();

    // Phase durations (ticks) — matches SDV millisecond timings
    private static final int PHASE_0_TICKS = 20;    // 1s  (SDV 1000ms)
    private static final int PHASE_1_TICKS = 60;    // 3s  (SDV 3000ms)
    // Game1.screenGlowOnce raises white by .005 per 60 Hz update. The 5200 ms
    // countdown begins only once the glow reaches full intensity.
    static final int GLOW_RISE = 67;
    private static final int MESSAGE_TICKS = 104;
    private static final int PHASE_2_TICKS = GLOW_RISE + MESSAGE_TICKS;
    private static final int PHASE_3_TICKS = 40;    // 2s  (SDV 2000ms)

    private record PendingRestore(ServerLevel level, int areaId, java.util.UUID donor, CommunityCenterOwnership.Hall hall) {
        /**
         * SDV restoreAreaOnExit: the room waits until the bundle note and its rewards are closed.
         * Entry resume passes the farm owner, not the farmer holding the note, so every
         * member of this hall is checked; otherwise a second farmer walking in started the
         * scene under the donor and their present was lost.
         */
        boolean noteOpen() {
            for (ServerPlayer player : level.players()) {
                if (!hall.equals(CommunityCenterOwnership.Hall.capture(player.getUUID()))) continue;
                if ((player.containerMenu instanceof BundleMenu menu && !menu.isReadOnly()
                        && (player.getUUID().equals(donor) || menu.getAreaId() == areaId))
                        || (player.containerMenu instanceof BundleRewardMenu rewards && rewards.getAreaId() == areaId)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static boolean hasQueuedRestore(ServerLevel level, java.util.UUID owner) {
        return pendingRestores.stream().anyMatch(p -> p.level() == level && p.hall().belongsTo(owner));
    }

    private static void startNextReady() {
        // One farmer reading rewards must not block another farm's ready scene.
        var iterator = pendingRestores.iterator();
        while (iterator.hasNext()) {
            var request = iterator.next();
            // Never build at a successor's unallocated origin. RoomRestoration.resume reads
            // the saved stage when a member enters the new hall.
            if (!request.hall().current()) {
                iterator.remove();
                continue;
            }
            if (request.noteOpen()) continue;
            iterator.remove();
            begin(request);
            return;
        }
    }

    /**
     * 启动区域修复过场。
     * @param level  服务端世界
     * @param areaId 完成的区域 ID
     */
    public static void start(ServerLevel level, int areaId) {
        start(level, areaId, null);
    }

    /**
     * 启动区域修复过场，指定拥有者 UUID。
     */
    public static void start(ServerLevel level, int areaId, java.util.UUID owner) {
        var request = new PendingRestore(level, areaId, owner, CommunityCenterOwnership.Hall.capture(owner));
        if (running || request.noteOpen()) {
            if (!activeRoom(level, request.hall().owner(), areaId) && !queuedRoom(level, request.hall().owner(), areaId))
                pendingRestores.addLast(request);
            return;
        }

        begin(request);
    }

    private static void begin(PendingRestore request) {
        ServerLevel level = request.level();
        int areaId = request.areaId();
        CCAreaRegistry.AreaBounds bounds = CCAreaRegistry.getArea(areaId);
        if (bounds == null) {
            StardewCraft.LOGGER.warn("[CC-CUTSCENE] Unknown area {}, running restore without cutscene", areaId);
            AreaRestoreHandler.restoreArea(level, areaId);
            return;
        }

        running = true;
        currentAreaId = areaId;
        activeLevel = level;
        activeHall = request.hall();
        com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.suppressSyncUntil(
                level, activeHall.owner(), level.getGameTime() + 1800);
        phase = -1;
        spawnedJunimos.clear();

        advancePhase();
    }

    /**
     * 每服务端 tick 调用。
     */
    public static void tick() {
        if (!running) {
            if (!pendingRestores.isEmpty()) startNextReady();
            return;
        }
        if (activeLevel == null) {
            stop();
            return;
        }
        if (!activeHall.current()) {
            // Keep the persisted repair stage. A new owner can have a different physical hall.
            for (var id : viewers) {
                var viewer = activeLevel.getServer().getPlayerList().getPlayer(id);
                if (viewer != null) PacketDistributor.sendToPlayer(viewer, CutscenePayload.clearScreen());
            }
            com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity.clearSyncSuppression(activeLevel, activeHall.owner());
            stop();
            return;
        }
        // A warp or dimension change can take a viewer outside the next broadcast.
        viewers.removeIf(id -> {
            ServerPlayer viewer = activeLevel.getServer().getPlayerList().getPlayer(id);
            if (viewer == null) return true;
            if (viewer.serverLevel() == activeLevel && insideHall(viewer)) return false;
            PacketDistributor.sendToPlayer(viewer, CutscenePayload.clearScreen());
            return true;
        });
        if (com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(activeLevel)) {
            return;
        }

        // Three original 60 Hz updates fit in one server tick. Keep independent trials,
        // including the possibility of several arrivals in the same frame.
        if (phase == 1 || phase == 2) {
            for (int frame = 1; frame <= 3; frame++) {
                if (phase == 1 && activeLevel.random.nextDouble() < .4) spawnSingleCutsceneJunimo();
                if (phase == 2) {
                    int elapsed = (MESSAGE_TICKS - phaseTicksRemaining) * 3 + frame;
                    if (elapsed > 0 && activeLevel.random.nextDouble() < elapsed / 600.0)
                        JunimoSpawner.roomSound(activeLevel, getCCOrigin(), getCenterPos(),
                                (activeLevel.random.nextBoolean() ? ModSounds.DUST_MEEP : ModSounds.JUNIMO_MEEP1).get(), .55f);
                }
            }
            for (var actor : spawnedJunimos) {
                if (actor.isAlive() && actor.onGround() && activeLevel.random.nextDouble() < 1 - .999 * .999 * .999) {
                    actor.jumpWithAnimation();
                    JunimoSpawner.roomSound(activeLevel, getCCOrigin(), actor.blockPosition(), ModSounds.JUNIMO_MEEP1.get(), 1);
                }
            }
        }

        phaseTicksRemaining--;
        // CommunityCenter phase 3 sends the carrier home one second before
        // controls return. The final star hands control straight to the goodbye.
        if (phase == 3 && phaseTicksRemaining == 20) {
            var uid = activeHall.owner() != null ? activeHall.owner() : new java.util.UUID(0L, 0L);
            if (CommunityCenterSavedData.get().areAllAreasComplete(uid)
                    && !hasQueuedRestore(activeLevel, activeHall.owner()) && !RoomRestoration.anyNeedsRepair(activeHall.owner())) {
                endOverlay();
                StarPlacementAnimator.finishCenter(activeLevel, getCCOrigin(), activeHall.owner());
                stop();
                return;
            }
            StarPlacementAnimator.spawnStarCarrier(activeLevel, currentAreaId, getCCOrigin(), activeHall.owner());
        }
        if (phaseTicksRemaining <= 0) {
            advancePhase();
        }
    }

    private static void advancePhase() {
        phase++;

        BlockPos center = getCenterPos();

        switch (phase) {
            case 0 -> {
                // Phase 0: 冻结 + 辉光
                phaseTicksRemaining = PHASE_0_TICKS;
                broadcastToCC(new CutscenePayload(
                        CutscenePayload.TYPE_AREA_RESTORE,
                        CutscenePayload.PHASE_FREEZE,
                        currentAreaId, center));
            }
            case 1 -> {
                phaseTicksRemaining = PHASE_1_TICKS;
                broadcastToCC(new CutscenePayload(
                        CutscenePayload.TYPE_AREA_RESTORE,
                        CutscenePayload.PHASE_APPEAR,
                        currentAreaId, center));
            }
            case 2 -> {
                // Phase 2: 辉光渐强 + wind 音效
                phaseTicksRemaining = PHASE_2_TICKS;
                broadcastToCC(new CutscenePayload(
                        CutscenePayload.TYPE_AREA_RESTORE,
                        CutscenePayload.PHASE_GLOW,
                        currentAreaId, center));

            }
            case 3 -> {
                // Phase 3: 移除临时 Junimo + 方块替换 + 闪白
                phaseTicksRemaining = PHASE_3_TICKS;
                broadcastToCC(new CutscenePayload(
                        CutscenePayload.TYPE_AREA_RESTORE,
                        CutscenePayload.PHASE_RESTORE,
                        currentAreaId, center));

                // SDV: 移除所有临时 Junimo
                for (JunimoEntity junimo : spawnedJunimos) {
                    if (junimo.isAlive()) {
                        junimo.discard();
                    }
                }
                spawnedJunimos.clear();

                // 执行方块替换
                int replaced = AreaRestoreHandler.restoreArea(activeLevel, currentAreaId, getCCOrigin());
                StardewCraft.LOGGER.info("[CC-CUTSCENE] Area {} restored, {} blocks replaced", currentAreaId, replaced);
                if (replaced < 0) {
                    endOverlay();
                    stop();
                    return;
                }
                RoomRestoration.repaired(activeHall.owner(), currentAreaId);
                JunimoSpawner.roomSound(activeLevel, getCCOrigin(), center, ModSounds.WAND.get(), 1);
                JunimoSpawner.roomSound(activeLevel, getCCOrigin(), center, ModSounds.WOODY_HIT.get(), .8f);
            }
            default -> {
                endOverlay();
                stop();
            }
        }
    }

    private static void spawnSingleCutsceneJunimo() {
        if (activeLevel == null) return;
        CCAreaRegistry.AreaBounds bounds = CCAreaRegistry.getArea(currentAreaId);
        if (bounds == null || !bounds.hasRoomBounds()) return;

        BlockPos notePos = bounds.noteWorldPos(getCCOrigin());
        JunimoEntity junimo = new JunimoEntity(
                com.stardew.craft.entity.ModEntities.JUNIMO.get(), activeLevel);

        BlockPos origin = getCCOrigin();
        BlockPos min = bounds.boundsMinWorld(origin);
        BlockPos max = bounds.boundsMaxWorld(origin);
        BlockPos spawnPos = new BlockPos(activeLevel.random.nextIntBetweenInclusive(min.getX(), max.getX()),
                notePos.getY(), activeLevel.random.nextIntBetweenInclusive(min.getZ(), max.getZ()));
        junimo.setPos(spawnPos.getX() + .5, spawnPos.getY(), spawnPos.getZ() + .5);
        if (!activeLevel.noCollision(junimo) || activeLevel.getBlockState(spawnPos.below()).getCollisionShape(
                activeLevel, spawnPos.below()).isEmpty()) return;
        if (!activeLevel.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, junimo.getBoundingBox()).isEmpty()) return;
        junimo.setJunimoColor(JunimoSpawner.helperColor(activeLevel.random));
        junimo.appearForRepair();
        junimo.addTag("cc_temporary");
        if (!activeLevel.addFreshEntity(junimo)) return;
        JunimoSpawner.roomSound(activeLevel, origin, spawnPos, ModSounds.TINY_WHIP.get(), 1);
        broadcastToCC(new CutscenePayload(CutscenePayload.TYPE_ROOM_SPARK,
                (byte) (activeLevel.random.nextBoolean() ? 5 : 46), currentAreaId, spawnPos));
        spawnedJunimos.add(junimo);
    }

    /**
     * 获取当前过场的 CC 原点（per-player 或默认）
     */
    private static BlockPos getCCOrigin() {
        if (activeHall != null && activeHall.owner() != null && activeLevel != null) {
            return PlayerInteriorAllocator.get(activeLevel).getCCOrigin(activeHall.owner());
        }
        return InteriorSubspaceManager.CC_ORIGIN;
    }

    /**
     * 获取当前区域的中心位置 (用于音效/效果)
     */
    private static BlockPos getCenterPos() {
        CCAreaRegistry.AreaBounds bounds = CCAreaRegistry.getArea(currentAreaId);
        if (bounds != null) {
            return bounds.noteWorldPos(getCCOrigin());
        }
        return InteriorSubspaceManager.CC_ORIGIN;
    }

    /**
     * 向 CC 室内区域的所有玩家广播 packet。
     */
    private static boolean insideHall(ServerPlayer player) {
        var owner = PlayerInteriorAllocator.get(activeLevel).findCCOwner(player.blockPosition());
        return owner != null && (activeHall.owner() == null || activeHall.owner().equals(owner)
                && CommunityCenterOwnership.shares(player.getUUID(), owner));
    }

    private static void endOverlay() {
        broadcastToCC(new CutscenePayload(CutscenePayload.TYPE_AREA_RESTORE,
                CutscenePayload.PHASE_END, currentAreaId, getCenterPos()));
    }

    private static void broadcastToCC(CutscenePayload payload) {
        if (activeLevel == null) return;
        for (ServerPlayer player : activeLevel.players()) {
            if (!insideHall(player)) continue;
            if (payload.cutsceneType() == CutscenePayload.TYPE_AREA_RESTORE) viewers.add(player.getUUID());
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private static void stop() {
        viewers.clear();
        running = false;
        currentAreaId = -1;
        phase = -1;
        activeLevel = null;
        activeHall = null;
        // 清理残留 Junimo
        for (JunimoEntity junimo : spawnedJunimos) {
            if (junimo.isAlive() && !junimo.isRemoved()) {
                junimo.startFadeOut();
            }
        }
        spawnedJunimos.clear();

        startNextReady();
    }

    public static boolean waitingToRestoreArea(ServerLevel level, java.util.UUID owner, int areaId) {
        // Phase 3 updates the room blocks before it can persist the successful replacement.
        if (activeRoom(level, owner, areaId)) return phase < 3;
        return queuedRoom(level, owner, areaId) || RoomRestoration.needsRepair(owner, areaId);
    }

    private static boolean activeRoom(ServerLevel level, java.util.UUID owner, int areaId) {
        return running && activeLevel == level && currentAreaId == areaId && activeHall.belongsTo(owner);
    }

    private static boolean queuedRoom(ServerLevel level, java.util.UUID owner, int areaId) {
        return pendingRestores.stream().anyMatch(p -> p.level() == level && p.areaId() == areaId
                && p.hall().belongsTo(owner));
    }

    public static boolean restoring(ServerLevel level, java.util.UUID owner) {
        return (running && activeLevel == level && activeHall.belongsTo(owner))
                || hasQueuedRestore(level, owner);
    }

    public static boolean isRunning() {
        return running;
    }

    /** Clears process-local state when a server closes so it cannot leak into another save. */
    public static void reset() {
        viewers.clear();
        running = false;
        currentAreaId = -1;
        phase = -1;
        phaseTicksRemaining = 0;
        activeLevel = null;
        activeHall = null;
        for (JunimoEntity junimo : spawnedJunimos) {
            if (junimo.isAlive() && !junimo.isRemoved()) {
                junimo.discard();
            }
        }
        spawnedJunimos.clear();
        pendingRestores.clear();
    }
}
