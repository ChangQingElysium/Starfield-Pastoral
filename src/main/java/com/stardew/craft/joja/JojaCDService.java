package com.stardew.craft.joja;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.joja.network.JojaPurchaseResultPayload;
import com.stardew.craft.joja.network.OpenJojaCDMenuPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Joja Community Development Form — 服务端购买逻辑，与 SDV JojaCDMenu.cs:receiveLeftClick 1:1 对齐。
 *
 * <ul>
 *   <li>入会条件：{@link CCStoryFlags#JOJA_MEMBER}</li>
 *   <li>点击某格：已完成 → 无动作；钱不够 → 结果码通知客户端抖动；钱够 → 扣钱 + 寄两封 mail（ccXxx + jojaXxx）+ 播 reward 音</li>
 *   <li>购买标记：记在 {@link #BOUGHT_SOMETHING}，玩家关闭 CDMenu 时若为 true → Morris 播 Morris_JojaCDConfirm</li>
 * </ul>
 */
public final class JojaCDService {

    private JojaCDService() {}

    /** 玩家本次打开 CDMenu 期间是否买过东西 — 对应 SDV boughtSomething 字段 */
    private static final Set<UUID> BOUGHT_SOMETHING = ConcurrentHashMap.newKeySet();

    /**
     * 计算已完成掩码（5 bit，对应 5 个 cc* 区域）。
     * 合并已生效 + 明日生效的 flag —— 对应 SDV {@code doesAnyFarmerHaveOrWillReceiveMail}。
     */
    public static int completedMask(ServerPlayer player) {
        int mask = 0;
        for (int i = 0; i < 5; i++) {
            if (CCStoryFlags.farmHasOrWillHave(player, CCStoryFlags.jojaButtonToCcFlag(i))) {
                mask |= (1 << i);
            }
        }
        return mask;
    }

    /** 打开 CDMenu（服务端 → 客户端） */
    public static void openMenu(ServerPlayer player) {
        BOUGHT_SOMETHING.remove(player.getUUID());
        PacketDistributor.sendToPlayer(player,
            new OpenJojaCDMenuPayload(completedMask(player), PlayerStardewDataAPI.getMoney(player)));
    }

    /** 处理购买请求 — 返回 {@link JojaConstants#RESULT_OK / NOT_ENOUGH_MONEY / ALREADY_DONE} */
    public static void handlePurchase(ServerPlayer player, int buttonIdx) {
        if (buttonIdx < 0 || buttonIdx > 4 || com.stardew.craft.communitycenter.state.CommunityCenterOwnership.hasReopened(player)) return;

        String ccFlag = CCStoryFlags.jojaButtonToCcFlag(buttonIdx);

        // 已完成 或 同日已下单明日生效 —— 都视为不可再买（与 completedMask 逻辑一致）
        if (CCStoryFlags.farmHasOrWillHave(player, ccFlag)) {
            send(player, buttonIdx, JojaConstants.RESULT_ALREADY_DONE);
            return;
        }

        int price = JojaConstants.priceForButton(buttonIdx);
        // removeMoney 返回 false 说明钱不够；用它而非 addMoney(-price)
        // 因为 addMoney 内部对负数 no-op（只接受正数），会导致"免费购买"的严重 bug。
        if (!PlayerStardewDataAPI.removeMoney(player, price)) {
            // 钱不够 — SDV: dayTimeMoneyBox.moneyShakeTimer = 1000
            send(player, buttonIdx, JojaConstants.RESULT_NOT_ENOUGH_MONEY);
            return;
        }

        if (CCStoryFlags.CC_FISH_TANK.equals(ccFlag)) com.stardew.craft.mining.MountainBoulder.schedule(player, true);

        if (CCStoryFlags.CC_CRAFTS_ROOM.equals(ccFlag)) com.stardew.craft.communitycenter.quarry.QuarryBridge.schedule(player, true);

        if (CCStoryFlags.CC_BOILER_ROOM.equals(ccFlag)) com.stardew.craft.minecart.MinecartRepair.schedule(player, true);

        if (CCStoryFlags.CC_VAULT.equals(ccFlag)) com.stardew.craft.desert.DesertBusRepair.schedule(player, true);

        if (CCStoryFlags.CC_PANTRY.equals(ccFlag)) com.stardew.craft.greenhouse.GreenhouseRepair.schedule(player, true);

        // SDV: addMailForTomorrow("jojaXxx"/"ccXxx", noLetter: true, sendToEveryone: true)，范围为同一农场
        CCStoryFlags.addFarmFlagForTomorrow(player, CCStoryFlags.jojaAreaFlag(buttonIdx));
        CCStoryFlags.addFarmFlagForTomorrow(player, ccFlag);
        // 播 reward 音 — SDV: Game1.playSound("reward")
        player.level().playSound(null, player.blockPosition(),
            ModSounds.REWARD.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        // 原版 Joja 路线从不写 ccIsComplete（只在祝尼魔取回最后一颗星时写，Junimo.cs:308）。
        // 五区齐备即 Utility.hasFinishedJojaRoute，记录威利邀请的起算日。
        if (allFiveCcAreasDoneOrPending(player)) {
            com.stardew.craft.gingerisland.WillyInvitation.onRouteCompleted(player);
        }
        BOUGHT_SOMETHING.add(player.getUUID());
        send(player, buttonIdx, JojaConstants.RESULT_OK);
    }

    private static boolean allFiveCcAreasDoneOrPending(ServerPlayer p) {
        for (int i = 0; i < 5; i++) {
            if (!CCStoryFlags.farmHasOrWillHave(p, CCStoryFlags.jojaButtonToCcFlag(i))) return false;
        }
        return true;
    }

    /** 玩家关闭 CDMenu — 如买过东西则 Morris 播 Morris_JojaCDConfirm */
    public static void handleClose(ServerPlayer player, boolean clientBoughtSomething) {
        boolean serverBought = BOUGHT_SOMETHING.remove(player.getUUID());
        MorrisService.notifyCDFormClosed(player, clientBoughtSomething && serverBought);
    }

    private static void send(ServerPlayer player, int buttonIdx, int resultCode) {
        PacketDistributor.sendToPlayer(player, new JojaPurchaseResultPayload(
            buttonIdx,
            resultCode,
            PlayerStardewDataAPI.getMoney(player),
            completedMask(player)
        ));
    }
}
