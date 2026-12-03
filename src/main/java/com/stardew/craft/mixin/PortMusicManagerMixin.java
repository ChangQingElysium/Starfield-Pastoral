package com.stardew.craft.mixin;

import com.stardew.craft.client.sound.StardewMusicManager;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge 1.20 has no music selection event. Prevent vanilla streams while Stardew controls the soundtrack. */
@Mixin(MusicManager.class)
public abstract class PortMusicManagerMixin {
    @Shadow private SoundInstance currentMusic;
    @Shadow public abstract void stopPlaying();

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$applySoundtrackSelection(CallbackInfo callback) {
        if (StardewMusicManager.ownsBackgroundMusic()) {
            if (currentMusic != null) stopPlaying();
            callback.cancel();
        }
    }
}
