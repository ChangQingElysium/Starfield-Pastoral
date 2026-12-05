package com.stardew.craft.mixin;

import com.stardew.craft.communitycenter.cutscene.ScreenFade;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public abstract class CommunityRestorePoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("RETURN"))
    private void stardewcraft$restoreRoom(LivingEntity entity, float walk, float speed, float age,
                                         float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof Player player) ScreenFade.poseFarmer(player, (PlayerModel<?>)(Object)this, age);
    }
}
