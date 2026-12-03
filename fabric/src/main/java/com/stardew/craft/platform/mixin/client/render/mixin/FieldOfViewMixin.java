package com.stardew.craft.platform.mixin.client.render.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.client.event.ViewportEvent;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public abstract class FieldOfViewMixin {
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private double stardewcraft$lens(double vanilla, Camera camera, float tick, boolean configured) {
        return FabricEvents.GAME.post(new ViewportEvent.ComputeFov((GameRenderer) (Object) this,
                camera, tick, configured, vanilla)).getFOV();
    }
}
