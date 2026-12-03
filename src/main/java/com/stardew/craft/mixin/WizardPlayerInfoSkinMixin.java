package com.stardew.craft.mixin;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.client.WizardPlayerSkins;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInfo.class)
public abstract class WizardPlayerInfoSkinMixin {
    @Shadow public abstract GameProfile getProfile();

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void stardewcraft$wizardSkin(CallbackInfoReturnable<PlayerSkin> result) {
        String choice = WizardPlayerSkins.selected(getProfile().getId());
        if (!choice.isEmpty()) result.setReturnValue(WizardPlayerSkins.resolve(choice, result.getReturnValue()));
    }
}
