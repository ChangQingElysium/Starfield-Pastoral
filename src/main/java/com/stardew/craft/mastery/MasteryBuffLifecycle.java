package com.stardew.craft.mastery;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;

import java.util.List;

/**
 * 雕像类 buff 生命周期管理 — SDV `Duration=-2` 语义：持续到次日清晨。
 * 玩家睡觉时调用 {@link #clearAllDailyMasteryBuffs} 把这 12 个 buff 全部移除。
 */
public final class MasteryBuffLifecycle {

    private MasteryBuffLifecycle() {}

    /** 7 个 Statue of Blessings buff + 5 个 Dwarf Statue buff —— 都在每日清晨清零。 */
    private static final List<Holder<MobEffect>> BLESSINGS = List.of(
        ModMobEffects.STATUE_OF_BLESSINGS_0,
        ModMobEffects.STATUE_OF_BLESSINGS_1,
        ModMobEffects.STATUE_OF_BLESSINGS_2,
        ModMobEffects.STATUE_OF_BLESSINGS_3,
        ModMobEffects.STATUE_OF_BLESSINGS_4,
        ModMobEffects.STATUE_OF_BLESSINGS_5,
        ModMobEffects.STATUE_OF_BLESSINGS_6
    );
    public static final List<Holder<MobEffect>> DWARF_BUFFS = List.of(
        ModMobEffects.DWARF_STATUE_0,
        ModMobEffects.DWARF_STATUE_1,
        ModMobEffects.DWARF_STATUE_2,
        ModMobEffects.DWARF_STATUE_3,
        ModMobEffects.DWARF_STATUE_4
    );

    /** Covers a farmer who missed the Stardew sleep settlement, including one who was offline. */
    public static void catchUpBlessingDay(ServerPlayer player, int today) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.getDwarfStatueDay() < 0 && hasDwarfBuff(player)) {
            data.setDwarfStatueDay(today); // Migrate an active buff in a save without a claim date.
        } else if (data.getDwarfStatueDay() >= 0 && data.getDwarfStatueDay() < today) {
            DWARF_BUFFS.forEach(b -> player.removeEffect(b.value()));
            data.setDwarfStatueDay(-1);
        }
        if (data.isBlessedByStatueToday()) {
            if (data.getStatueBlessingDay() < 0) data.setBlessedByStatueToday(true);
            else if (data.getStatueBlessingDay() < today) clearBlessings(player);
        }
    }

    public static boolean hasDwarfBuff(ServerPlayer player) {
        return DWARF_BUFFS.stream().anyMatch(b -> player.hasEffect(b.value()));
    }

    public static void clearAllDailyMasteryBuffs(ServerPlayer player) {
        if (player == null) return;
        DWARF_BUFFS.forEach(b -> player.removeEffect(b.value()));
        PlayerDataManager.getPlayerData(player).setDwarfStatueDay(-1);
        clearBlessings(player);
    }

    private static void clearBlessings(ServerPlayer player) {
        BLESSINGS.forEach(b -> player.removeEffect(b.value()));
        PrismaticButterflyService.clearFor(player);
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data != null) {
            data.setBlessedByStatueToday(false);
            data.setBlessingOfWatersRemaining(0);
            PlayerDataEventHandler.syncPlayerData(player, data);
        }
    }

    /**
     * 睡觉时清除全部 Buff（原版 Farmer.ClearBuffs → BuffManager.Clear：食物、饮料、祝福、减益一并移除），
     * 并清空由食物 / 药水写入的临时属性加成；随后执行每日雕像 Buff 的状态复位。
     */
    public static void clearAllBuffs(ServerPlayer player) {
        if (player == null) return;
        for (var entry : ModMobEffects.MOB_EFFECTS.getEntries()) {
            player.removeEffect(entry.value());
        }
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data != null) {
            data.clearTempFishingLevelBonus();
            data.clearTempLuckBonus();
            data.clearTempMaxEnergyBonus();
            data.clearTempFarmingLevelBonus();
            data.clearTempForagingLevelBonus();
            data.clearTempMiningLevelBonus();
            data.clearTempAttackBonus();
            data.clearTempDefenseBonus();
            data.clearTempMagneticRadiusBonus();
        }
        clearAllDailyMasteryBuffs(player);
    }

    /** 是否任意 statue_of_blessings_* / dwarf_statue_* 在身上（用于消息提示等）。 */
    public static boolean hasAnyMasteryBuff(ServerPlayer player) {
        if (player == null) return false;
        for (Holder<MobEffect> b : BLESSINGS) {
            if (player.hasEffect(b.value())) return true;
        }
        return hasDwarfBuff(player);
    }
}
