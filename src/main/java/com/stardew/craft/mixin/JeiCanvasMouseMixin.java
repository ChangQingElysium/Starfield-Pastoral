package com.stardew.craft.mixin;

import com.stardew.craft.client.gui.common.StardewGuiViewport;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** JEI recipe keys and scroll handlers sample the cursor directly instead of using the screen event. */
@Pseudo
@Mixin(targets = "mezz.jei.gui.input.MouseUtil", remap = false)
public abstract class JeiCanvasMouseMixin {
    @Inject(method = "getX()D", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$canvasX(CallbackInfoReturnable<Double> result) {
        var canvas = StardewGuiViewport.active();
        if (canvas != null) {
            var mc = Minecraft.getInstance();
            result.setReturnValue(canvas.rawMouseX(mc.mouseHandler.xpos(), mc.getWindow().getScreenWidth()));
        }
    }

    @Inject(method = "getY()D", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$canvasY(CallbackInfoReturnable<Double> result) {
        var canvas = StardewGuiViewport.active();
        if (canvas != null) {
            var mc = Minecraft.getInstance();
            result.setReturnValue(canvas.rawMouseY(mc.mouseHandler.ypos(), mc.getWindow().getScreenHeight()));
        }
    }
}
