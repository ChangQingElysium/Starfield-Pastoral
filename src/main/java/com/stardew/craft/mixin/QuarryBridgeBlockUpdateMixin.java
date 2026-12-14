package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.communitycenter.quarry.QuarryBridgeView;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class QuarryBridgeBlockUpdateMixin {
    @WrapOperation(method = "handleUseItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void stardewcraft$sendPersonalBridgeView(ServerGamePacketListenerImpl listener, Packet<?> packet,
                                                     Operation<Void> original) {
        if (packet instanceof ClientboundBlockUpdatePacket update) {
            var visible = QuarryBridgeView.interactionView(listener.player, update.getPos(), update.getBlockState());
            if (visible != update.getBlockState()) packet = new ClientboundBlockUpdatePacket(update.getPos(), visible);
        }
        original.call(listener, packet);
    }
}
