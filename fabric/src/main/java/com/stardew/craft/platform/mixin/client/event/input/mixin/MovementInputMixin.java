package com.stardew.craft.platform.mixin.client.event.input.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.client.event.MovementInputUpdateEvent;
import net.minecraft.client.player.LocalPlayer;

@Mixin(LocalPlayer.class)
public abstract class MovementInputMixin {
    @Inject(method = "aiStep", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/player/Input;tick(ZF)V"))
    private void stardewcraft$movementInput(CallbackInfo ci) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        FabricEvents.GAME.post(new MovementInputUpdateEvent(player, player.input));
    }
}
