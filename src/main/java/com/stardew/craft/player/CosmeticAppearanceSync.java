package com.stardew.craft.player;

import com.stardew.craft.network.payload.CosmeticAppearanceSyncPayload;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class CosmeticAppearanceSync {
    private CosmeticAppearanceSync() {
    }

    public static void sendToPlayer(ServerPlayer recipient, ServerPlayer subject, PlayerStardewData data) {
        PacketDistributor.sendToPlayer(recipient, payload(subject.getUUID(), data));
    }

    public static void broadcast(ServerPlayer subject, PlayerStardewData data) {
        PacketDistributor.sendToAllPlayers(payload(subject.getUUID(), data));
    }

    public static void syncAllTo(ServerPlayer recipient) {
        for (ServerPlayer subject : recipient.server.getPlayerList().getPlayers()) {
            sendToPlayer(recipient, subject, PlayerDataManager.getPlayerData(subject));
        }
    }

    public static CosmeticAppearanceSyncPayload payload(java.util.UUID id, PlayerStardewData data) {
        return new CosmeticAppearanceSyncPayload(
                id,
                data.getEquippedHatStack(),
                data.getEquippedShirtStack(),
                data.getEquippedPantsStack(), data.getWizardSkin()
        );
    }
}
