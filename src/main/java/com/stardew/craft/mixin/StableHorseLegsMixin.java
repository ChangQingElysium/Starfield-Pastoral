package com.stardew.craft.mixin;

import com.stardew.craft.horse.StableHorseVisual;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class StableHorseLegsMixin {
    @Unique private boolean stardewcraft$spread;
    @Unique private float stardewcraft$left, stardewcraft$right;

    // The same model renders other players and the next unmounted frame.
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void stardewcraft$restoreLegs(LivingEntity rider, float a, float b, float c, float d, float e, CallbackInfo ci) {
        if (!stardewcraft$spread) return;
        var model = (PlayerModel<?>)(Object)this;
        model.leftLeg.x = stardewcraft$left;
        model.rightLeg.x = stardewcraft$right;
        stardewcraft$spread = false;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void stardewcraft$straddle(LivingEntity rider, float a, float b, float c, float d, float e, CallbackInfo ci) {
        if (!(rider.getVehicle() instanceof StableHorseVisual horse) || horse.stardewcraft$horsePose() < 0) return;
        var model = (PlayerModel<?>)(Object)this;
        stardewcraft$left = model.leftLeg.x;
        stardewcraft$right = model.rightLeg.x;
        stardewcraft$spread = true;
        stardewcraft$leg(model.leftLeg, 1);
        stardewcraft$leg(model.rightLeg, -1);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    @Unique private static void stardewcraft$leg(ModelPart leg, int side) {
        leg.x = side * 5.6f;
        leg.xRot = -.48f;
        leg.yRot = -side * .20f;
        leg.zRot = -side * .36f;
    }
}
