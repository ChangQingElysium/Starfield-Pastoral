package com.stardew.craft.communitycenter.cutscene;

import com.stardew.craft.communitycenter.junimo.JunimoSpawner;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.communitycenter.restore.AreaRestoreHandler;
import com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** CommunityCenter.junimoGoodbyeDance through loadJunimoHut, relative to this farm's hall. */
public final class GoodbyeDanceCutscene {

    private GoodbyeDanceCutscene() {}

    private static boolean running = false;
    private static int phase = -1;
    private static int phaseTicksRemaining = 0;
    private static ServerLevel activeLevel;
    private static BlockPos activeCcOrigin;
    private static final List<JunimoEntity> dancingJunimos = new ArrayList<>();
    private static final ArrayDeque<PendingDance> pendingDances = new ArrayDeque<>();

    private record PendingDance(ServerLevel level, BlockPos ccOrigin) {}
    private static final List<UUID> audience = new ArrayList<>();
    // Indexed by area, including the vault and bulletin board in their original order.
    private static final List<BlockPos> PLACES = List.of(
            new BlockPos(23, 1, 11), new BlockPos(27, 1, 11), new BlockPos(24, 1, 12),
            new BlockPos(28, 1, 12), new BlockPos(26, 1, 12), new BlockPos(25, 1, 11));
    private static final BlockPos STAGE = new BlockPos(25, 1, 11);

    /**
     * Start the goodbye dance cutscene.
     * Should be called after the LAST area's restore cutscene completes.
     */
    public static void start(ServerLevel level) {
        start(level, null);
    }

    /**
     * Per-player 版本，指定 CC 原点。
     */
    public static void start(ServerLevel level, BlockPos ccOrigin) {
        if (running) {
            BlockPos resolvedOrigin = ccOrigin != null ? ccOrigin : InteriorSubspaceManager.CC_ORIGIN;
            boolean duplicate = pendingDances.stream().anyMatch(queued ->
                    queued.level() == level && queued.ccOrigin().equals(resolvedOrigin));
            if (!duplicate) {
                pendingDances.addLast(new PendingDance(level, resolvedOrigin));
            }
            return;
        }

        running = true;
        activeLevel = level;
        activeCcOrigin = ccOrigin != null ? ccOrigin : InteriorSubspaceManager.CC_ORIGIN;
        phase = -1;
        dancingJunimos.clear();

        advancePhase();
    }

    public static void tick() {
        if (!running) return;
        if (activeLevel == null) {
            stop();
            return;
        }
        if (com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(activeLevel)) {
            return;
        }

        if (phase == 2) dance();
        if (--phaseTicksRemaining <= 0) advancePhase();
    }

    private static void advancePhase() {
        switch (++phase) {
            case 0 -> {
                audience.clear();
                var interiors = PlayerInteriorAllocator.get(activeLevel);
                for (ServerPlayer player : activeLevel.players()) {
                    UUID owner = interiors.findCCOwner(player.blockPosition());
                    if (owner != null && interiors.getCCOrigin(owner).equals(activeCcOrigin))
                        audience.add(player.getUUID());
                }
                phaseTicksRemaining = 20;
                broadcast(CutscenePayload.PHASE_FREEZE);
            }
            case 1 -> {
                JunimoSpawner.removeIdleJunimos(activeLevel, activeCcOrigin);
                int index = 0;
                for (ServerPlayer player : viewers()) {
                    BlockPos mark = activeCcOrigin.offset(29 + index / 3, 1, 11 + index % 3);
                    index++;
                    double x = mark.getX() + .5, z = mark.getZ() + .5;
                    if (activeLevel.noCollision(player, player.getBoundingBox().move(
                            x - player.getX(), mark.getY() - player.getY(), z - player.getZ()))) {
                        player.stopRiding();
                        player.connection.teleport(x, mark.getY(), z, 90, 0);
                    }
                }
                for (int area = 0; area < PLACES.size(); area++) {
                    BlockPos pos = activeCcOrigin.offset(PLACES.get(area));
                    var junimo = new JunimoEntity(ModEntities.JUNIMO.get(), activeLevel);
                    junimo.addTag("cc_farewell");
                    junimo.setJunimoColor(JunimoSpawner.getColorForArea(area));
                    junimo.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                    junimo.setYRot(-90);
                    junimo.setYHeadRot(-90);
                    junimo.setYBodyRot(-90);
                    activeLevel.addFreshEntity(junimo);
                    dancingJunimos.add(junimo);
                }
                phaseTicksRemaining = 64;
                broadcast(CutscenePayload.PHASE_APPEAR);
            }
            case 2 -> {
                for (int area = 0; area < dancingJunimos.size(); area++)
                    dancingJunimos.get(area).beginGoodbyeDance((area & 1) != 0);
                phaseTicksRemaining = 100;
                broadcast(CutscenePayload.PHASE_GLOW);
            }
            case 3 -> {
                for (var junimo : dancingJunimos) junimo.fadeAfterGoodbye();
                phaseTicksRemaining = 72;
            }
            default -> {
                // The six individual rooms have already been repaired. Finish the shared hall
                // only now, so the hut remains behind the dancers throughout their farewell.
                AreaRestoreHandler.restoreAllRemaining(activeLevel, activeCcOrigin);
                if (activeLevel.getBlockEntity(activeCcOrigin.offset(34, 1, 8)) instanceof StarPlaqueBlockEntity plaque)
                    plaque.setNumberOfStars(6);
                activeLevel.playSound(null, activeCcOrigin.offset(STAGE), ModSounds.WAND.get(), SoundSource.NEUTRAL, 1, 1);
                broadcast(CutscenePayload.PHASE_RESTORE);
                for (var player : viewers())
                    player.displayClientMessage(Component.translatable("stardewcraft.cc.farewell.returned"), true);
                stop();
            }
        }
    }

