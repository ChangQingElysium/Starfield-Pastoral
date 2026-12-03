package com.stardew.craft.communitycenter.state;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 旧存档迁移到按农场共享的社区中心／Joja 进度。
 *
 * <ul>
 *   <li>路线标记：把同农场各成员已有的 cc、joja 区域与 JojaMember 等标记补给每位成员。</li>
 *   <li>Joja 误写的 {@code ccIsComplete}：原版只在祝尼魔取回最后一颗星时写入（Junimo.cs:308），
 *       Joja 路线从不写。旧实现买齐五项会写入，这里撤销。</li>
 *   <li>合并后已集齐但未修复的区域：在成员登录时补走正常完成流程。</li>
 * </ul>
 */
public final class CommunityCenterMigration {

    private CommunityCenterMigration() {}

    /** 读档合并时调用一次：所有已保存玩家。 */
    static void migrateRouteFlags(CommunityCenterSavedData data) {
        List<UUID> players = new ArrayList<>(PlayerDataManager.get().getAllPlayerData().keySet());
        int pulled = 0;
        for (UUID player : players) {
            if (CCStoryFlags.pullFarmRouteFlags(player)) pulled++;
        }
        int revoked = 0;
        for (UUID player : players) {
            if (revokeJojaCompletion(data, player)) revoked++;
        }
        StardewCraft.LOGGER.info("[COMMUNITY CENTER] Route flag migration: {} players synced, {} Joja ccIsComplete revoked",
                pulled, revoked);
    }

    /** 登录时：补同步路线标记，并补走合并遗留的区域完成。 */
    public static void onLogin(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        CommunityCenterSavedData data = CommunityCenterSavedData.get(level);
        // Version 1 stored a single unowned world record. The first farmer to
        // log in inherits it once, including when that farmer belongs to a farm.
        data.moveProgress(new UUID(0L, 0L), CommunityCenterOwnership.progressKey(player.getUUID()));
        CCStoryFlags.pullFarmRouteFlags(player.getUUID());
        revokeJojaCompletion(data, player.getUUID());
        for (int area : data.takePendingAreaCompletions(player.getUUID())) {
            if (data.markAreaComplete(player.getUUID(), area)) {
                com.stardew.craft.communitycenter.reward.AreaCompletionService.completeByBundles(player, area);
            }
        }
    }

    /** Joja 会员的农场社区中心没有由祝尼魔修完时，撤销误写的 ccIsComplete。 */
    private static boolean revokeJojaCompletion(CommunityCenterSavedData data, UUID player) {
        PlayerStardewData own = PlayerDataManager.get().getData(player);
        if (own == null || !(own.hasMailFlag(CCStoryFlags.CC_IS_COMPLETE)
                || own.hasMailFlagForTomorrow(CCStoryFlags.CC_IS_COMPLETE))) return false;
        if (data.areAllAreasComplete(player)) return false;
        boolean jojaMember = false;
        for (UUID farmer : CommunityCenterOwnership.farmers(player)) {
            PlayerStardewData d = PlayerDataManager.get().getData(farmer);
            if (d != null && (d.hasMailFlag(CCStoryFlags.JOJA_MEMBER) || d.hasMailFlagForTomorrow(CCStoryFlags.JOJA_MEMBER))) {
                jojaMember = true;
                break;
            }
        }
        if (!jojaMember) return false;
        for (UUID farmer : CommunityCenterOwnership.farmers(player)) {
            PlayerStardewData d = PlayerDataManager.get().getData(farmer);
            if (d == null) continue;
            d.removeMailFlag(CCStoryFlags.CC_IS_COMPLETE);
            d.removeMailFlagForTomorrow(CCStoryFlags.CC_IS_COMPLETE);
        }
        PlayerDataManager.get().setDirty();
        return true;
    }
}
