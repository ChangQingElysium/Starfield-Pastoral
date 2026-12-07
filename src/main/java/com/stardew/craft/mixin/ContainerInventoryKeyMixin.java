package com.stardew.craft.mixin;

import com.stardew.craft.client.ModKeyMappings;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerInventoryKeyMixin {
    @Inject(method = "keyPressed", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Options;keyInventory:Lnet/minecraft/client/KeyMapping;"), cancellable = true)
    private void stardewcraft$closeWithGameMenuKey(int keyCode, int scanCode, int modifiers,
                                                  CallbackInfoReturnable<Boolean> callback) {
        // Widget input has already had a chance to handle the key, just as for the vanilla binding.
        if (ModKeyMappings.matchesGameMenuKey(keyCode, scanCode)) {
            ((AbstractContainerScreen<?>) (Object) this).onClose();
            callback.setReturnValue(true);
        }
    }
}
