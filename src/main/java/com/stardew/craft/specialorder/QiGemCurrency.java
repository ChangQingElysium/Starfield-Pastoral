package com.stardew.craft.specialorder;

import com.stardew.craft.api.v1.economy.StardewCurrencyHandler;
import net.minecraft.server.level.ServerPlayer;

/** Personal Qi Gems, persisted with the challenge payout that earned them. */
public final class QiGemCurrency implements StardewCurrencyHandler {
    @Override
    public long balance(ServerPlayer player) {
        return QiChallengeData.get(player.serverLevel()).balance(player.getUUID());
    }

    @Override
    public boolean withdraw(ServerPlayer player, long amount) {
        return amount > 0 && amount <= Integer.MAX_VALUE
                && QiChallengeData.get(player.serverLevel()).debit(player, (int) amount);
    }

    @Override
    public boolean deposit(ServerPlayer player, long amount) {
        var data = QiChallengeData.get(player.serverLevel());
        if (amount <= 0 || amount > Integer.MAX_VALUE - data.balance(player.getUUID())) return false;
        data.credit(player, (int) amount);
        return true;
    }
}
