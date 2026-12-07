package com.stardew.craft.mixin;

import com.stardew.craft.client.tool.PunchyToolCompatibility;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep both sides of the handoff independent of Punchy's optional API rules. */
@Pseudo
@Mixin(targets = "punchy.config.PunchyConfig", remap = false)
abstract class PunchyToolConfigMixin {
    @Inject(method = "isItemBlacklisted", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$ownsTool(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (PunchyToolCompatibility.ownsItem(stack)) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "isHandBlacklisted", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$ownsDisplayedHand(Player player, InteractionHand hand, CallbackInfoReturnable<Boolean> result) {
        if (PunchyToolCompatibility.ownsHand(player, hand)) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "isModEnabled", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$ownsBothHands(CallbackInfoReturnable<Boolean> result) {
        if (PunchyToolCompatibility.ownsBothHands()) {
            result.setReturnValue(false);
        }
    }
}
