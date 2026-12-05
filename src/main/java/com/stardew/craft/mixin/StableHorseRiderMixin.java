package com.stardew.craft.mixin;

import com.stardew.craft.client.animal.StableHorseRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class StableHorseRiderMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), cancellable = true)
    private void stardewcraft$followSeat(AbstractClientPlayer player, float partial, CallbackInfoReturnable<Vec3> ci) {
        var offset = StableHorseRenderer.riderOffset(player, partial);
        if (offset != null) ci.setReturnValue(ci.getReturnValue().add(offset));
    }
}
