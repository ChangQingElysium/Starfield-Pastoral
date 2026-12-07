package com.stardew.craft.mixin;

import com.stardew.craft.client.tool.FarmToolThirdPerson;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelFarmToolMixin {
    @Inject(method = "setupAttackAnimation", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$useFarmTool(LivingEntity entity, float age, CallbackInfo callback) {
        // PlayerRenderer.renderHand samples this same model at age zero to draw the first-person skin.
        if (age > 0 && entity instanceof AbstractClientPlayer player && (Object) this instanceof PlayerModel<?> model
                && FarmToolThirdPerson.apply(model, player, age)) {
            callback.cancel();
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart;copyFrom(Lnet/minecraft/client/model/geom/ModelPart;)V"))
    private void stardewcraft$plantTool(LivingEntity entity, float stride, float amplitude, float age,
            float yaw, float pitch, CallbackInfo callback) {
        if (age > 0 && entity instanceof AbstractClientPlayer player && (Object) this instanceof PlayerModel<?> model) {
            FarmToolThirdPerson.leanIntoTool(model, player, age);
        }
    }
}
