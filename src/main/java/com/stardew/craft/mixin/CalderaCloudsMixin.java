package com.stardew.craft.mixin;

import com.stardew.craft.client.cutscene.EmilyDreamscape;
import com.stardew.craft.client.cutscene.SebastianNightRide;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class CalderaCloudsMixin {
    @Shadow private ClientLevel level;

    // The temporary-map panoramas and caldera supply their own skies.
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$useSummitCloudBank(CallbackInfo callback) {
        if (EmilyDreamscape.active() || SebastianNightRide.active() || (level != null && com.stardew.craft.gingerisland.VolcanoPassages.calderaAt(level,
                net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getBlockPosition()))) callback.cancel();
    }
    @Inject(method = {"renderSnowAndRain", "tickRain"}, at = @At("HEAD"), cancellable = true)
    private void stardewcraft$dryNightRideMap(CallbackInfo callback) {
        if (SebastianNightRide.active()) callback.cancel();
    }
}
