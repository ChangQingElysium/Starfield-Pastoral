package com.stardew.craft.platform.mixin.entity.mixin;

import com.stardew.craft.platform.fabric.entity.MultipartIndex;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class MultipartServerLevelMixin {
    @Inject(method = "getEntityOrPart", at = @At("RETURN"), cancellable = true)
    private void stardewcraft$resolvePart(int id, CallbackInfoReturnable<Entity> result) {
        if (result.getReturnValue() == null) result.setReturnValue(((MultipartIndex) this).stardewcraft$parts().get(id));
    }
}
