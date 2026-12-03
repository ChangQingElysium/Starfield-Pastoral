package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.client.gui.RenovationScreen;
import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla positions its terrain mesh around the local body even when a screen overrides the camera. */
@Mixin(LevelRenderer.class)
abstract class RenovationTerrainMixin {
    @ModifyExpressionValue(method="setupRender", at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getX()D"),require=0)
    private double stardewcraft$renovationX(double body) {
        Vec3 eye = stardewcraft$remoteEye();
        return eye == null ? body : eye.x;
    }
    @ModifyExpressionValue(method="setupRender", at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getY()D"),require=0)
    private double stardewcraft$renovationY(double body) {
        Vec3 eye = stardewcraft$remoteEye();
        return eye == null ? body : eye.y;
    }
    @ModifyExpressionValue(method="setupRender", at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getZ()D"),require=0)
    private double stardewcraft$renovationZ(double body) {
        Vec3 eye = stardewcraft$remoteEye();
        return eye == null ? body : eye.z;
    }

    @Unique private static Vec3 stardewcraft$remoteEye() {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof RenovationScreen view && view.viewsHouse()) return view.eye();
        var event = EventPlayer.get().currentEvent();
        return EventCameraController.isActive() && event != null && KrobusCove.EVENT.equals(event.id())
                ? mc.gameRenderer.getMainCamera().getPosition() : null;
    }
}
