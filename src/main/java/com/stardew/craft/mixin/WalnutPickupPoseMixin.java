package com.stardew.craft.mixin;

import com.stardew.craft.client.hud.WalnutHud;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class WalnutPickupPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void walnut$lift(LivingEntity entity, float walk, float speed, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        float partial = Mth.clamp(age - entity.tickCount, 0, 1);
        float weight = Math.max(WalnutHud.holdUpAmount(player, partial),
                com.stardew.craft.client.gingerisland.ParcelReceipt.holdUpAmount(player, partial));
        weight = Math.max(weight, com.stardew.craft.client.cutscene.FarmTotemChant.pose(player, partial));
        if (weight <= 0) return;
        var model = (PlayerModel<?>)(Object)this;
        walnut$raise(model.rightArm, .33F, weight);
        walnut$raise(model.leftArm, -.33F, weight);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }

    @Unique private static void walnut$raise(ModelPart arm, float angle, float weight) {
        arm.xRot = Mth.lerp(weight, arm.xRot, -2.98F);
        arm.yRot = Mth.lerp(weight, arm.yRot, 0);
        arm.zRot = Mth.lerp(weight, arm.zRot, angle);
    }
}
