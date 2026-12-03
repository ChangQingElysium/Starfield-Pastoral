package com.stardew.craft.mixin;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.client.WizardPlayerSkins;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInfo.class)
public abstract class WizardPlayerInfoSkinMixin {
    @Shadow public abstract GameProfile getProfile();

    @Inject(method = "getSkinLocation", at = @At("RETURN"), cancellable = true)
    private void stardewcraft$wizardTexture(CallbackInfoReturnable<ResourceLocation> result) {
        String choice = WizardPlayerSkins.selected(getProfile().getId());
        if (!choice.isEmpty()) result.setReturnValue(WizardPlayerSkins.texture(choice));
    }

    @Inject(method = "getModelName", at = @At("RETURN"), cancellable = true)
    private void stardewcraft$wizardModel(CallbackInfoReturnable<String> result) {
        String choice = WizardPlayerSkins.selected(getProfile().getId());
        if (!choice.isEmpty()) result.setReturnValue(WizardPlayerSkins.model(choice).id());
    }
}
