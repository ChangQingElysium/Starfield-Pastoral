package com.stardew.craft.communitycenter.junimo;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.state.RoomRestoration;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.reward.AreaCompletionService;
import com.stardew.craft.communitycenter.cutscene.GoodbyeDanceCutscene;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.cutscene.CutscenePayload;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity;
import com.stardew.craft.communitycenter.network.StarPlacedPayload;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;

/**
 * SDV parity: T3.1 — Star placement animation.
 * <p>
 * After an area completes, a Junimo returns to the hut, fetches a star,
 * pathfinds to the Star Plaque, and places it (incrementing the star count).
 * The same resident stays to greet nearby farmers.
 */
@SuppressWarnings("null")
public final class StarPlacementAnimator {

    private StarPlacementAnimator() {}

    // The south-facing fireplace spans x=31..34; SDV Junimo.fetchStar walks to tile (32,9).
    private static final BlockPos FIREPLACE = new BlockPos(34, 1, 8);
    private static final BlockPos STAR_APPROACH = new BlockPos(32, 1, 9);

    public static void finishCenter(ServerLevel level, BlockPos origin, UUID owner) {
        if (owner != null) {
            CommunityCenterSavedData.get().removeAddonData(owner, RoomRestoration.KEY);
            AreaCompletionService.finishCommunityCenterIfReady(level, owner);
        }
        for (var actor : carriers(level, origin)) actor.discard();
        BlockPos fireplace = origin.offset(FIREPLACE);
        if (level.getBlockEntity(fireplace) instanceof StarPlaqueBlockEntity plaque) {
            plaque.setNumberOfStars(6);
        } else {
            StardewCraft.LOGGER.warn("[CC-STAR] Missing community fireplace at {}", fireplace);
        }
        StarPlaqueBlockEntity.clearSyncSuppression(level, owner);
        for (ServerPlayer viewer : level.players()) {
            if (CommunityCenterOwnership.shares(viewer.getUUID(), owner))
                for (int area = 0; area < 6; area++) StarPlacedPayload.sendToPlayer(viewer, area);
        }
        GoodbyeDanceCutscene.start(level, origin);
    }

    private static java.util.List<JunimoEntity> carriers(ServerLevel level, BlockPos origin) {
        var hall = JunimoSpawner.hall(origin);
        return level.getEntitiesOfClass(JunimoEntity.class, hall, j -> j.getTags().contains("cc_carrier"));
    }

    public static void spawnStarCarrier(ServerLevel level, int areaId, BlockPos ccOrigin,
                                        UUID owner) {
        BlockPos origin = ccOrigin != null ? ccOrigin : InteriorSubspaceManager.CC_ORIGIN;
        BlockPos hut = origin.offset(CCAreaRegistry.JUNIMO_HUT_ENTRANCE_OFFSET);
        var hall = CommunityCenterOwnership.Hall.capture(owner);
        String tag = "cc_star_" + areaId;
        if (carriers(level, origin).stream().anyMatch(j -> j.getTags().contains(tag))) return;
        var junimo = JunimoSpawner.beginDelivery(level, JunimoSpawner.resident(level, origin, areaId),
                areaId, CCAreaRegistry.getArea(areaId).noteWorldPos(origin), RoomRestoration.color(owner, areaId), origin);
        if (junimo == null) return; // The saved delivery resumes on the next visit.
        junimo.addTag(tag);
        BlockPos start = junimo.blockPosition();
        JunimoSpawner.roomSound(level, origin, start, ModSounds.JUNIMO_MEEP1.get(), 1);
        JunimoSpawner.speakLater(level, junimo, "star");
        junimo.setTarget(hut, JunimoSpawner.FETCH, () -> {
            junimo.setHoldingType(JunimoEntity.HOLDING_STAR);
            JunimoSpawner.roomSound(level, origin, junimo.blockPosition(), ModSounds.DWOP.get(), 1);
            junimo.setTarget(origin.offset(STAR_APPROACH), JunimoSpawner.WALK, () -> {
                BlockPos fireplace = origin.offset(FIREPLACE);
                junimo.setHoldingType(JunimoEntity.HOLDING_NONE);
                JunimoSpawner.roomSound(level, origin, junimo.blockPosition(), ModSounds.TINY_WHIP.get(), 1);
                // Navigation can finish just off the approach tile. Lift from the carrier
                // and converge on the same plaque. A zero-count packet sends one exact vector.
                var startPoint = junimo.position().add(0, 1.2, 0);
                var plaquePoint = net.minecraft.world.phys.Vec3.atBottomCenterOf(origin.offset(STAR_APPROACH)).add(.52, 3.9, -.48);
                var travel = plaquePoint.subtract(startPoint);
                for (ServerPlayer viewer : level.players()) {
                    if (JunimoSpawner.hall(origin).contains(viewer.position()))
                        level.sendParticles(viewer, com.stardew.craft.weather.ModParticles.JUNIMO_PLAQUE_STAR.get(),
                                true, startPoint.x, startPoint.y, startPoint.z, 0, travel.x, travel.y, travel.z, 1);
                }
                StardewSimulationTaskScheduler.schedule(level, 64, () -> {
                    if (junimo.isRemoved()) return;
                    if (!hall.current()) {
                        // Leave the saved star pending for the successor's hall.
                        StarPlaqueBlockEntity.clearSyncSuppression(level, owner);
                        junimo.discard();
                        return;
                    }
                    RoomRestoration.placed(owner, areaId);
                    if (level.getBlockEntity(fireplace) instanceof StarPlaqueBlockEntity plaque) {
                        plaque.setNumberOfStars(owner == null ? plaque.getNumberOfStars() + 1 : RoomRestoration.starCount(owner));
                    } else {
                        StardewCraft.LOGGER.warn("[CC-STAR] Missing community fireplace at {}", fireplace);
                    }
                    for (ServerPlayer viewer : level.players()) {
                        if (JunimoSpawner.hall(origin).contains(viewer.position()))
                            PacketDistributor.sendToPlayer(viewer, new CutscenePayload(
                                    CutscenePayload.TYPE_STAR_FLASH, (byte)0, areaId, fireplace));
                        if (CommunityCenterOwnership.shares(viewer.getUUID(), owner))
                            StarPlacedPayload.sendToPlayer(viewer, areaId);
                    }
                    StarPlaqueBlockEntity.clearSyncSuppression(level, owner);
                    JunimoSpawner.befriend(junimo, areaId);
                    // Junimo.performStartDoneSpinning layers two simultaneous cues around the flash.
                    for (int i = 0; i < 2; i++)
                        JunimoSpawner.roomSound(level, origin, fireplace, ModSounds.YOBA.get(), .6f);
                });
            });
        });
    }
}
