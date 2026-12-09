package com.stardew.craft.mixin;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.runtime.NpcOffscreenLod;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An out-of-sight schedule NPC is moved by {@link NpcOffscreenLod}; skip its steering and collision physics. */
@Mixin(LivingEntity.class)
public abstract class NpcOffscreenAiStepMixin {
    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$skipOffscreenPhysics(CallbackInfo ci) {
        if ((Object) this instanceof StardewNpcEntity npc && !npc.level().isClientSide && NpcOffscreenLod.dormant(npc)) {
            ci.cancel();
        }
    }
}
