package com.stardew.craft.joja;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.joja.network.JojaPurchaseResultPayload;
import com.stardew.craft.joja.network.OpenJojaCDMenuPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Joja Community Development Form — 服务端购买逻辑，与 SDV JojaCDMenu.cs:receiveLeftClick 1:1 对齐。
 *
 * <ul>
 *   <li>入会条件：{@link CCStoryFlags#JOJA_MEMBER}</li>
 *   <li>点击某格：已完成 → 无动作；钱不够 → 结果码通知客户端抖动；钱够 → 扣钱 + 寄两封 mail（ccXxx + jojaXxx）+ 播 reward 音</li>
 *   <li>购买标记：记在 {@link #FORMS}，玩家关闭 CDMenu 时若为 true → Morris 播 Morris_JojaCDConfirm</li>
 * </ul>
 */
public final class JojaCDService {

    private JojaCDService() {}

    // Server thread only. An order must still belong to the farm whose form Morris showed.
    private record Form(UUID farm, boolean bought) {}
    private static final Map<ServerPlayer, Form> FORMS = new WeakHashMap<>();

    static boolean processing(ServerPlayer player) {
        for (int i = 0; i < 5; i++) {
            String flag = CCStoryFlags.jojaAreaFlag(i);
            if (CCStoryFlags.farmHasOrWillHave(player, flag) && !CCStoryFlags.farmHasFlag(player, flag)) return true;
        }
        return false;
    }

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
        if (!CCStoryFlags.isJojaMember(player) || processing(player) || CommunityCenterOwnership.hasReopened(player)) return;
        FORMS.put(player, new Form(CommunityCenterOwnership.progressKey(player.getUUID()), false));
        PacketDistributor.sendToPlayer(player,
            new OpenJojaCDMenuPayload(completedMask(player), PlayerStardewDataAPI.getMoney(player)));
    }

    /** 处理购买请求 — 返回 {@link JojaConstants#RESULT_OK / NOT_ENOUGH_MONEY / ALREADY_DONE} */
    public static void handlePurchase(ServerPlayer player, int buttonIdx) {
        if (buttonIdx < 0 || buttonIdx > 4) return;
        var form = FORMS.get(player);
        if (form == null || form.bought()) return;
        if (!form.farm().equals(CommunityCenterOwnership.progressKey(player.getUUID()))
                || !CCStoryFlags.isJojaMember(player) || CommunityCenterOwnership.hasReopened(player) || processing(player)) {
            FORMS.remove(player);
            send(player, buttonIdx, JojaConstants.RESULT_FORM_CLOSED);
            return;
        }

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
        // The buyer's result handler plays reward once, as in JojaCDMenu.receiveLeftClick.
        // 原版 Joja 路线从不写 ccIsComplete（只在祝尼魔取回最后一颗星时写，Junimo.cs:308）。
        recordCompletionIfReady(player);
        FORMS.put(player, new Form(form.farm(), true));
        send(player, buttonIdx, JojaConstants.RESULT_OK);
    }

    // Utility.hasFinishedJojaRoute also accepts five donated projects followed by membership.
    // In that order there is never a final purchase on the development form.
    static void recordCompletionIfReady(ServerPlayer player) {
        if (CCStoryFlags.finishedJojaRoute(flag -> CCStoryFlags.farmHasOrWillHave(player, flag))) {
            com.stardew.craft.gingerisland.WillyInvitation.onRouteCompleted(player);
        }
    }

    /** 玩家关闭 CDMenu — 如买过东西则 Morris 播 Morris_JojaCDConfirm */
    public static void handleClose(ServerPlayer player, boolean clientBoughtSomething) {
        var form = FORMS.remove(player);
        if (form != null && form.bought() && form.farm().equals(CommunityCenterOwnership.progressKey(player.getUUID())))
            MorrisService.notifyCDFormClosed(player, true);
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
