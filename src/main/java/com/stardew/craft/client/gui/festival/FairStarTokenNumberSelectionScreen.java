package com.stardew.craft.client.gui.festival;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.sdv.SdvNumberSelectionScreen;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.network.payload.FairStarTokenPurchaseSubmitPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Fair star tokens: Event.cs opens NumberSelectionMenu(price 50); the server confirms the purchase. */
public class FairStarTokenNumberSelectionScreen extends SdvNumberSelectionScreen {
    private boolean waitingForServer;

    public FairStarTokenNumberSelectionScreen(Component question, int price, int minValue, int maxValue, int defaultValue) {
        super(question, Math.max(0, price), Math.max(0, minValue), Math.max(Math.max(0, minValue), maxValue),
                Math.max(Math.max(0, minValue), Math.min(Math.max(Math.max(0, minValue), maxValue), defaultValue)),
                ClientPlayerDataCache::getMoney);
    }

    @Override
    protected boolean interactive() { return !waitingForServer; }

    @Override
    protected void select(int number) {
        if (waitingForServer) return;
        waitingForServer = true;
        PacketDistributor.sendToServer(new FairStarTokenPurchaseSubmitPayload(number));
    }

    public void handlePurchaseResult(boolean success) {
        waitingForServer = false;
        if (success) {
            SdvUi.play(ModSounds.PURCHASE.get());
            onClose();
        } else {
            SdvUi.play(ModSounds.CANCEL.get());
        }
    }
}
