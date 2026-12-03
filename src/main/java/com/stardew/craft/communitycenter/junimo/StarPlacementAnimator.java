package com.stardew.craft.communitycenter.junimo;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.cutscene.CutscenePayload;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.communitycenter.block.StarPlaqueBlockEntity;
import com.stardew.craft.communitycenter.network.StarPlacedPayload;
import com.stardew.craft.communitycenter.restore.CCAreaRegistry;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.junimo.JunimoEntity;
import com.stardew.craft.interior.InteriorSubspaceManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import java.util.UUID;

/**
 * SDV parity: T3.1 — Star placement animation.
 * <p>
 * After an area completes, a Junimo returns to the hut, fetches a star,
 * pathfinds to the Star Plaque, and places it (incrementing the star count).
 * The Junimo then fades out.
 */
@SuppressWarnings("null")
public final class StarPlacementAnimator {

    private StarPlacementAnimator() {}

    // The south-facing fireplace spans x=31..34; SDV Junimo.fetchStar walks to tile (32,9).
    private static final BlockPos FIREPLACE = new BlockPos(34, 1, 8);
    private static final BlockPos STAR_APPROACH = new BlockPos(32, 1, 9);

    public static void spawnStarCarrier(ServerLevel level, int areaId, BlockPos ccOrigin,
                                        UUID owner) {
        BlockPos origin = ccOrigin != null ? ccOrigin : InteriorSubspaceManager.CC_ORIGIN;
        BlockPos hut = origin.offset(CCAreaRegistry.JUNIMO_HUT_ENTRANCE_OFFSET);
        BlockPos start = CCAreaRegistry.getArea(areaId).noteWorldPos(origin);
        var junimo = new JunimoEntity(ModEntities.JUNIMO.get(), level);
        junimo.setJunimoColor(JunimoSpawner.getColorForArea(areaId));
        junimo.setPos(start.getX() + .5, start.getY(), start.getZ() + .5);
        level.addFreshEntity(junimo);
        junimo.setTarget(hut, () -> {
            junimo.setHoldingType(JunimoEntity.HOLDING_STAR);
            level.playSound(null, hut, ModSounds.DWOP.get(), SoundSource.NEUTRAL, 1, 1.2F);
            junimo.setTarget(origin.offset(STAR_APPROACH), () -> {
                BlockPos fireplace = origin.offset(FIREPLACE);
                junimo.setHoldingType(JunimoEntity.HOLDING_NONE);
                level.playSound(null, fireplace, ModSounds.TINY_WHIP.get(), SoundSource.NEUTRAL, 1, 1);
                var spin = new CutscenePayload(
                        CutscenePayload.TYPE_STAR_SPIN, (byte)0, areaId,
                        origin.offset(STAR_APPROACH));
                for (ServerPlayer viewer : level.players()) {
                    if (viewer.blockPosition().closerThan(fireplace, 80))
                        PacketDistributor.sendToPlayer(viewer, spin);
                }
                StardewSimulationTaskScheduler.schedule(level, 64, () -> {
                    if (level.getBlockEntity(fireplace) instanceof StarPlaqueBlockEntity plaque) {
                        plaque.setNumberOfStars(plaque.getNumberOfStars() + 1);
                    } else {
                        StardewCraft.LOGGER.warn("[CC-STAR] Missing community fireplace at {}", fireplace);
                    }
                    for (ServerPlayer viewer : level.players()) {
                        if (viewer.blockPosition().closerThan(fireplace, 80))
                            PacketDistributor.sendToPlayer(viewer, new CutscenePayload(
                                    CutscenePayload.TYPE_STAR_FLASH, (byte)0, areaId, fireplace));
                        if (CommunityCenterOwnership.shares(viewer.getUUID(), owner))
                            StarPlacedPayload.sendToPlayer(viewer, areaId);
                    }
                    StarPlaqueBlockEntity.clearSyncSuppression(level, owner);
                    junimo.startFadeOut();
                    level.playSound(null, fireplace, ModSounds.YOBA.get(), SoundSource.NEUTRAL, 1, 1);
                });
            });
        });
    }
}
