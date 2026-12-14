package com.stardew.craft.mixin;

import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.client.gingerisland.PirateDartsView;
import com.stardew.craft.gingerisland.PirateDarts;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to override camera position/rotation during cutscene events.
 */
@Mixin(Camera.class)
public abstract class EventCameraMixin {

    @Shadow public abstract net.minecraft.world.phys.Vec3 getPosition();
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yRot, float xRot);

    // warpFarmers places the actual players in the crowd. Render the local body from the event camera too.
    @Inject(method = "isDetached", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$showLuauFarmer(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (!EventCameraController.isActive()) return;
        if (com.stardew.craft.communitycenter.cutscene.ScreenFade.showingFarmers()) {
            cir.setReturnValue(true);
            return;
        }
        var scene = com.stardew.craft.cutscene.runtime.EventPlayer.get().currentEvent();
        if (scene != null && scene.id().startsWith("luau_main_event")) cir.setReturnValue(true);
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void stardewcraft$overrideCameraForEvent(BlockGetter level, Entity entity, boolean detached,
                                                      boolean thirdPersonReverse, float partialTick,
                                                      CallbackInfo ci) {
        if (EventCameraController.isActive()) {
            setPosition(
                    EventCameraController.getInterpolatedX(partialTick),
                    EventCameraController.getInterpolatedY(partialTick),
                    EventCameraController.getInterpolatedZ(partialTick)
            );
            setRotation(
                    EventCameraController.getInterpolatedYaw(partialTick),
                    EventCameraController.getInterpolatedPitch(partialTick)
            );
        } else if (net.minecraft.client.Minecraft.getInstance().screen instanceof com.stardew.craft.client.gui.RenovationScreen visit && visit.viewsHouse()) {
            var eye=visit.eye();
            setPosition(eye.x,eye.y,eye.z);
            setRotation(visit.yaw(),visit.pitch());
        } else if (com.stardew.craft.client.gingerisland.ParrotExpressView.riderHeight(partialTick)>0) {
            var eye=getPosition();
            setPosition(eye.x,eye.y+com.stardew.craft.client.gingerisland.ParrotExpressView.riderHeight(partialTick),eye.z);
        } else if (net.minecraft.client.Minecraft.getInstance().screen instanceof com.stardew.craft.client.gui.DesertFestivalRaceScreen race) {
            var eye = race.cameraPosition(partialTick);
            setPosition(eye.x, eye.y, eye.z);
            setRotation(180, 40);
        } else if (PirateDartsView.usesBoardCamera(entity)) {
            var eye = PirateDartsView.throwEye();
            setPosition(eye.x, eye.y, eye.z);
            setRotation(entity.getViewYRot(partialTick), entity.getViewXRot(partialTick));
        }
    }
}
