package com.stardew.craft.mixin;

import com.stardew.craft.client.render.SubmarineHatchRenderer;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.nightmarket.NightMarketSubmarineService;
import com.stardew.craft.festival.nightmarket.SubmarineVoyage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apply the voyage's ambient absorption to lit blocks, actors and tackle alike. */
@Mixin(LightTexture.class)
abstract class SubmarineLightTextureMixin {
    @Unique private boolean stardewcraft$cabinLight;
    @Unique private float stardewcraft$red, stardewcraft$green, stardewcraft$blue;

    @Inject(method="updateLightTexture",at=@At("HEAD"))
    private void stardewcraft$sampleVoyage(float partialTick, CallbackInfo ci) {
        var mc=Minecraft.getInstance();
        stardewcraft$cabinLight=mc.level!=null && mc.player!=null && mc.level.dimension()==ModDimensions.STARDEW_VALLEY
                && NightMarketSubmarineService.isInsideSubmarineBounds(mc.player.blockPosition())
                && NightMarketSubmarineService.installed(mc.level);
        if (!stardewcraft$cabinLight) return;
        var voyage=SubmarineHatchRenderer.voyage();
        double age=mc.level.getGameTime()+partialTick-voyage.startedAt();
        stardewcraft$red=voyage.ambient(250,age);
        stardewcraft$green=voyage.ambient(200,age);
        stardewcraft$blue=voyage.ambient(150,age);
    }

    @ModifyArg(method="updateLightTexture",at=@At(value="INVOKE",
            target="Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"),index=2)
    private int stardewcraft$light(int abgr) {
        if (!stardewcraft$cabinLight) return abgr;
        int r=abgr&255,g=abgr>>8&255,b=abgr>>16&255;
        // The cabin has its own overhead lamps even after sunset at the pier.
        int neutral=(r+g+b)/3;
        r=(int)((.55*r+.45*neutral+72)*(1-.60*stardewcraft$red));
        g=(int)((.55*g+.45*neutral+76)*(1-.60*stardewcraft$green));
        b=(int)((.55*b+.45*neutral+87)*(1-.60*stardewcraft$blue));
        return 0xff000000 | Math.min(255,b)<<16 | Math.min(255,g)<<8 | Math.min(255,r);
    }
}
