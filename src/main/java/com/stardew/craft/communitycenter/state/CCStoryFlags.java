package com.stardew.craft.communitycenter.state;

import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.server.level.ServerPlayer;

/**
 * 社区中心故事进度标记。
 * 使用 {@link PlayerStardewData#hasMailFlag} / {@link PlayerStardewData#addMailFlag} 持久化。
 */
public final class CCStoryFlags {

    private CCStoryFlags() {}

    // ── 主线进度 ──
    /** CC 大门已解锁（Lewis 带路后设置） */
    public static final String CC_DOOR_UNLOCKED   = "ccDoorUnlock";
    /** 首次看到 JunimoNote（触发巫师邀请信） */
    public static final String SEEN_JUNIMO_NOTE    = "seenJunimoNote";
    /** 能读懂 Junimo 文字（巫师解锁后设置） */
    public static final String CAN_READ_JUNIMO     = "canReadJunimoText";
    /** 全部区域完成 */
    public static final String CC_IS_COMPLETE      = "ccIsComplete";
    /** 玩家已获得骷髅钥匙（SDV mailReceived "HasSkullKey"）——骷髅矿洞通行证 */
    public static final String HAS_SKULL_KEY       = "HasSkullKey";
    /** SDV specialItems 钱包/去重项：骷髅钥匙 */
    public static final String SKULL_KEY_SPECIAL_ITEM = "stardewcraft:skull_key";

    // ── 巫师邀请信 ──
    /** 巫师邀请信邮件 ID */
    public static final String WIZARD_JUNIMO_NOTE  = "wizardJunimoNote";

    // ── 区域完成标记（与 CommunityCenterProgress.getAreaRewardMailFlag() 一致） ──
    public static final String CC_PANTRY      = "ccPantry";
    public static final String CC_CRAFTS_ROOM = "ccCraftsRoom";
    public static final String CC_FISH_TANK   = "ccFishTank";
    public static final String CC_BOILER_ROOM = "ccBoilerRoom";
    public static final String CC_VAULT       = "ccVault";
    public static final String CC_BULLETIN    = "ccBulletin";

    /** 根据 areaId 获取区域完成标记 */
    public static String areaFlag(int areaId) {
        return switch (areaId) {
            case 0 -> CC_PANTRY;
            case 1 -> CC_CRAFTS_ROOM;
            case 2 -> CC_FISH_TANK;
            case 3 -> CC_BOILER_ROOM;
            case 4 -> CC_VAULT;
            case 5 -> CC_BULLETIN;
            default -> "";
        };
    }

    // ── Joja 线 ──
    /** 已支付 5000g 入会 Joja 超市（SDV mailReceived "JojaMember"） */
    public static final String JOJA_MEMBER          = "JojaMember";
    /** 已见过 Morris 首次问候（SDV mailReceived "JojaGreeting"） */
    public static final String JOJA_GREETING        = "JojaGreeting";
    /** 已购买 Vault（矿车铁轨修复） */
    public static final String JOJA_VAULT           = "jojaVault";
    /** 已购买 Boiler Room（矿车系统） */
    public static final String JOJA_BOILER_ROOM     = "jojaBoilerRoom";
    /** 已购买 Crafts Room（山区断桥） */
    public static final String JOJA_CRAFTS_ROOM     = "jojaCraftsRoom";
    /** 已购买 Pantry（老农场 → 温室） */
    public static final String JOJA_PANTRY          = "jojaPantry";
    /** 已购买 Fish Tank（矿洞入口炸石） */
    public static final String JOJA_FISH_TANK       = "jojaFishTank";
    public static final String SEEN_ABANDONED_NOTE = "hasSeenAbandonedJunimoNote";
    public static final String ABANDONED_OPEN = "abandonedJojaMartAccessible";
    /** 已购买电影院（ccMovieTheater + ccMovieTheaterJoja） */
    public static final String CC_MOVIE_THEATER     = "ccMovieTheater";
    public static final String CC_MOVIE_THEATER_JOJA = "ccMovieTheaterJoja";

    public static final String CINEMA_RECORD = "stardewcraft:community_cinema";

    public static void scheduleMovieTheater(ServerPlayer player, boolean joja) {
        var progress = CommunityCenterSavedData.get();
        var farmer = player.getUUID();
        var record = progress.getAddonData(farmer, CINEMA_RECORD);
        if (record != null && record.getInt("BuildDay") > 0) return;
        if (record == null) record = new net.minecraft.nbt.CompoundTag();
        record.putInt("BuildDay", com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay() + 1);
        record.putBoolean("Joja", joja);
        if (!joja) record.putUUID("Donor", farmer);
        progress.putAddonData(farmer, CINEMA_RECORD, record);
        addFarmFlagForTomorrow(player, CC_MOVIE_THEATER);
        if (joja) addFarmFlagForTomorrow(player, CC_MOVIE_THEATER_JOJA);
    }

