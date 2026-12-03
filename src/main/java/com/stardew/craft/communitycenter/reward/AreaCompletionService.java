package com.stardew.craft.communitycenter.reward;

import com.stardew.craft.communitycenter.JunimoNotePlacer;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.greenhouse.GreenhouseRepair;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Unified "a CC area just completed" hook — shared by both routes:
 *
 * <ul>
 *   <li><b>Bundle path</b>: Junimo bundles all filled. Plays AreaRestoreCutscene
 *       (Junimo dance + interior block swap).</li>
 *   <li><b>Joja path</b>: Morris CD form purchase flushed the ccXxx flag next day.
 *       No Junimo cutscene (wrong tone); just mail + overworld rewards.</li>
 * </ul>
 *
 * <p>Area-specific rewards run after completion. The community center route
 * also checks for the end of its bundle progression.
 */
public final class AreaCompletionService {

    private AreaCompletionService() {}

    /**
     * @param player   the player who completed the area
     * @param areaId   0=Pantry, 1=CraftsRoom, 2=FishTank, 3=BoilerRoom, 4=Vault, 5=Bulletin
     * @param level    server level (must be stardew_valley)
     * @param jojaPath true if this was purchased via Joja CD form (skip interior Junimo cutscene)
     */
    public static void onAreaComplete(ServerPlayer player, int areaId, ServerLevel level, boolean jojaPath) {
        // area 已标记完成后立刻重算，确保该房间的 Junimo Note 当场消失。
        if (!jojaPath) {
            com.stardew.craft.communitycenter.cutscene.AreaRestoreCutscene.start(
                    level, areaId, player.getUUID());
            JunimoNotePlacer.ensureJunimoNotes(level, player.getUUID(),
                    PlayerInteriorAllocator.get(level).getCCOrigin(player.getUUID()));
        }

        // Readable letters belong to specific rewards, such as the bulletin thank-you.
        AreaRewardDispatcher.onAreaComplete(player, areaId, level);

        if (!jojaPath) finishCommunityCenterIfReady(player);
    }

    /**
     * 收集包路线完成一个区域（调用前已 {@code markAreaComplete}）：区域标记写给同农场全体农夫，
     * 再走共用的完成后果与遗漏奖励箱。
     */
    public static void completeByBundles(ServerPlayer player, int areaId) {
        if (areaId == 2) com.stardew.craft.mining.MountainBoulder.schedule(player, false);
        String flag = CCStoryFlags.areaFlag(areaId);
        if (areaId == 1) {
            com.stardew.craft.communitycenter.quarry.QuarryBridge.schedule(player, false);
            CCStoryFlags.addFarmFlagForTomorrow(player, flag);
        } else if (areaId == 3) {
            com.stardew.craft.minecart.MinecartRepair.schedule(player, false);
            CCStoryFlags.addFarmFlagForTomorrow(player, flag);
        } else if (areaId == 4) {
            com.stardew.craft.desert.DesertBusRepair.schedule(player, false);
            CCStoryFlags.addFarmFlagForTomorrow(player, flag);
        } else if (areaId == 0) {
            GreenhouseRepair.schedule(player, false);
            CCStoryFlags.addFarmFlagForTomorrow(player, flag);
        } else if (areaId == 5) {
            CCStoryFlags.addFarmFlagForTomorrow(player, flag);
        } else if (!flag.isEmpty()) CCStoryFlags.addFarmFlag(player, flag);
        if (player.level() instanceof ServerLevel serverLevel) {
            onAreaComplete(player, areaId, serverLevel, /*jojaPath=*/false);
            // Keep missed rewards in their persistent container instead of dropping them into the world.
            MissedRewardsService.ensureForPlayer(player);
        }
    }

    public static void finishCommunityCenterIfReady(ServerPlayer player) {
        if (CommunityCenterSavedData.get().areAllAreasComplete(player.getUUID())) {
            CCStoryFlags.addFarmFlag(player, CCStoryFlags.CC_IS_COMPLETE);
            com.stardew.craft.gingerisland.WillyInvitation.onRouteCompleted(player);
        }
    }
}
