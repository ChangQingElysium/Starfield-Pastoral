package com.stardew.craft.mixin;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.runtime.NpcRestCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Serves a standing NPC's unchanged gravity-step collision from {@link NpcRestCollision}; off by default. */
@Mixin(Entity.class)
abstract class NpcRestCollideMixin {
    @Inject(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$restCollide(Vec3 movement, CallbackInfoReturnable<Vec3> callback) {
        if (!NpcRestCollision.ENABLED || !((Object) this instanceof StardewNpcEntity npc) || npc.level().isClientSide) return;
        Vec3 cached = NpcRestCollision.lookup(npc, movement);
        if (cached != null && !NpcRestCollision.VERIFY) {
            NpcRestCollision.served(npc);
            callback.setReturnValue(cached);
        }
    }

    @Inject(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"))
    private void stardewcraft$recordRestCollide(Vec3 movement, CallbackInfoReturnable<Vec3> callback) {
        if (!NpcRestCollision.ENABLED || !((Object) this instanceof StardewNpcEntity npc) || npc.level().isClientSide) return;
        NpcRestCollision.afterCollide(npc, movement, callback.getReturnValue());
    }
}
