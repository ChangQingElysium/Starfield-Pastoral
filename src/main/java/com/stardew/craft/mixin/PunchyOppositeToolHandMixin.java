package com.stardew.craft.mixin;

import com.stardew.craft.client.tool.PunchyToolCompatibility;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Two-handed Punchy clips can reclaim an excluded item held opposite their source hand. */
@Pseudo
@Mixin(targets = "punchy.client.animation.PunchyAnimationManager", remap = false)
abstract class PunchyOppositeToolHandMixin {
    @Inject(method = "shouldKeepBlacklistedOppositeHandForDualHanded", at = @At("RETURN"), cancellable = true, require = 0)
    private static void stardewcraft$keepToolHand(Minecraft client, InteractionHand hand, CallbackInfoReturnable<Boolean> result) {
        // Punchy already verified this is the local player's opposite hand when it returned true.
        if (result.getReturnValueZ() && PunchyToolCompatibility.ownsHand(client.player, hand)) {
            result.setReturnValue(false);
        }
    }
}
