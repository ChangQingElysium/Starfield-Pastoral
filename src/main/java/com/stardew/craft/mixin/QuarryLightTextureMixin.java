package com.stardew.craft.mixin;

import com.stardew.craft.client.mining.QuarryAtmosphere;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lift unlit cave surfaces while retaining the brighter pools under the authored lamps. */
@Mixin(LightTexture.class)
abstract class QuarryLightTextureMixin {
    @Unique private float stardewcraft$quarry;

    @Inject(method="updateLightTexture",at=@At("HEAD"))
    private void stardewcraft$sampleQuarry(float partialTick, CallbackInfo ci) {
        stardewcraft$quarry=QuarryAtmosphere.light(Minecraft.getInstance());
    }

    @ModifyArg(method="updateLightTexture",at=@At(value="INVOKE",
            target="Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"),index=2)
    private int stardewcraft$quarryLight(int abgr) {
        if (stardewcraft$quarry<=0) return abgr;
        int r=stardewcraft$lift(abgr&255,151), g=stardewcraft$lift(abgr>>8&255,149),
                b=stardewcraft$lift(abgr>>16&255,157);
        return abgr&0xff000000 | b<<16 | g<<8 | r;
    }

    @Unique private int stardewcraft$lift(int value,int floor) {
        float shade=1-value/255f;
        return value+Math.round(stardewcraft$quarry*floor*shade);
    }
}