    private static void dance() {
        for (var junimo : dancingJunimos) {
            // One percent per original frame, three frames per server tick.
            if (!junimo.onGround() || activeLevel.random.nextDouble() >= 1 - Math.pow(.99, 3)) continue;
            junimo.jumpWithAnimation();
            if (activeLevel.random.nextFloat() < .15f) {
                var text = Component.translatable(activeLevel.random.nextBoolean()
                        ? "stardewcraft.cc.farewell.bye" : "stardewcraft.cc.farewell.goodbye");
                var bubble = new NpcSpeechBubblePayload(junimo.getId(), text, 42);
                for (var player : viewers()) PacketDistributor.sendToPlayer(player, bubble);
            }
        }
    }

    private static List<ServerPlayer> viewers() {
        return activeLevel.players().stream().filter(p -> audience.contains(p.getUUID())).toList();
    }

    private static void broadcast(byte phaseId) {
        var packet = new CutscenePayload(CutscenePayload.TYPE_GOODBYE_DANCE, phaseId, -1, activeCcOrigin.offset(STAGE));
        for (var player : viewers()) PacketDistributor.sendToPlayer(player, packet);
    }

    private static void stop() {
        running = false;
        phase = -1;
        activeLevel = null;
        activeCcOrigin = null;
        for (JunimoEntity junimo : dancingJunimos) {
            if (junimo.isAlive() && !junimo.isRemoved()) {
                junimo.startFadeOut();
            }
        }
        dancingJunimos.clear();
        audience.clear();

        PendingDance next = pendingDances.pollFirst();
        if (next != null) {
            start(next.level(), next.ccOrigin());
        }
    }

    /** A server may stop between the final deposit and removal of the hut. */
    public static void resumeIfInterrupted(ServerLevel level, UUID owner, BlockPos origin) {
        if (!com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get().areAllAreasComplete(owner)
                || !level.getBlockState(origin.offset(25, 1, 9)).is(com.stardew.craft.block.ModBlocks.JUNIMO_HUT_DECOR.get())
                || com.stardew.craft.communitycenter.state.RoomRestoration.pending(owner)
                || AreaRestoreCutscene.restoring(level, owner)
                || (activeLevel == level && origin.equals(activeCcOrigin))
                || pendingDances.contains(new PendingDance(level, origin))) return;
        var stage = new net.minecraft.world.phys.AABB(origin.offset(STAGE)).inflate(6);
        for (var actor : level.getEntitiesOfClass(JunimoEntity.class, stage, j -> j.getTags().contains("cc_farewell")))
            actor.discard();
        if (level.getBlockEntity(origin.offset(34, 1, 8)) instanceof StarPlaqueBlockEntity plaque)
            plaque.setNumberOfStars(6);
        start(level, origin);
    }

    public static boolean isRunning() {
        return running;
    }

    /** Clears process-local state when a server closes so it cannot leak into another save. */
    public static void reset() {
        running = false;
        phase = -1;
        phaseTicksRemaining = 0;
        activeLevel = null;
        activeCcOrigin = null;
        for (JunimoEntity junimo : dancingJunimos) {
            if (junimo.isAlive() && !junimo.isRemoved()) {
                junimo.discard();
            }
        }
        dancingJunimos.clear();
        pendingDances.clear();
        audience.clear();
    }
}
