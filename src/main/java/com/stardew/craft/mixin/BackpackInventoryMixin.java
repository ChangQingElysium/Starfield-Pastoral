package com.stardew.craft.mixin;

import com.stardew.craft.inventory.FarmBackpack;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Inventory.class)
abstract class BackpackInventoryMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$rejectLockedSlot(int slot, net.minecraft.world.item.ItemStack stack,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (FarmBackpack.locked(((Inventory)(Object)this).player, slot)) cir.setReturnValue(false);
    }
    @org.spongepowered.asm.mixin.injection.Inject(method = "pickSlot", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$preventSealedPick(int index, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (FarmBackpack.locked(((Inventory)(Object)this).player, index)) ci.cancel();
    }

    @Redirect(method = {"getFreeSlot", "getSlotWithRemainingSpace", "findSlotMatchingItem", "findSlotMatchingUnusedItem"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;size()I"))
    private int stardewcraft$availableSlots(NonNullList<?> items) {
        return FarmBackpack.capacity(((Inventory)(Object)this).player);
    }
}
