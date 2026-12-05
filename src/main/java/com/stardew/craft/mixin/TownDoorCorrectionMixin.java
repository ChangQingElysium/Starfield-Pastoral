package com.stardew.craft.mixin;

import com.stardew.craft.client.interior.TownDoorClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class TownDoorCorrectionMixin {
    @Inject(method = "handleBlockEntityData", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$keepExteriorAppearance(net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet, CallbackInfo ci) {
        var client = net.minecraft.client.Minecraft.getInstance();
        if (client.isSameThread() && client.level instanceof com.stardew.craft.client.CinemaSiteView view
                && view.stardewcraft$ownsExterior(packet.getPos())) ci.cancel();
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void stardewcraft$doorCorrection(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        TownDoorClient.corrected();
    }
}
