package com.stardew.craft.platform.mixin.client.widget.mixin;


import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.platform.fabric.client.widget.SlotHighlights;
import com.stardew.craft.platform.fabric.client.event.ContainerForegroundEvent;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class ContainerSlotHighlightMixin {
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V",
            shift = At.Shift.AFTER))
    private void stardewcraft$renderForeground(GuiGraphics graphics, int mouseX, int mouseY, float tick, CallbackInfo ci) {
        FabricEvents.GAME.post(new ContainerForegroundEvent((AbstractContainerScreen<?>) (Object) this, graphics));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;isHighlightable()Z"))
    private boolean stardewcraft$highlight(Slot slot, Operation<Boolean> original, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Neo moves this predicate into the default virtual method, so overrides and the seasonal callback
        // must run even for a non-highlightable slot. The facade performs the actual predicate exactly once.
        SlotHighlights.render((AbstractContainerScreen<?>) (Object) this, graphics, slot, mouseX, mouseY, partialTick);
        return false; // The complete draw above replaces the following native static highlight call.
    }
}
