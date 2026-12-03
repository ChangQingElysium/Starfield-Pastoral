package com.stardew.craft.mixin;

import com.stardew.craft.client.particle.NightShrineRitual;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class MemoryShrinePoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void stardewcraft$recoil(LivingEntity entity, float walk, float speed, float age,
                                     float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        float t = NightShrineRitual.memoryPoseAge(player, Mth.clamp(age - player.tickCount, 0, 1));
        if (t < 0) return;
        var model = (PlayerModel<?>)(Object)this;
        float weight = Mth.clamp(Math.min(t / 3, (30 - t) / 4), 0, 1);
        float tremor = Mth.sin(t * 1.4F) * .035F;
        model.leftArm.xRot = Mth.lerp(weight, model.leftArm.xRot, -2.65F);
        model.rightArm.xRot = Mth.lerp(weight, model.rightArm.xRot, -2.65F);
        model.leftArm.zRot = Mth.lerp(weight, model.leftArm.zRot, -.24F + tremor);
        model.rightArm.zRot = Mth.lerp(weight, model.rightArm.zRot, .24F + tremor);
        model.head.yRot *= 1 - weight;
        model.head.xRot *= 1 - weight;
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.hat.copyFrom(model.head);
    }
}
