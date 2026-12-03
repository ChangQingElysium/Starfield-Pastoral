package com.stardew.craft.platform.mixin.client.event.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.client.event.SelectMusicEvent;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.Music;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MusicManager.class)
public abstract class MusicSelectionMixin {
    @Shadow private SoundInstance currentMusic;
    @Shadow public abstract void stopPlaying();
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getSituationalMusic()Lnet/minecraft/sounds/Music;"))
    private Music stardewcraft$select(Music original) {
        return FabricEvents.GAME.post(new SelectMusicEvent(original)).getMusic();
    }

    @Inject(method = "tick", at = @At(value = "FIELD", ordinal = 0,
            target = "Lnet/minecraft/client/sounds/MusicManager;currentMusic:Lnet/minecraft/client/resources/sounds/SoundInstance;"),
            cancellable = true)
    private void stardewcraft$allowSilence(CallbackInfo ci, @Local Music selected) {
        if (selected == null) {
            if (currentMusic != null) stopPlaying();
            ci.cancel();
        }
    }
}
