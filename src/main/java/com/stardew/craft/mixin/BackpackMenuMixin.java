package com.stardew.craft.mixin;

import com.stardew.craft.inventory.FarmBackpack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class BackpackMenuMixin {
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$sealedClick(int slotId, int button, ClickType type, Player player, CallbackInfo ci) {
        var slots = ((AbstractContainerMenu)(Object)this).slots;
        if (slotId < 0 || slotId >= slots.size()) return;
        var slot = slots.get(slotId);
        if (slot.container == player.getInventory() && FarmBackpack.locked(player, slot.getSlotIndex())) ci.cancel();
    }
}
