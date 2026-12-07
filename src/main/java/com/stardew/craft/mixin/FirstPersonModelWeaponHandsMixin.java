package com.stardew.craft.mixin;

import com.stardew.craft.client.tool.FirstPersonToolCompatibility;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the held-item pass available for Stardew's weapon poses and trail capture. */
@Pseudo
@Mixin(targets = "dev.tr7zw.firstperson.LogicHandler", remap = false)
abstract class FirstPersonModelWeaponHandsMixin {
    @Inject(method = "showVanillaHands()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void stardewcraft$drawMeleeWeapon(CallbackInfoReturnable<Boolean> result) {
        if (FirstPersonToolCompatibility.ownsMeleeView()) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "dynamicHandsEnabled()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void stardewcraft$keepWeaponWhenLookingDown(CallbackInfoReturnable<Boolean> result) {
        if (FirstPersonToolCompatibility.ownsMeleeView()) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "isSwimming", at = @At("HEAD"), cancellable = true, require = 0)
    private void stardewcraft$keepWeaponWhileSwimming(Player player, CallbackInfoReturnable<Boolean> result) {
        if (FirstPersonToolCompatibility.ownsMeleeView() && player == Minecraft.getInstance().player) {
            result.setReturnValue(false);
        }
    }
}