    /** CD form 5 格按钮对应的 joja flag */
    public static String jojaAreaFlag(int buttonIdx) {
        return switch (buttonIdx) {
            case 0 -> JOJA_VAULT;
            case 1 -> JOJA_BOILER_ROOM;
            case 2 -> JOJA_CRAFTS_ROOM;
            case 3 -> JOJA_PANTRY;
            case 4 -> JOJA_FISH_TANK;
            default -> "";
        };
    }

    /** CD form 按钮对应的 CC 区域 mail flag（Joja 购买会同时寄出两封，这里返回 cc* 那一封） */
    public static String jojaButtonToCcFlag(int buttonIdx) {
        return switch (buttonIdx) {
            case 0 -> CC_VAULT;
            case 1 -> CC_BOILER_ROOM;
            case 2 -> CC_CRAFTS_ROOM;
            case 3 -> CC_PANTRY;
            case 4 -> CC_FISH_TANK;
            default -> "";
        };
    }

    public static boolean isJojaMember(ServerPlayer player) {
        return hasFlag(player, JOJA_MEMBER);
    }

    public static boolean finishedJojaRoute(PlayerStardewData owner) {
        return finishedJojaRoute(owner::hasMailFlag);
    }

    public static boolean finishedJojaRoute(java.util.function.Predicate<String> hasFlag) {
        boolean joja = hasFlag.test(JOJA_MEMBER);
        for (int i = 0; i < 5; i++) {
            if (hasFlag.test(jojaAreaFlag(i))) joja = true;
            else if (!hasFlag.test(jojaButtonToCcFlag(i))) return false;
        }
        return joja;
    }

    public static boolean finishedCommunityCenter(PlayerStardewData owner) {
        return finishedCommunityCenter(owner::hasMailFlag);
    }

    public static boolean finishedCommunityCenter(java.util.function.Predicate<String> hasFlag) {
        for (int i = 0; i < 6; i++) if (!hasFlag.test(areaFlag(i))) return false;
        return true;
    }

    /** SDV IS_COMMUNITY_CENTER_COMPLETE checks all six rooms and excludes Joja members. */
    public static boolean farmCompletedCommunityRoute(java.util.UUID farmer) {
        return !farmHasFlag(farmer, JOJA_MEMBER) && finishedCommunityCenter(flag -> farmHasFlag(farmer, flag));
    }

    public static boolean farmCompletedJojaRoute(java.util.UUID farmer) {
        return finishedJojaRoute(flag -> farmHasFlag(farmer, flag));
    }

    // ── 农场共享的路线标记 ──

    /**
     * 原版以 {@code sendToEveryone} 写给全体农夫、或只读主机的世界级路线标记。
     * 本项目按农场保存生效日，同步个人邮件供事件、日程和界面读取。
     */
    public static final java.util.List<String> FARM_ROUTE_FLAGS = java.util.List.of(
            CC_PANTRY, CC_CRAFTS_ROOM, CC_FISH_TANK, CC_BOILER_ROOM, CC_VAULT, CC_BULLETIN, CC_IS_COMPLETE,
            JOJA_MEMBER, JOJA_VAULT, JOJA_BOILER_ROOM, JOJA_CRAFTS_ROOM, JOJA_PANTRY, JOJA_FISH_TANK,
            ABANDONED_OPEN, CC_MOVIE_THEATER, CC_MOVIE_THEATER_JOJA);

    private static final String RUINS_ACCESS = "stardewcraft:abandoned_store_access";

    static void recordRuinsOpening(CommunityCenterSavedData data, java.util.UUID farmer, int day) {
        var record = data.getAddonData(farmer, RUINS_ACCESS);
        if (record != null && record.getInt("OpenDay") <= day) return;
        var date = new net.minecraft.nbt.CompoundTag();
        date.putInt("OpenDay", day);
        data.putAddonData(farmer, RUINS_ACCESS, date);
    }

