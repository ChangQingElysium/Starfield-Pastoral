package com.stardew.craft.mixin;

import com.stardew.craft.inventory.FarmBackpack;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class BackpackCreativeSlotMixin {
    @Shadow public ServerPlayer player;

    // Creative inventory edits bypass AbstractContainerMenu.clicked. Run on the server thread.
    @Inject(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;isCreative()Z"), cancellable = true)
    private void stardewcraft$sealedCreativeSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        int id = packet.getSlotNum();
        if (id < 0 || id >= player.inventoryMenu.slots.size()) return;
        var slot = player.inventoryMenu.getSlot(id);
        if (slot.container == player.getInventory() && FarmBackpack.locked(player, slot.getSlotIndex())) {
            player.inventoryMenu.sendAllDataToRemote();
            ci.cancel();
        }
    }
}
