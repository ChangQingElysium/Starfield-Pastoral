package com.stardew.craft.client.gui;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.sdv.SdvNumberSelectionScreen;
import com.stardew.craft.network.payload.MoneyContractTransferSubmitPayload;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Money Contract transfer on the original NumberSelectionMenu: the recipient chosen by the contract and the
 * available gold form the message; price 1 shows the amount in red once it exceeds the purse.
 */
public class MoneyContractTransferScreen extends SdvNumberSelectionScreen {
    private static final int MAX_AMOUNT = 999_999_999;
    private final UUID targetId;

    public MoneyContractTransferScreen(int money, UUID targetId, String targetName) {
        super(message(money, targetName), 1, 0, Math.max(0, Math.min(MAX_AMOUNT, money)), 0,
                ClientPlayerDataCache::getMoney);
        this.targetId = targetId;
    }

    private static Component message(int money, String targetName) {
        return Component.translatable("stardewcraft.money_contract.transfer.target", targetName)
                .append("\n")
                .append(Component.translatable("stardewcraft.money_contract.transfer.money",
                        NumberFormat.getIntegerInstance(Locale.US).format(money)));
    }

    @Override
    protected boolean canSubmit(int amount) {
        return amount > 0 && amount <= maxValue;
    }

    @Override
    protected void select(int amount) {
        PacketDistributor.sendToServer(new MoneyContractTransferSubmitPayload(targetId, amount));
        onClose();
    }
}