    private static boolean ruinsAvailable(java.util.UUID farmer, boolean scheduled) {
        var record = CommunityCenterSavedData.get().getAddonData(farmer, RUINS_ACCESS);
        return record != null && (scheduled || record.getInt("OpenDay") <= com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
    }

    /** 立即为该玩家所在农场的全体农夫写入标记。 */
    public static void addFarmFlag(ServerPlayer player, String flag) {
        addFarmFlag(player.serverLevel(), player.getUUID(), flag);
    }

    public static void addFarmFlag(net.minecraft.server.level.ServerLevel level, java.util.UUID owner, String flag) {
        if (FarmTownHistory.tracksMail(flag))
            FarmTownHistory.record(CommunityCenterSavedData.get(level),owner,flag,
                    com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
        if (flag == null || flag.isBlank()) return;
        if (ABANDONED_OPEN.equals(flag)) recordRuinsOpening(CommunityCenterSavedData.get(), owner, com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
        for (java.util.UUID farmer : CommunityCenterOwnership.farmers(owner)) {
            PlayerDataManager.get().getOrCreateData(farmer).addMailFlag(flag);
        }
        PlayerDataManager.get().setDirty();
    }

    /** SDV {@code addMailForTomorrow(flag, noLetter: true, sendToEveryone: true)}，范围为同一农场。 */
    public static void addFarmFlagForTomorrow(ServerPlayer player, String flag) {
        if (FarmTownHistory.tracksMail(flag))
            FarmTownHistory.record(CommunityCenterSavedData.get(player.serverLevel()),player.getUUID(),flag,
                    com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay() + 1);
        if (flag == null || flag.isBlank()) return;
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        if (ABANDONED_OPEN.equals(flag)) recordRuinsOpening(CommunityCenterSavedData.get(), player.getUUID(), today + 1);
        for (java.util.UUID farmer : CommunityCenterOwnership.farmers(player.getUUID())) {
            PlayerStardewData data = PlayerDataManager.get().getOrCreateData(farmer);
            if (!data.hasMailFlag(flag)) data.addMailFlagForTomorrow(flag, today);
        }
        PlayerDataManager.get().setDirty();
    }

    /** Effective farm flag only. A membership queued for tomorrow cannot convert the room today. */
    public static boolean farmHasFlag(ServerPlayer player, String flag) {
        return farmHasFlag(player.getUUID(), flag);
    }

    private static boolean isCinemaFlag(String flag) {
        return CC_MOVIE_THEATER.equals(flag) || CC_MOVIE_THEATER_JOJA.equals(flag);
    }

    private static boolean hasCinema(java.util.UUID player, String flag, boolean includeScheduled) {
        var site = FarmCinema.site(CommunityCenterSavedData.get(), player,
                com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay(), includeScheduled);
        return site != FarmCinema.Site.NONE && (!CC_MOVIE_THEATER_JOJA.equals(flag) || site == FarmCinema.Site.FORMER_COMMUNITY_CENTER);
    }

    public static boolean farmHasFlag(java.util.UUID player, String flag) {
        if (CC_DOOR_UNLOCKED.equals(flag) || FarmTownHistory.tracksMail(flag))
            return FarmTownHistory.effective(CommunityCenterSavedData.get(), player, flag);
        if (ABANDONED_OPEN.equals(flag)) return ruinsAvailable(player, false);
        if (isCinemaFlag(flag)) return hasCinema(player, flag, false);
        for (var farmer : CommunityCenterOwnership.farmers(player)) {
            var data = PlayerDataManager.get().getData(farmer);
            if (data != null && data.hasMailFlag(flag)) return true;
        }
        return false;
    }

    /** SDV {@code doesAnyFarmerHaveOrWillReceiveMail}，范围为同一农场。 */
    public static boolean farmHasOrWillHave(ServerPlayer player, String flag) {
        if (CC_DOOR_UNLOCKED.equals(flag) || FarmTownHistory.tracksMail(flag))
            return FarmTownHistory.scheduled(CommunityCenterSavedData.get(), player.getUUID(), flag);
        if (ABANDONED_OPEN.equals(flag)) return ruinsAvailable(player.getUUID(), true);
        if (isCinemaFlag(flag)) return hasCinema(player.getUUID(), flag, true);
        for (java.util.UUID farmer : CommunityCenterOwnership.farmers(player.getUUID())) {
            PlayerStardewData data = PlayerDataManager.get().getData(farmer);
            if (data != null && (data.hasMailFlag(flag) || data.hasMailFlagForTomorrow(flag))) return true;
        }
        return false;
    }

    // ── 便捷查询 ──

    public static boolean hasFlag(ServerPlayer player, String flag) {
        return PlayerDataManager.getPlayerData(player).hasMailFlag(flag);
    }

    /**
     * Checks a world-level story unlock backed by any persisted player's progress.
     * Global NPC schedules must not depend on which player happens to be online first.
     */
    public static boolean anyPlayerHasFlag(String flag) {
        if (flag == null || flag.isBlank()) {
            return false;
        }
        return PlayerDataManager.get().getAllPlayerData().values().stream()
                .anyMatch(data -> data.hasMailFlag(flag));
    }

    public static void addFlag(ServerPlayer player, String flag) {
        if (FarmTownHistory.tracksMail(flag))
            FarmTownHistory.record(CommunityCenterSavedData.get(player.serverLevel()),player.getUUID(),flag,
                    com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay());
        PlayerDataManager.getPlayerData(player).addMailFlag(flag);
    }

    public static boolean canReadJunimoText(ServerPlayer player) {
        return com.stardew.craft.mail.MailService.hasOrWillReceiveMail(
                PlayerDataManager.getPlayerData(player), CAN_READ_JUNIMO);
    }

    public static boolean hasSeenJunimoNote(ServerPlayer player) {
        return hasFlag(player, SEEN_JUNIMO_NOTE);
    }
}
