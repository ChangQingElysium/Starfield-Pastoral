package com.stardew.craft.mixin;

import com.stardew.craft.inventory.FarmBackpack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
abstract class BackpackSlotMixin {
    @Unique private boolean stardewcraft$locked() {
        Slot slot = (Slot)(Object)this;
        return slot.container instanceof Inventory inv && FarmBackpack.locked(inv.player, slot.getSlotIndex());
    }

    // Vanilla shift-click checks the stack limit, but skips mayPlace when merging.
    @Inject(method = "getMaxStackSize()I", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$sealedCapacity(CallbackInfoReturnable<Integer> cir) {
        if (stardewcraft$locked()) cir.setReturnValue(0);
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$place(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stardewcraft$locked()) cir.setReturnValue(false);
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$pickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (stardewcraft$locked()) cir.setReturnValue(false);
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$enabled(CallbackInfoReturnable<Boolean> cir) {
        if (stardewcraft$locked()) cir.setReturnValue(false);
    }
}
