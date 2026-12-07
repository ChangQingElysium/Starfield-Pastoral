package com.stardew.craft.mixin;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Residents are drawn once, as the named markers of DioramaResidents, not again as radar mobs. */
@Pseudo
@Mixin(targets = "dev.diorama.render.Radar", remap = false)
public abstract class DioramaRadarMixin {
    @Inject(method = "kind", at = @At("HEAD"), cancellable = true)
    private static void stardewcraft$leaveResidentsToMarkers(Entity entity, CallbackInfoReturnable<Object> callback) {
        if (entity instanceof StardewNpcEntity) callback.setReturnValue(null);
    }
}
