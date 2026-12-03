package com.stardew.craft.secretnote;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.blockentity.MineChestBlockEntity;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MiningDataManager;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.mining.SkullCavernSessionManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.quest.QuestManager;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Secret note 10, at the original tile coordinates in the player's own mine room. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class SecretNoteStoryTriggerService {
    public static final int SKULL_CAVERN_FLOOR_100 = 220;

    public static final String EVENT = "qi_cavern_100";

    private SecretNoteStoryTriggerService() {
    }

    /** Also covers debug teleports and players loading directly on the target floor. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.tickCount % 10 != 0
                || !ModMiningDimensions.STARDEW_MINING.equals(player.serverLevel().dimension())) {
            return;
        }
        int floor = MiningDataManager.getPlayerData(player).getCurrentFloor();
        if (floor == SKULL_CAVERN_FLOOR_100) {
            startMeetingIfEligible(player, floor);
        }
    }

    public static boolean startMeetingIfEligible(ServerPlayer player, int internalFloor) {
        if (internalFloor != SKULL_CAVERN_FLOOR_100
                || player.level().dimension() != ModMiningDimensions.STARDEW_MINING) return false;
        var floor = MineFloorAddress.at(player.blockPosition());
        var data = PlayerDataManager.getPlayerData(player);
        if (floor.number() != internalFloor || !eligible(data)
                || !ServerCutsceneTracker.canStartEvent(player, EVENT)) return false;

        var level = player.serverLevel();
        var layout = OrdinaryMineLayout.load(level, floor);
        var origin = layout.position(floor, 0, 0);
        boolean honorable = qiCaveRunResult(player).honorable();
        PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload("qi_cave", origin.getX(), origin.getY(), origin.getZ()));
        PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload("qi_honorable", honorable ? 1 : 0, 0, 0));
        PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload("qi_staircases", honorable ? 0 : 1, 0, 0));
        if (!ServerCutsceneTracker.startEvent(player, EVENT)) return false;
        var quests = QuestManager.of(player);
        if (quests != null && quests.hasQuest("30")) quests.removeQuest("30", player);
        if (level.getBlockEntity(layout.position(floor, 9, 9)) instanceof MineChestBlockEntity chest) {
            chest.consumeStoryReward(player);
        }
        return true;
    }

    static boolean eligible(PlayerStardewData data) {
        // A legacy reward bottle can still be consumed using the original item.
        return data.hasSeenSecretNote("stardewcraft:10")
                && !data.hasMailFlag(SecretNoteStoryFlags.QI_CAVE)
                && !data.hasMailFlag(SecretNoteStoryFlags.IRIDIUM_MILK_CONSUMED)
                && !data.hasMailFlag(SecretNoteStoryFlags.QI_CAVE_TEMP_REWARD_GRANTED);
    }

    public static QiCaveRunResult qiCaveRunResult(ServerPlayer player) {
        int craftedStairs = SkullCavernSessionManager.getCraftedStaircasesUsed(player);
        return new QiCaveRunResult(craftedStairs, isHonorableQiCaveRun(craftedStairs));
    }

    static boolean isHonorableQiCaveRun(int craftedStaircasesUsed) {
        return craftedStaircasesUsed <= 10;
    }

    public record QiCaveRunResult(int craftedStaircasesUsed, boolean honorable) {
    }
}
