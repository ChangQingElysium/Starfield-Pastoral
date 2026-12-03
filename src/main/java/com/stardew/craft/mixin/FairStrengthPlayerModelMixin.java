package com.stardew.craft.mixin;

import com.stardew.craft.client.render.FairStrengthInput;
import com.stardew.craft.client.render.FairStrengthSwing;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public class FairStrengthPlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void strength$holdMallet(LivingEntity entity, float stride, float amount, float age, float yaw,
                                     float pitch, CallbackInfo callback) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (com.stardew.craft.client.festival.FairGalleryInput.drawing(player)) {
            var model = (PlayerModel<?>)(Object)this;
            boolean left = player.getMainArm() == HumanoidArm.LEFT;
            var grip = left ? model.leftArm : model.rightArm;
            var pull = left ? model.rightArm : model.leftArm;
            float charge = com.stardew.craft.client.festival.FairGalleryInput.drawAmount(player, age - player.tickCount);
            grip.xRot = pull.xRot = model.head.xRot - Mth.HALF_PI;
            grip.yRot = model.head.yRot + (left ? .1F : -.1F);
            pull.yRot = model.head.yRot + (left ? -1 : 1) * (.82F - .32F * charge);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightSleeve.copyFrom(model.rightArm);
            return;
        }
        var machine = FairStrengthInput.machineFor(player);
        if (machine == null) {
            return;
        }
        FairStrengthSwing.sample(player, machine, Mth.clamp(age - player.tickCount, 0, 1))
                .poseArm((PlayerModel<?>)(Object)this, player.getMainArm() == HumanoidArm.LEFT);
    }
}
