package com.stardew.craft.mixin;

import com.stardew.craft.client.cutscene.HarveyBalloonScene;
import com.stardew.craft.client.gingerisland.GoldenParrotNight;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** WorldChangeEvent temporarily shows a dry night even on rainy Ginger Island mornings. */
@Mixin(Level.class)
abstract class GoldenParrotNightWeatherMixin {
    @Inject(method="getRainLevel", at=@At("HEAD"), cancellable=true)
    private void stardewcraft$clearGoldenParrotNight(float partialTick, CallbackInfoReturnable<Float> result) {
        if (!((Object)this instanceof ClientLevel)) return;
        var scene = com.stardew.craft.cutscene.runtime.EventPlayer.get().currentEvent();
        if (scene != null && com.stardew.craft.communitycenter.AbandonedJojaMart.STRIKE.equals(scene.id()))
            result.setReturnValue(1F);
        else if (GoldenParrotNight.playing() || HarveyBalloonScene.aboveWeather()) result.setReturnValue(0F);
    }
}
